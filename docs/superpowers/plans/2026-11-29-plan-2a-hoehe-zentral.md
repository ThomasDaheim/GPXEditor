# Plan 2a – Höhe und SRTM zentral in GeoHelper

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** GPXEditor und GeoTagger schlagen Höhen über denselben Code in GeoHelper 1.1 nach (SRTM-Kacheln, openrouteservice, Kombination beider, SRTM-Download); GPXEditors eigener SRTM-/openrouteservice-Code entfällt, und der openelevation-Bug ist damit behoben.

**Architecture:** GeoHelper bekommt die Kombi-Logik, die heute in GeoTaggers `AltitudeEnricher` steckt, als `ElevationLookup` (Quellen `ElevationSource`, Blöcke à 1000, Pause, Wiederholungen); GeoTagger delegiert dorthin. In GPXEditor bleibt `IElevationProvider` (Pair-API, `NO_ELEVATION`) als Fassade, damit die über 10 Aufrufer unverändert bleiben – die Klasse `ElevationProvider` baut intern ein `ElevationLookup`. GPXEditors Lese-/Cache-/Download-Klassen (`SRTMData*`, `SRTMElevationService`, `SRTMDownloader`, `OpenElevationService`) werden gelöscht.

**Tech Stack:** Java 25, GeoHelper 1.1 (`tf.geo.service`), JavaHelper 1.18, JUnit 5, TestFX (UI-Gerüst aus Plan 1).

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) – Entscheidung F2, Regeln R1/R2, Befunde „SRTM“.

## Global Constraints

- Lizenzkopf in jeder neuen .java-Datei (auch GeoHelper/GeoTagger), vollständiges Javadoc, keine Compiler-Warnungen in main und test.
- Tests ohne Netz und ohne die echten Einstellungen; HTTP nur über `HttpTransport`/`FileDownload`-Fakes.
- GeoHelper-Version bleibt 1.1 (vom Nutzer angelegt), `gradlew build` dort veröffentlicht nach mavenLocal; GeoTagger wechselt auf `tf.GeoHelper:GeoHelper:1.1`.
- Gespeicherte Einstellungen bleiben lesbar: `SRTMDownloadFormat` (Werte `SRTM1`/`SRTM3` = Namen von `SrtmFormat`), `heightLookUpMode`, `heightAssignMode`, `SRTMDataPath`, `routingApiKey` unverändert.
- Commits je Repo; GeoHelper, GeoTagger und GPXEditor arbeiten auf `NoRestForTheWicked`. Pushen macht der Nutzer.
- Testläufe: je Task ein Aufruf pro betroffenem Repo (GPXEditor/GeoTagger: `gradlew build uiTest -PuiTests=…` bzw. `gradlew build`; PowerShell: Property in Hochkommas); volle Läufe aller drei Repos vor dem Review (parallel zu ihm) und nach den Fixes; `uiTestScreen` in GeoTagger und GPXEditor einmal vor der manuellen Prüfung.

## Für deine Prüfung (vom Plan selbst entschieden)

1. **Plan 2 ist geteilt:** 2a = Höhe/SRTM (dieser Plan), 2b = Mapbox-Reverse in `LatLonInfoViewer` + MakeImageJSON auf ExifToolHelper (danach). Grund: drei Repos und das größte Teilsystem zuerst, einzeln prüfbar.
2. **GPXEditors `IElevationProvider` bleibt als Fassade** (Pair + `NO_ELEVATION`), statt alle Aufrufer auf `List<OptionalDouble>` umzustellen. Panorama, 3D-Viewer, TrackMap, FindElevation und Worker bleiben dadurch unberührt.
3. **Interpolation:** GPXEditors „Average neighbours“ (Abstandsgewichtung) entfällt zugunsten von GeoHelpers `BILINEAR`. Neue Einstellung `srtmInterpolation`; ohne sie wird der alte Wert übernommen (`NEAREST_ONLY` → `NEAREST`, `AVERAGE_NEIGHBOURS` → `BILINEAR`), ohne beides gilt `BILINEAR` (wie GeoTagger). Höhen mit Interpolation ändern sich dadurch leicht; `NEAREST` muss dieselben Werte liefern wie bisher `NEAREST_ONLY` (Test).
   **Gemessen 29.11.2026** (je 20 000 Zufallspunkte, Skripte im Session-Scratchpad `probe/`): Alpen-Kacheln N46E010/N46E011/N47E011 (SRTM3) – alt vs. neu im Mittel 1,3–2,0 m, Median 0,5–1,3 m, 95 % unter 6,3 m, max. 38 m. Genauigkeit gegen SRTM1 als Referenz (SRTM1-Kachel auf SRTM3 ausgedünnt): N45E009 alt 1,3 m / neu 1,1 m mittlerer Fehler, N43E005 0,9 / 0,8 m, **N34W085 3,1 / 1,3 m** – auf West-Kacheln ist das alte Verfahren sogar schlechter als „Nearest“ (2,9 m), vermutlich falsche Nachbarn bei negativen Koordinaten; passt zu den großen Abweichungen auf den Testkacheln S44E170/S33W071/N46W122 (Mittel 6–16 m). `NEAREST` alt = neu auf allen 95 000 Punkten.
4. **Download-Format-Default** bleibt `SRTM3` (dein gespeicherter Wert gilt ohnehin); GeoTagger nutzt `SRTM1`. Willst du denselben Default, sag es – eine Zeile.
5. **Kachel-Cache:** GeoHelpers `SrtmElevationProvider` bekommt einen Konstruktor mit Kachelzahl; GPXEditor nutzt 16 (Panorama im 100-km-Radius berührt bis zu ~9 Kacheln; SRTM1 ≈ 26 MB pro Kachel ⇒ ≤ ~420 MB bei `-Xmx4096M`). GeoTagger bleibt bei 8.
6. **Kachelnamen:** Bild-JSONs und `ImageStore` nutzen künftig `SrtmTile.name` (`floor`). Unterschied zu bisher nur bei Koordinaten **genau** auf 0° Breite/Länge (bisher `S00`/`W000`, jetzt `N00`/`E000`).
7. **Bug „nur fehlende Höhen“** (`GPXAssignElevationWorker:180`, aus Plan 4 vorgezogen), weil Task 5 den Worker ohnehin umbaut.
8. **Download im Dialog** läuft weiter synchron (wie bisher); er meldet aber Fehler/fehlende Kacheln und lädt in den Ordner aus dem Pfadfeld. Hintergrund-Download wäre ein eigener Punkt.
9. **F8 (Gegenprobe openelevation-Bug) ist offen:** Der Plan beseitigt die vermutete Ursache strukturell (kein Merken fehlender Kacheln mehr) und pinnt sie mit einem Test; deine manuelle Prüfung mit echten Daten bestätigt es.
10. **Fehler der Dienste** (Quota, fehlender Key, Netz) werden wie bisher geloggt; Punkte ohne Wert bleiben ohne Höhe. Eine sichtbare Meldung im Dialog kommt in 2a nur für den Download.

## Review Focus

1. Bestehende Einstellungen nach dem Update: Download-Format, Lookup-/Assign-Modus, SRTM-Pfad, alte Interpolation → richtige neue.
2. SRTM_FIRST mit einer Kachel, die erst nach dem ersten Nachschlagen in den Ordner kommt (Download/Rescan): muss aus SRTM kommen, nicht aus openrouteservice.
3. Koordinaten außerhalb ±90/±180 (GPXEditor toleriert sie, `LatLon` wirft): kein Absturz, Ergebnis „keine Höhe“.
4. Viele Punkte (> 1000) mit openrouteservice: Blöcke, Pause, Quota-Stopp – und GeoTagger verhält sich wie vorher.
5. SRTM-Ordner leer/nicht vorhanden bzw. Key leer: kein Absturz, Meldung im Log; SRTM_ONLY liefert „keine Höhe“.

---

### Task 1: GeoHelper – `ElevationLookup`, `ElevationSource`, `Sleeper`

**Files (GeoHelper):**
- Create: `src/main/java/tf/geo/service/ElevationSource.java`, `Sleeper.java`, `ElevationLookup.java`
- Modify: `src/main/java/tf/geo/service/ElevationProvider.java` (statische Fabrik `unavailable`)
- Test: `src/test/java/tf/geo/service/ElevationLookupTest.java` (Fälle aus GeoTaggers `AltitudeEnricherTest` übernehmen und auf `LatLon` umschreiben)

**Interfaces:**
- Produces:
  - `public enum ElevationSource { SRTM_FIRST, SRTM_ONLY, ORS_FIRST, ORS_ONLY; boolean usesSrtm(); boolean usesOrs(); }`
  - `@FunctionalInterface public interface Sleeper { void sleep(Duration d) throws InterruptedException; static Sleeper threadSleep(); }` (aus GeoTagger verschoben)
  - `static ElevationProvider ElevationProvider.unavailable(String name, String message)` – wirft bei `elevations(...)` `GeoServiceException(CONFIGURATION, message)`.
  - `public final class ElevationLookup` mit `ElevationLookup(ElevationProvider srtm, ElevationProvider ors, ElevationSource source, Sleeper sleeper, Duration orsInterval)` (nicht benutzte Quelle darf `null` sein) und `Result lookup(List<LatLon> positions, BiConsumer<Integer,Integer> progress) throws InterruptedException`.
  - `public record Result(Map<LatLon, Double> found, List<LatLon> notFound, List<LatLon> failed, String problem)` – Positionen dedupliziert in Eingabereihenfolge, Werte **ungerundet**.
  - Ablauf wie `AltitudeEnricher.run` (Zeilen 68–131 dort): erste Quelle für alle, zweite für die Lücken; openrouteservice in Blöcken zu `OpenRouteServiceElevationProvider.BLOCK_SIZE` mit `orsInterval` dazwischen, `RETRYABLE` bis zu 3× (1/2/4 s), anderer Fehler stoppt weitere Blöcke außer bei `FAILED`. `ORS_FIRST`: openrouteservice zuerst, SRTM für die Lücken.

- [ ] **Step 1: Failing tests** – `ElevationLookupTest`: `srtmFirstAsksOrsOnlyForGaps`, `orsFirstAsksSrtmOnlyForGaps` (neu), `srtmOnlyNeverAsksOrs`, `orsOnlyNeverAsksSrtm`, `blocksOf1000WithPauseBetween` (2500 Punkte ⇒ 3 Aufrufe, 2 Pausen à Intervall), `retryableIsRetriedThreeTimes`, `quotaStopsFurtherBlocks` (Rest in `failed`, `problem` = Meldung), `duplicatePositionsAskedOnce`, `unavailableProviderGivesConfigurationProblem`. Fake-Provider zählen Aufrufe; Sleeper zeichnet Dauern auf.
- [ ] **Step 2: RED** – `gradlew build` (GeoHelper) → Kompilierfehler.
- [ ] **Step 3: Implementieren** wie oben.
- [ ] **Step 4: GREEN** – `gradlew build` grün (veröffentlicht 1.1 nach mavenLocal).
- [ ] **Step 5: Commit (GeoHelper)** – `ElevationLookup: SRTM and openrouteservice combined, moved from GeoTagger`

### Task 2: GeoHelper – Kachel-Cache und Kachelnamen

**Files (GeoHelper):** Modify `SrtmElevationProvider.java`, `SrtmTile.java`, `SrtmInterpolation.java`, `SrtmFormat.java` (`toString()` = `label()` – GPXEditors `EnumHelper` beschriftet Radio-Buttons und Auswahllisten mit `toString()`; GeoTagger nutzt schon `label()`); Test `SrtmElevationProviderTest.java`, `SrtmTileTest.java`, `SrtmFormatTest`/`SrtmInterpolationTest` (`toStringIsLabel`)

**Interfaces:**
- Produces: `public SrtmElevationProvider(Path folder, SrtmInterpolation interpolation, int maxTiles)` (der bisherige Konstruktor ruft ihn mit 8); `public static int SrtmTile.latitude(String name)` und `public static int SrtmTile.longitude(String name)` – Südwest-Ecke der Kachel, Umkehrung von `name(LatLon)`, `IllegalArgumentException` bei ungültigem Namen.

- [ ] **Step 1: Failing tests** – `largerCacheKeepsAllTiles`: 16 Kacheln aus `SrtmTestFiles` in einem TempDir, Provider mit `maxTiles` 16 fragt je einen Punkt pro Kachel; danach Dateien löschen; zweite Runde liefert weiter alle 16 Werte (aus dem Cache), mit `maxTiles` 8 dagegen nicht mehr alle; `latitudeLongitudeInvertName` für `N27E086`→(27, 86), `S33W071`→(-33, -71), `N00E000`, und `name(new LatLon(lat, lon))` ↔ Parse für die vier Quadranten; `invalidNameThrows` für `X12Y034`.
- [ ] **Step 2: RED** – `gradlew build` → FAIL.
- [ ] **Step 3: Implementieren.**
- [ ] **Step 4: GREEN** – `gradlew build` grün.
- [ ] **Step 5: Commit (GeoHelper)** – `SRTM: cache size per provider, tile corner from name`

### Task 3: GeoTagger auf GeoHelper 1.1

**Files (GeoTagger):** Modify `build.gradle:80` (`1.1`), `enrich/AltitudeEnricher.java`, `enrich/AltitudeSource.java` (+ `ElevationSource elevationSource()`), `main/AltitudeServiceFactory.java` (`MissingKey` → `ElevationProvider.unavailable`), `enrich/PlaceEnricher.java` (Sleeper-Import); Delete `enrich/Sleeper.java`.

**Interfaces:**
- Consumes: Task 1 (`ElevationLookup`, `ElevationSource`, `Sleeper`, `ElevationProvider.unavailable`).
- `AltitudeEnricher.run` gruppiert weiter Dateien nach Position, ruft `ElevationLookup.lookup` und rundet auf 0,1 m wie bisher; öffentliche Signaturen unverändert.

- [ ] **Step 1: RED** – `build.gradle` auf 1.1, `Sleeper.java` löschen → `gradlew build` Kompilierfehler (Beleg, dass die Umstellung greift); bestehende `AltitudeEnricherTest` bleibt als Regressionsschutz bis auf den `Sleeper`-Import **unverändert**.
- [ ] **Step 2: Umstellen** wie oben.
- [ ] **Step 3: GREEN** – `gradlew build uiTest -PuiTests=tf.geotagger.main.GeoTaggerAltitudeUiTest` grün; alle bisherigen AltitudeEnricher-Tests grün ohne Änderung.
- [ ] **Step 4: Commit (GeoTagger)** – `Altitude lookup from GeoHelper 1.1 (ElevationLookup)`

### Task 4: GPXEditor – Höhen-Fassade auf GeoHelper

**Files (GPXEditor):**
- Modify: `build.gradle` (`implementation 'tf.GeoHelper:GeoHelper:1.1'`, `includeGroup 'tf.GeoHelper'`; `geojson-jackson` entfernen), `elevation/ElevationProvider.java` (neu implementiert), `elevation/ElevationProviderBuilder.java` (Test-Naht), `elevation/SRTMDataOptions.java` (`SrtmInterpolation` statt `SRTMDataAverage`, kein Reader), `elevation/ElevationProviderOptions.java` (`ElevationSource toElevationSource()` an `LookUpMode`), `helper/GPXEditorPreferences.java` (`SRTM_INTERPOLATION("srtmInterpolation", …)`, `SRTM_DOWNLOAD_FORMAT` auf `SrtmFormat`, `SRTM_DATA_AVERAGE` bleibt nur für die Migration), `main/PreferenceEditor.java:128-132,311-314,888-889,940-942` (Beschriftung „SRTM data average:“ → „SRTM interpolation:“, Tooltip „SRTM interpolation between the grid points“), `elevation/AssignElevation.java:200` und `elevation/FindElevation.java:190` („SRTM averaging mode:“ → „SRTM interpolation:“; Radio-Buttons zeigen GeoHelpers Labels „Nearest grid point“ / „Bilinear“), `panorama/Panorama.java:84-86`, `panorama/PanoramaRays.java:80-82`, `elevation/SRTMDataViewer_fxyz3d.java:177-178` (Enum-Tausch)
- Delete: `SRTMElevationService`, `SRTMDataStore`, `SRTMDataReader`, `ISRTMDataReader`, `SRTMData`, `OpenElevationService`; Tests `TestSRTMDataReader`, `TestOpenElevationService`, `TestSRTM` (Offline-Teile wandern nach `TestElevationProvider`)
- Test: `src/test/java/tf/gpx/edit/elevation/TestElevationProvider.java` (neu geschrieben, offline), `TestSRTMInterpolationPreference.java`

**Interfaces:**
- Consumes: Task 1 + 2.
- Produces:
  - `LookUpMode.toElevationSource()`: `SRTM_ONLY→SRTM_ONLY`, `SRTM_FIRST→SRTM_FIRST`, `SRTM_LAST→ORS_FIRST`, `SRTM_NONE→ORS_ONLY`.
  - `SRTMDataOptions(SrtmInterpolation interpolation, String path)`, `getSrtmInterpolation()`, `getSRTMDataPath()`; Default-Konstruktor liest `SRTM_INTERPOLATION` und `SRTM_DATA_PATH`.
  - `static SrtmInterpolation GPXEditorPreferences.srtmInterpolation()` – neue Einstellung, sonst Migration aus `SRTMDataAverage`, sonst `BILINEAR`.
  - `ElevationProviderBuilder.setOpenRouteService(tf.geo.service.ElevationProvider ors)` – paketsichtbar für Tests; Standard: `OpenRouteServiceElevationProvider(ROUTING_API_KEY, new JdkHttpTransport())`, bei leerem Key `ElevationProvider.unavailable("openrouteservice", "No openrouteservice API key in the preferences")`.
  - `ElevationProvider` (GPXEditor) implementiert `IElevationProvider`: SRTM-Provider `new SrtmElevationProvider(path, interpolation, 16)` bzw. `unavailable(...)`, wenn der Ordner fehlt; `getElevationsForCoordinates` wandelt in `LatLon` (ungültige Koordinate ⇒ `Pair(false, NO_ELEVATION)` ohne Abfrage), ruft `ElevationLookup.lookup(…, (done, total) -> {})` mit `Sleeper.threadSleep()` und `ors.minRequestInterval()`, loggt `problem` (SEVERE) und liefert je Eingabe `Pair(true, wert)` bzw. `Pair(false, NO_ELEVATION)`.

- [ ] **Step 1: Failing tests** – `TestElevationProvider` (Testkacheln aus `src/test/resources`: `N27E086`, `N46W122`, `S44E170`, `S33W071`, Ordner per `@TempDir`-Kopie):
  - `nearestMatchesOldValues`: `SRTM_ONLY` + `NEAREST` ⇒ Everest 27.9881/86.9250 = 8840, Rainier 46.8523/-121.7603 = 4369, Cook -43.5950/170.1418 = 3712, Aconcagua -32.6532/-70.0109 = 6929 (Delta wie bisher in `TestSRTM`).
  - `srtmFirstUsesOrsOnlyForGaps` / `srtmLastUsesSrtmOnlyForGaps` / `srtmNoneNeverReadsTiles` mit Fake-openrouteservice (zählt Positionen, liefert 111.0).
  - `tileAddedLaterIsUsed` (**openelevation-Bug**): SRTM_FIRST, Ordner ohne `N27E086`, Everest ⇒ Fake gefragt; Kachel in den Ordner kopieren, **neuer** Provider über den Builder (wie Worker nach Rescan) ⇒ 8840 aus SRTM, Fake **nicht** gefragt.
  - `invalidCoordinateHasNoElevation`: (95.0, 0.0) ⇒ `Pair(false, 0.0)`, keine Abfrage.
  - `missingFolderAndKeyDontThrow`: SRTM_FIRST mit nicht existierendem Ordner und leerem Key ⇒ `Pair(false, 0.0)`.
  - `TestSRTMInterpolationPreference`: neue Einstellung gewinnt; nur alt `NEAREST_ONLY` ⇒ `NEAREST`; nur alt `AVERAGE_NEIGHBOURS` ⇒ `BILINEAR`; nichts ⇒ `BILINEAR`; `@BeforeEach PreferencesTestSupport.assumeTestNode()`, `@AfterEach` Store leeren.
- [ ] **Step 2: RED** – `gradlew build` → Kompilierfehler.
- [ ] **Step 3: Implementieren** wie oben; alte Klassen und Tests löschen, Aufrufer auf die neuen Enums umstellen. `TestDrawPanorama` bleibt `Online`.
- [ ] **Step 4: GREEN** – `gradlew build -PofflineCheck` grün, keine Warnung.
- [ ] **Step 5: Commit** – `Elevation via GeoHelper 1.1: SRTM, openrouteservice and their combination; own SRTM and openrouteservice code removed`

### Task 5: GPXEditor – Download, Rescan, Worker, Kachelnamen

**Files (GPXEditor):**
- Modify: `elevation/AssignElevation.java:166-193,325-358` (Download über GeoHelpers `SrtmDownloader` + `JdkFileDownload` in den Ordner aus `srtmPathLbl`, Format `SRTM_DOWNLOAD_FORMAT`; Ergebnis-Meldung bei `missing`/`problems`/`notOnServer`; Prüfung fehlender Kacheln über `SrtmElevationProvider.missingTiles`), `worker/GPXAssignElevationWorker.java:170,180` (Namen über `SrtmTile.name`; Bedingung `alwaysAssign || currentElevation == NO_ELEVATION`), `main/GPXEditor.java:712-713` (Download-Links als eigene Konstanten), `elevation/SRTMDataViewer_fxyz3d.java:276-352` (Kachel vorhanden über `SrtmTile.isTile`, Ecke über `SrtmTile.latitude/longitude`; bei „Show SRTM data“ einer beliebigen Datei: Provider auf deren Ordner), `image/ImageStore.java`, `image/ImageData.java` (Schlüssel = Kachelname `String`), `image/MakeImageJSON.java:202`
- Delete: `SRTMDownloader`, `SRTMDataHelper`, `SRTMDataKey`; Test `TestSRTMDataHelper` (Namensfälle wandern nach Task 2)
- Test: `src/test/java/tf/gpx/edit/worker/TestAssignElevationWorker.java`, `src/test/java/tf/gpx/edit/elevation/AssignElevationUiTest.java`

**Interfaces:**
- Consumes: Task 4 (`ElevationProviderBuilder`, `SRTMDataOptions`), Task 2 (`SrtmTile.latitude/longitude`).
- Produces: `AssignElevation` paketsichtbar `void setFileDownload(FileDownload download)` (Test-Naht; Standard `new JdkFileDownload()`).

- [ ] **Step 1: Failing tests**
  - `TestAssignElevationWorker.missingOnlyKeepsExistingElevation`: Track mit Punkt A (Höhe 500) und Punkt B (ohne Höhe) über Everest-Kachel, `MISSING_ONLY`, SRTM_ONLY ⇒ A bleibt 500, B = 8840.
  - `TestAssignElevationWorker.requiredTilesAreNamedLikeGeoHelper`: Punkte in vier Quadranten ⇒ `getRequiredSRTMDataFiles()` = `SrtmTile.name(...)`.
  - `AssignElevationUiTest.downloadGoesToFolderOfTheDialogAndAllTiles` (`@Tag("UI")`): Dialog mit zwei fehlenden Kacheln, Pfadfeld auf `@TempDir` gesetzt (nicht gespeichert), Fake-`FileDownload` wirft für jede URI `FileNotOnServerException` und merkt sich die Ziele ⇒ beide Kacheln versucht, alle Ziele im TempDir; Meldung nennt beide Kacheln. Zusätzlich: Beschriftung „SRTM interpolation:“ und Radio-Buttons „Nearest grid point“ / „Bilinear“. Aufrufe per `fire()`/direkt, keine Robot-Klicks.
- [ ] **Step 2: RED** – `gradlew build uiTest '-PuiTests=tf.gpx.edit.elevation.AssignElevationUiTest'` → FAIL.
- [ ] **Step 3: Implementieren.**
- [ ] **Step 4: GREEN** – derselbe Aufruf grün mit `-PofflineCheck`.
- [ ] **Step 5: Commit** – `SRTM download, rescan and tile names via GeoHelper; MISSING_ONLY assigns the missing elevations`

### Task 6: Abschluss

- [ ] **Step 1:** Volle Läufe parallel zum frischen Reviewer (opus, nur lesend, Spec + Plan + Ledger, Review Focus 1–5): GeoHelper `gradlew build`, GeoTagger `gradlew build uiTest`, GPXEditor `gradlew build uiTest -PofflineCheck`.
- [ ] **Step 2:** Critical/Important RED→GREEN beheben, Minors sammeln; volle Läufe erneut; `uiTestScreen` in GeoTagger und GPXEditor („Hände weg“).
- [ ] **Step 3:** Spec: Plan 2a erledigt, Entscheidungen 3–7 mit Datum; README von GeoHelper (neue API) und GPXEditor (Voraussetzung GeoHelper 1.1). Commits je Repo.
- [ ] **Step 4: Manuelle Prüfung durch den Nutzer:**
  1. GPXEditor (`build\install\GPXEditor\bin\GPXEditor.bat`), Preferences: Höhen-Modus, Download-Format und SRTM-Pfad wie vorher; Interpolation zeigt deinen bisherigen Wert (Nearest bzw. Bilinear).
  2. Track ohne Höhen, Elevation → Assign Elevation: fehlende Kachel(n) → Download → Rescan → Assign. Im Log darf **kein** openrouteservice-Aufruf stehen; die Höhen kommen aus SRTM (**F8**).
  3. „Only assign for missing elevations“ auf einem Track mit teilweise vorhandenen Höhen: vorhandene bleiben, fehlende werden gefüllt.
  4. Karte → Kontextmenü auf einen Punkt: Höhe wird angezeigt; Show Horizon / Panorama an einem Bergort: Laufzeit wie gewohnt.
  5. Elevation → Show SRTM data (3D) für eine Kachel deines SRTM-Ordners.
  6. GeoTagger: „Find altitude“ an deinem Testordner – Ergebnis wie vor dem Update.
