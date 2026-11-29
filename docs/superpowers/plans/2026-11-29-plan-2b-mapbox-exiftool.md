# Plan 2b – Ortsinfo über GeoHelper, MakeImageJSON über ExifToolHelper

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** „What is here?“ (`LatLonInfoViewer`) holt den Ort über GeoHelpers Reverse-Geocoder (Mapbox oder GeoNames, wie GeoTagger), und `MakeImageJSON` liest die Bilder über ExifToolHelper statt im4java; was beide Apps dafür brauchen (Dienstauswahl, ExifTool-Suche), liegt danach zentral.

**Architecture:** GeoHelper bekommt neben `Place` einen Record `PlaceDetails` (Adresse, Postleitzahl, District) und `ReverseGeocoder.details(...)` mit Default; Mapbox füllt die Details. Die Dienstauswahl (`PlaceService`, Fabrik) wandert aus GeoTagger nach GeoHelper, `ExifToolLocator` aus GeoTagger nach ExifToolHelper 1.1. GPXEditor nutzt beides: `LatLonInfoViewer` zeigt Zeilen aus `PlaceDetails`, `MakeImageJSON` wird in testbare Teile zerlegt (Argumente, Zeilen → Kacheln, JSON, Lauf mit austauschbarem ExifTool).

**Tech Stack:** Java 25, GeoHelper 1.1 (`tf.geo.service`), ExifToolHelper 1.1 (`tf.exiftool`), JavaHelper 1.18, JUnit 5, TestFX.

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) – Entscheidungen F3, F4, F5, Regeln R1/R2.

**Vorbedingung:** ExifToolHelper 1.1 ist angelegt (wie GeoHelper 1.1 durch dich: `version = '1.1'` in `build.gradle`, Commit „New version started“). Ohne sie bleibt nur, `ExifToolLocator` in GPXEditor zu kopieren – gegen R1.

## Global Constraints

- Lizenzkopf in jeder neuen .java-Datei (auch GeoHelper, ExifToolHelper, GeoTagger), vollständiges Javadoc, keine Compiler-Warnungen in main und test.
- Tests ohne Netz, ohne echtes ExifTool (außer den bestehenden ExifToolHelper-Tests, die ExifTool per Assumption verlangen) und ohne die echten Einstellungen; HTTP nur über `HttpTransport`-Fakes.
- Gespeicherte Einstellungen bleiben lesbar: GeoTaggers `placeService` (Werte `GEONAMES`/`MAPBOX`), `geoNamesUsername`, `mapboxAccessToken`, `placeLanguage`, `exifToolPath`; GPXEditors `matchingApiKey`, `imageInfoPath`, `defaultImagePath`.
- GeoTagger verhält sich bei „Find place“ und beim ExifTool-Start wie vorher (gleiche Meldungen, gleiche Orte, gleiche Ortswahl).
- Commits je Repo auf `NoRestForTheWicked`; Pushen macht der Nutzer.
- Testläufe: je Task ein Aufruf pro betroffenem Repo (GPXEditor/GeoTagger: `gradlew build uiTest '-PuiTests=…'`, sonst `gradlew build`); volle Läufe aller vier Repos vor dem Review (parallel zu ihm) und nach den Fixes; `uiTestScreen` in GeoTagger und GPXEditor einmal vor der manuellen Prüfung.

## Für deine Prüfung (vom Plan selbst entschieden)

1. **`PlaceDetails` neben `Place` statt neuer Felder in `Place` (Abweichung von F3):** GeoTagger vergleicht Orte mit `equals` (`PlaceEnricher:166`, Ortswahl). Hätte `Place` eine Adresse, wäre jeder Mapbox-Ort mit Hausnummer ein anderer Ort, und die Ortswahl böte Doppelte an. `PlaceDetails(Place place, String address, String postcode, String district)` lässt GeoTagger unberührt; die Spec-Zeile F3 wird angepasst.
2. **Dienstauswahl zentral (R1):** `PlaceService` (GeoNames/Mapbox) und die Fabrik aus GeoTaggers `PlaceServiceFactory` wandern als `PlaceService` + `ReverseGeocoders` nach GeoHelper; GeoTagger behält nur das Lesen seiner Einstellungen und den Cache-Schlüssel. `PlaceService.toString()` = Label (für GPXEditors `EnumHelper`, wie `SrtmFormat` in 2a).
3. **GPXEditor-Einstellungen:** neu `placeService` (Default **Mapbox**, weil dein Mapbox-Key schon in `matchingApiKey` steht), `geoNamesUsername`, `placeLanguage` (Default leer = Sprache des Dienstes, wie bisher). Kein zweites Mapbox-Feld – der „MapBox API key“ gilt für Matching und Ortsinfo.
4. **Anzeige im Info-Fenster:** Zeilen Address, Postcode, Locality, **City (neu, fehlte bisher)**, District, Region, Country – leere entfallen. „Locality“ ist GeoHelpers `sublocation` (Locality, sonst Neighborhood); Neighborhood und Locality getrennt gibt es nicht mehr. „Address“ ist Mapbox' `full_address`, nur wenn der gefundene Ort eine Adresse oder Straße ist.
5. **Ohne `types=address`:** GeoHelper fragt Mapbox ohne Typ-Filter – abseits von Adressen (Berg, Wald) zeigt das Fenster jetzt Ort/Region/Land statt leer zu bleiben.
6. **Fehler sichtbar:** fehlender Key/Benutzer, Netz, HTTP-Fehler stehen als Zeile „Error:“ im Fenster (bisher leeres Fenster, Fehler nur im Log). Die Abfrage läuft wie bisher beim Klick im FX-Thread – jetzt mit den Timeouts von `JdkHttpTransport` (10 s Verbindung, 30 s Anfrage).
7. **Mapbox-Vorwärtssuche bleibt (R1)**, obwohl die App sie derzeit nicht aufruft; ihr Parser bekommt einen Offline-Test, der Online-Test bleibt nur für sie. Rückwärts-Teil und `ReverseGeocodingResult` werden gelöscht.
8. **`ExifToolLocator` nach ExifToolHelper 1.1** (R1, beide Apps nutzen ihn) – siehe Vorbedingung.
9. **ExifTool in GPXEditor:** Einstellung `exifToolPath`; ist sie leer, sucht GPXEditor beim Start still im PATH (ohne Meldung – nur MakeImageJSON braucht ExifTool). Preferences bekommen ein Feld „ExifTool:“ mit „Check“ (zeigt die Version, wie GeoTagger) – dafür kein automatischer Test, Punkt 5 der manuellen Prüfung. Der feste Pfad „GeoSetter beta“ entfällt.
10. **MakeImageJSON:** gleiche Aufrufparameter und gleiches JSON-Format (`name`, `lat`, `lon`, `desc`, `date`, Kachelnamen aus 2a), aber: Dateinamen in UTF-8 statt `cp1252` (Umlaute in Pfaden), JSON-Strings korrekt maskiert, Dateien explizit UTF-8, Pfad als letztes Feld der ExifTool-Ausgabe (Pfade mit `;` gehen nicht mehr kaputt), Exit-Code 1 bei Fehler (bisher 0). ExifTool-Timeout 4 h (ExifToolHelper-Default 60 s reicht für große Bildordner nicht).
11. **Nicht in diesem Plan:** die 10 Minors aus 2a (Vorschlag: mit Plan 4), MakeImageJSON als Menüpunkt in GPXEditor.

## Review Focus

1. Mapbox-Antwort ohne Adresse (Berg), nur mit Land, oder ganz leer (Meer): Fenster zeigt, was es gibt, bzw. „No place known at this position“ – nie leer und nie eine Exception.
2. Pfade mit Umlauten, Leerzeichen, `;`, `"` und `\` in MakeImageJSON: JSON gültig und von `ImageDataReader` lesbar, Name unverändert.
3. ExifTool-Ausgabe mit leeren/unvollständigen Zeilen, Breite ohne Länge, Bild ohne Datum, Fehler-/Warnzeilen in stderr: überspringen bzw. leeres Datum, kein Abbruch.
4. GeoTagger nach der Verschiebung: gespeicherter `placeService` wird gelesen, Mapbox-Orte gleich wie vorher (gleiche `Place`-Werte, Ortswahl ohne Doppelte), ExifTool-Start mit und ohne PATH-Treffer.
5. Ungültige Koordinate an „What is here?“ (außerhalb ±90/±180) und Klick ohne Key: Meldung im Fenster, kein Absturz.

---

### Task 1: GeoHelper – `PlaceDetails`, `PlaceService`, `ReverseGeocoders`

**Files (GeoHelper):**
- Create: `src/main/java/tf/geo/service/PlaceDetails.java`, `PlaceService.java`, `ReverseGeocoders.java`
- Modify: `src/main/java/tf/geo/service/ReverseGeocoder.java` (Default `details`), `MapboxReverseGeocoder.java` (`details` überschreiben, `reverse` = `details().map(PlaceDetails::place)`, `parse` → `parseDetails`)
- Test: `src/test/java/tf/geo/service/MapboxReverseGeocoderTest.java`, `ReverseGeocoderTest.java`, `PlaceDetailsTest.java`, `ReverseGeocodersTest.java` (Fälle aus GeoTaggers `PlaceServiceFactoryTest`, die `create(service, user, token, language)` prüfen)

**Interfaces:**
- Produces:
  - `public record PlaceDetails(Place place, String address, String postcode, String district)` – Kompakt-Konstruktor: `place` nicht null, Texte getrimmt, leer → null (wie `Place`); `static PlaceDetails of(Place place)` (Details null).
  - `ReverseGeocoder`: `default Optional<PlaceDetails> details(LatLon position) throws GeoServiceException` = `reverse(position).map(PlaceDetails::of)`.
  - `MapboxReverseGeocoder.details`: dieselbe Anfrage wie `reverse`; `static Optional<PlaceDetails> parseDetails(String json)` liest zusätzlich `address` = `properties.full_address`, wenn `feature_type` `address` oder `street` ist; `postcode` = `context.postcode.name` (bei `feature_type` `postcode`: `name`); `district` = `context.district.name` (bei `feature_type` `district`: `name`). Die `Place`-Werte bleiben exakt wie heute.
  - `public enum PlaceService { GEONAMES("GeoNames"), MAPBOX("Mapbox"); String label(); toString() = label }` (aus GeoTagger verschoben, Javadoc mitnehmen).
  - `public final class ReverseGeocoders { static ReverseGeocoder create(PlaceService service, String geoNamesUser, String mapboxToken, String language) throws GeoServiceException; static ReverseGeocoder create(PlaceService, String, String, String, HttpTransport transport) throws GeoServiceException }` – Logik und Meldungen aus GeoTaggers `PlaceServiceFactory.create` (`"Please enter your Mapbox access token in the preferences"`, `"Please enter your GeoNames user name in the preferences"`, Kind `CONFIGURATION`, Sprache getrimmt, null → "").

- [ ] **Step 1: Failing tests**
  - `MapboxReverseGeocoderTest`: `addressFeatureGivesDetails` – neues Beispiel `ADDRESS_WITH_DETAILS` (wie `ADDRESS_IN_MERAN`, plus `"full_address": "Laurinstraße 5, 39012 Meran Bozen, Italien"`, `context.postcode.name` `"39012"`, `context.district.name` `"Bozen"`) ⇒ `PlaceDetails(new Place("IT", "Italien", "Trentino-Südtirol", "Meran", "Obermais"), "Laurinstraße 5, 39012 Meran Bozen, Italien", "39012", "Bozen")`; `placeFeatureHasNoAddress` – `PLACE_MOAB` mit `full_address` ⇒ `address` null; `postcodeFeatureGivesPostcode` (`feature_type` `postcode`, `name` `"84532"`); `reverseIsThePlaceOfDetails` – `reverse` und `details().place()` gleich für alle Beispiele; bestehende Tests unverändert grün.
  - `ReverseGeocoderTest`: `defaultDetailsWrapReverse` – Fake mit nur `reverse` ⇒ `details` = `PlaceDetails.of(moab)`, leer bleibt leer.
  - `PlaceDetailsTest`: `blankDetailsBecomeNull`, `placeIsRequired` (`NullPointerException`).
  - `ReverseGeocodersTest`: `mapboxNeedsToken`, `geoNamesNeedsUser` (Kind `CONFIGURATION`, Meldung wie oben), `createsChosenService` (Name „Mapbox“/„GeoNames“), `toStringIsLabel`.
- [ ] **Step 2: RED** – `gradlew build` (GeoHelper) → Kompilierfehler.
- [ ] **Step 3: Implementieren** wie oben.
- [ ] **Step 4: GREEN** – `gradlew build` grün (veröffentlicht 1.1 nach mavenLocal).
- [ ] **Step 5: Commit (GeoHelper)** – `Reverse geocoding: PlaceDetails (address, postcode, district), service choice moved from GeoTagger`

### Task 2: ExifToolHelper 1.1 – `ExifToolLocator`

**Files (ExifToolHelper):**
- Create: `src/main/java/tf/exiftool/ExifToolLocator.java` (aus GeoTaggers `tf.geotagger.metadata.ExifToolLocator`, Paket `tf.exiftool`)
- Test: `src/test/java/tf/exiftool/ExifToolLocatorTest.java` (aus GeoTagger; Versions-Test über das vorhandene `ExifToolTestSupport.require()`)

**Interfaces:**
- Produces: `public final class ExifToolLocator { public static Optional<Path> findOnPath(); static Optional<Path> findOnPath(String pathVariable); public static String version(Path executable) }` – unverändert aus GeoTagger (Prüf-Timeout 20 s).

- [ ] **Step 1: Failing test** – `ExifToolLocatorTest` aus GeoTagger übernehmen (Paket anpassen).
- [ ] **Step 2: RED** – `gradlew build` → Kompilierfehler.
- [ ] **Step 3:** Klasse übernehmen.
- [ ] **Step 4: GREEN** – `gradlew build` grün (veröffentlicht 1.1 nach mavenLocal; Versions-Tests laufen, wenn ExifTool im PATH ist).
- [ ] **Step 5: Commit (ExifToolHelper)** – `ExifToolLocator moved from GeoTagger`

### Task 3: GeoTagger auf die verschobenen Klassen

**Files (GeoTagger):** Modify `build.gradle` (`tf.ExifToolHelper:ExifToolHelper:1.1`), `main/PlaceServiceFactory.java` (delegiert an `ReverseGeocoders`), `main/GeoTaggerPreferences.java`, `main/PreferenceEditor.java`, `main/GeoTagger.java`, weitere Importe von `PlaceService`/`ExifToolLocator`; Delete `enrich/PlaceService.java`, `metadata/ExifToolLocator.java`, `test/.../metadata/ExifToolLocatorTest.java`; Modify `test/.../main/PlaceServiceFactoryTest.java` (nur noch Einstellungen → Dienst und `cacheKey`; die `create(…)`-Fälle sind jetzt in GeoHelper).

**Interfaces:**
- Consumes: Task 1 (`PlaceService`, `ReverseGeocoders`), Task 2 (`ExifToolLocator`).
- `PlaceServiceFactory.create()`, `service()`, `language()`, `cacheKey()` bleiben mit gleichen Signaturen (Rückgabe `tf.geo.service.PlaceService`).

- [ ] **Step 1: RED** – `build.gradle` auf ExifToolHelper 1.1, `PlaceService.java` und `ExifToolLocator.java` löschen → `gradlew build` Kompilierfehler (Beleg, dass die Umstellung greift).
- [ ] **Step 2: Umstellen** – Importe, `PlaceServiceFactory.create(...)` ruft `ReverseGeocoders.create(...)`; `PlaceEnricherTest`, `GeoTaggerPlaceUiTest` und alle übrigen Tests bleiben bis auf Importe **unverändert**.
- [ ] **Step 3: GREEN** – `gradlew build uiTest '-PuiTests=tf.geotagger.main.GeoTaggerPlaceUiTest'` grün.
- [ ] **Step 4: Commit (GeoTagger)** – `Place service choice from GeoHelper, ExifToolLocator from ExifToolHelper 1.1`

### Task 4: GPXEditor – „What is here?“ über GeoHelper

**Files (GPXEditor, unter `src/main/java/tf/gpx/edit/`):**
- Create: `values/PlaceInfo.java` (Zeilen fürs Fenster), `values/PlaceServiceFactory.java` (Einstellungen → `ReverseGeocoder`)
- Modify: `values/LatLonInfoViewer.java` (Zeilen aus `PlaceInfo`, Test-Naht), `helper/GPXEditorPreferences.java` (`PLACE_SERVICE("placeService", PlaceService.MAPBOX.name(), PlaceService.class)`, `GEONAMES_USERNAME("geoNamesUsername", "", String.class)`, `PLACE_LANGUAGE("placeLanguage", "", String.class)`), `main/PreferenceEditor.java` (bei „MapBox API key:“, Zeile ~560: Auswahl „Place service:“, „GeoNames user:“, „Place language:“ mit Tooltip „e.g. de - empty for the default of the service“; Laden ~915, Speichern ~995), `mapbox/MapboxGeocodingService.java` (Rückwärts-Teil weg, `deserializeForwardResponse` paketsichtbar)
- Delete: `mapbox/ReverseGeocodingResult.java`
- Test: `src/test/java/tf/gpx/edit/values/TestPlaceInfo.java`, `TestPlaceServiceFactory.java`, `LatLonInfoViewerUiTest.java` (Tag `UI`), `src/test/java/tf/gpx/edit/mapbox/TestMapboxForwardGeocoding.java` (offline); Modify `TestMapboxGeocodingService.java` (nur noch Vorwärts, bleibt `Online`)

**Interfaces:**
- Consumes: Task 1 (`PlaceDetails`, `ReverseGeocoder.details`, `PlaceService`, `ReverseGeocoders`).
- Produces:
  - `final class PlaceInfo { record Row(String label, String value); static List<Row> of(Optional<PlaceDetails> details); static List<Row> of(GeoServiceException ex); static List<Row> invalidPosition() }` – Reihenfolge `Address:`, `Postcode:`, `Locality:` (sublocation), `City:`, `District:`, `Region:` (state), `Country:`; null-Werte entfallen; leeres Optional ⇒ eine Zeile `("Place:", "No place known at this position")`; Exception ⇒ `("Error:", ex.getMessage())`; ungültige Position ⇒ `("Error:", "Not a valid position")`.
  - `final class PlaceServiceFactory { static ReverseGeocoder create() throws GeoServiceException }` – `ReverseGeocoders.create(PLACE_SERVICE, GEONAMES_USERNAME, MATCHING_API_KEY, PLACE_LANGUAGE)`.
  - `LatLonInfoViewer`: paketsichtbar `void setGeocoderFactory(Callable<ReverseGeocoder> factory)` (Standard `PlaceServiceFactory::create`); `setLatLon(hostServices, latlonelev)` baut `LatLon` (Fehler ⇒ `invalidPosition()`), ruft `details(...)` und zeigt die Zeilen von `PlaceInfo` als Label-Paare vor OK/Cancel; Titel wie bisher.

- [ ] **Step 1: Failing tests**
  - `TestPlaceInfo`: `allPartsInOrder` (alle sieben Werte ⇒ sieben Zeilen in obiger Reihenfolge), `missingPartsLeftOut` (nur Land + Region ⇒ zwei Zeilen), `nothingFound`, `errorShowsMessage` (`CONFIGURATION`, „Please enter your Mapbox access token in the preferences“).
  - `TestPlaceServiceFactory` (`@BeforeEach PreferencesTestSupport.assumeTestNode()`, `@AfterEach` Store leeren): `defaultIsMapboxWithMatchingKey` (`MATCHING_API_KEY` „tok“ ⇒ Name „Mapbox“), `missingKeyIsConfigurationProblem`, `geoNamesWithUser`.
  - `LatLonInfoViewerUiTest`: Fake-Geocoder über `setGeocoderFactory`; `setLatLon` im FX-Thread (ohne `showAndWait`); prüft die Label-Texte im `getGridPane()`: `showsRowsOfThePlace`, `showsErrorOfTheService` (Fabrik wirft `CONFIGURATION`), `invalidPositionShowsError` (Breite 95).
  - `TestMapboxForwardGeocoding`: `readsCenterAndBoundingBox` – JSON-Beispiel mit `features[0].properties.coordinates` (34.048051/-118.254187) und `bbox` [-118.521473, 33.900939, -118.126839, 34.161439] ⇒ Werte wie im Online-Test.
- [ ] **Step 2: RED** – `gradlew build uiTest '-PuiTests=tf.gpx.edit.values.LatLonInfoViewerUiTest' -PofflineCheck` → Kompilierfehler.
- [ ] **Step 3: Implementieren** wie oben; Rückwärts-Code aus `MapboxGeocodingService` und den Online-Rückwärts-Test entfernen.
- [ ] **Step 4: GREEN** – derselbe Aufruf grün, keine Warnung.
- [ ] **Step 5: Commit** – `What is here? via GeoHelper (Mapbox or GeoNames), with address, postcode and district`

### Task 5: GPXEditor – ExifTool-Einstellung und MakeImageJSON über ExifToolHelper

**Files (GPXEditor):**
- Modify: `build.gradle` (`org.im4java:im4java` entfernen; `implementation 'tf.ExifToolHelper:ExifToolHelper:1.1'`; `includeGroup 'tf.ExifToolHelper'` beim `mavenLocal()`; Kommentar oben um ExifToolHelper ergänzen), `helper/GPXEditorPreferences.java` (`EXIFTOOL_PATH("exifToolPath", "", String.class)`, `static Optional<Path> exifTool(Supplier<Optional<Path>> finder)`), `main/GPXEditor.java` (beim Start `GPXEditorPreferences.exifTool(ExifToolLocator::findOnPath)`), `main/PreferenceEditor.java` (bei „Image info path“, Zeile ~910: Feld „ExifTool:“ + Button „Check“ → Label „ExifTool 13.38“ bzw. Fehlermeldung; Speichern getrimmt), `image/MakeImageJSON.java` (umgebaut)
- Test: `src/test/java/tf/gpx/edit/image/TestMakeImageJSON.java`, `src/test/java/tf/gpx/edit/helper/TestExifToolPreference.java`

**Interfaces:**
- Consumes: Task 2 (`ExifToolLocator`), ExifToolHelper `ExifTool(Path, Duration)`, `execute(List<String>)` → `ExecResult` (`stdout`, `stderr`, `errors()`).
- Produces:
  - `static Optional<Path> GPXEditorPreferences.exifTool(Supplier<Optional<Path>> finder)` – gespeicherter Pfad (nicht leer) gewinnt, `finder` wird dann nicht gefragt; sonst `finder`-Ergebnis, das gespeichert wird.
  - `MakeImageJSON` (Paket `tf.gpx.edit.image`):
    - `record ImageEntry(String name, String latitude, String longitude, String date)`
    - `static List<String> exifToolArgs(Path imageDir)` = `-fast -m -n -ext jpg -ext gif -if $gpslatitude -p $gpslatitude;$gpslongitude;$dateTimeOriginal;$directory/$filename -r -i HDR -i GIF -i Stitch -i Collage <imageDir>` (kein `-charset`, das setzt ExifToolHelper).
    - `static SortedMap<String, List<ImageEntry>> byTile(List<String> lines)` – `split(";", 4)`; Zeilen mit weniger als 4 Teilen, leerer oder nicht numerischer Breite/Länge oder ungültiger Koordinate überspringen; Kachel `SrtmTile.name`, `N01E001` überspringen (wie bisher).
    - `static String toJson(List<ImageEntry> entries)` – Layout von `JSON_START`/`JSON_ENTRY`/`JSON_END` wie bisher, Strings JSON-maskiert.
    - `static int run(Path imageDir, Path jsonDir, Function<List<String>, ExecResult> exifTool, PrintStream log)` – prüft Ordner (Fehler ⇒ 1), verschiebt `[NS]..[EW]...json` nach `.bak`, ruft ExifTool, loggt `errors()`, schreibt je Kachel `<Kachel>.json` in UTF-8; 0 bei Erfolg.
    - `main(String[] args)` – Argumente wie bisher (`*`-Trennung, Präferenzen als Default, `"` entfernen); ExifTool über `GPXEditorPreferences.exifTool(ExifToolLocator::findOnPath)`, sonst Meldung „ExifTool not found - set its path in GPXEditor's preferences“ und Exit 1; `new ExifTool(path, Duration.ofHours(4))`; `System.exit(run(...))`.

- [ ] **Step 1: Failing tests**
  - `TestMakeImageJSON` (Fake-ExifTool = Lambda, das `new ExecResult(stdoutZeilen, stderrZeilen)` liefert und die Argumente aufzeichnet; Ordner per `@TempDir`):
    - `argsFindImagesWithCoordinates` – Liste exakt wie oben, Bildordner als letztes Argument.
    - `linesGroupedByTile` – zwei Bilder in `N46E011`, eins in `S33W071`; Zeile mit leerer Breite, Zeile `abc;11.1;;x.jpg` und Zeile mit 3 Teilen übersprungen.
    - `imageWithoutDateHasEmptyDate`, `tileN01E001Skipped`, `pathWithSemicolonKept` (`D:/Bilder/a;b/x.jpg`).
    - `jsonEscapesQuotesAndBackslashes` – Name `D:/Bilder/"x"\y.jpg` ⇒ JSON parst (JsonPath) und liefert genau diesen Namen.
    - `runWritesUtf8AndBacksUpOldFiles` – vorhandene `N46E011.json` wird `N46E011.json.bak`, `notes.json` bleibt; neue `N46E011.json` enthält `Säntis/ä.jpg` als UTF-8; Rückgabe 0.
    - `writtenJsonIsReadByImageStore` – `ImageDataReader.getInstance().readImageData("N46E011", jsonDir.toString())` liefert die Bilder mit Name/Breite/Länge.
    - `missingImageDirGivesExitCode1` – ExifTool wird nicht gefragt.
  - `TestExifToolPreference` (Test-Knoten wie oben): `storedPathWins` (Finder würde werfen), `emptyPathIsSearchedAndStored`, `nothingFoundStoresNothing`.
- [ ] **Step 2: RED** – `gradlew build -PofflineCheck` → Kompilierfehler.
- [ ] **Step 3: Implementieren** wie oben; im4java-Importe und `EXIFTOOL_DEFAULT_PATH` entfernen.
- [ ] **Step 4: GREEN** – `gradlew build -PofflineCheck` grün, keine Warnung; `gradlew dependencies --configuration runtimeClasspath` enthält kein `im4java`.
- [ ] **Step 5: Commit** – `MakeImageJSON via ExifToolHelper 1.1, ExifTool path in the preferences; im4java removed`

### Task 6: Abschluss

- [ ] **Step 1:** Volle Läufe parallel zum frischen Reviewer (opus, nur lesend, Spec + Plan + Ledger, Review Focus 1–5): GeoHelper `gradlew build`, ExifToolHelper `gradlew build`, GeoTagger `gradlew build uiTest`, GPXEditor `gradlew build uiTest -PofflineCheck`.
- [ ] **Step 2:** Critical/Important RED→GREEN beheben, Minors sammeln; volle Läufe erneut; `uiTestScreen` in GeoTagger und GPXEditor („Hände weg“).
- [ ] **Step 3:** Spec: F3 angepasst (Entscheidung 1), Plan 2b erledigt, Entscheidungen 2–10 mit Datum; READMEs: GeoHelper (`PlaceDetails`, `PlaceService`, `ReverseGeocoders`), ExifToolHelper (`ExifToolLocator`, 1.1), GPXEditor (Voraussetzung ExifToolHelper 1.1, MakeImageJSON-Zeile 78: ExifTool-Pfad aus den Preferences). Commits je Repo.
- [ ] **Step 4: Manuelle Prüfung durch den Nutzer:**
  1. GPXEditor (`build\install\GPXEditor\bin\GPXEditor.bat`), Preferences: „Place service“ steht auf Mapbox, „MapBox API key“ wie vorher; „ExifTool:“ ist aus dem PATH gefüllt (falls ExifTool dort liegt), „Check“ zeigt die Version.
  2. Karte → Rechtsklick auf eine Adresse in einer Stadt → „What is here?“: Address, Postcode, Locality/City, Region, Country; auf einem Berg abseits von Straßen: City/Region/Country statt leerem Fenster.
  3. Goto-Dialog (Koordinate eingeben) → „Info“: dasselbe Fenster.
  4. Preferences → Place service „GeoNames“ mit deinem GeoNames-Benutzer → „What is here?“: City/Region/Country; Benutzer leeren → Meldung im Fenster.
  5. MakeImageJSON auf eine **Kopie** eines Bildordners, z. B. `java -cp "build\install\GPXEditor\lib\*" tf.gpx.edit.image.MakeImageJSON "<Bildordner-Kopie>*<leerer JSON-Ordner>"`: JSONs je Kachel; ein Ordner mit Umlaut im Namen erscheint korrekt; danach in GPXEditor mit diesem JSON-Ordner als „Image info path“ die Bilder auf der Karte.
  6. GeoTagger: Start findet ExifTool wie vorher; „Find place“ an deinem Testordner – Ergebnis und Ortswahl wie vor dem Update.
