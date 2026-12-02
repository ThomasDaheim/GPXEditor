# Plan 3a – TrackMap auf GeoHelpers LeafletMapView

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `TrackMap` erbt von GeoHelpers `LeafletMapView` statt von GPXEditors eigener Kopie. Was beide Apps brauchen (Seitenaufbau, Basis-Layer und Overlays, Layer-Katalog, Koordinatenanzeige, Ctrl-Rechteckauswahl, Callback-Brücke), liegt danach nur noch in GeoHelper. GPXEditor sieht und verhält sich wie vorher, GeoTagger bleibt unverändert.

**Architecture:** GeoHelper bekommt Erweiterungspunkte: `protected`-Skript-API, Hook `onMapCreated()`, ein erweiterbares `MapCallback`, Overlays und Zoom-Control in `MapConfig`, zuschaltbare Kartenteile über `MapFeature` und Kacheln ohne Netz für Tests. Vor dem Umbau halten Charakterisierungstests das heutige Verhalten der Karte fest, und eine Messung erfasst die Startzeit. Danach erbt `TrackMap` und lädt seine eigenen Skripte im Hook. Die Marker- und Track-Funktionen der alten Basis wandern unverändert in `TrackMap`; ihre Umstellung auf GeoHelpers ID-API ist Plan 3b. Layer-Gruppen kommen in Plan 3c.

**Tech Stack:** Java 25, GeoHelper 1.1 (`tf.geo.map`), Leaflet 1.8.0, JavaFX WebView, JUnit 5, TestFX/Monocle.

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) – F1, R1, Entscheidungen K1–K12 (30.11.2026), Befund „NPE beim Schließen vor dem Laden der Karte“.

## Global Constraints

- Lizenzkopf in jeder neuen .java-Datei, vollständiges Javadoc, keine Compiler-Warnungen in main und test (auch `this-escape`).
- Tests ohne Netz (Kacheln über `tf.geo.map.offlineTiles`, ab Task 3 bzw. 5), ohne echte Fremdprogramme und ohne die echten Einstellungen (Test-Knoten `tf/gpx/edit/test`, GeoTagger `tf/geotagger/test`).
- **GeoTagger bleibt unverändert:** kein Code in `src/main` von GeoTagger wird geändert, nur `build.gradle` (Testkonfiguration). Seine UI-Tests sind die Absicherung. `MapConfig.defaults()` und die bisherigen Konstruktoren von `MapConfig`/`MapLayer` bleiben und liefern dieselbe Karte wie heute.
- Gespeicherte GPXEditor-Einstellungen bleiben lesbar: Layer-Keys (= Namen der Standard-Layer), Präferenz-Strings der Layer, `INITIAL_BASELAYER`, Overlays je Basis-Layer.
- Erweiterungen bleiben Teil des Quellcodes (Ressourcen im JAR, kein Nachladen aus dem Netz). Was beide Apps nutzen, liegt in GeoHelper unter `src/main/resources/tf/geo/map/leaflet/`, was nur GPXEditor nutzt, bleibt in GPXEditors `src/main/resources/leaflet/`.
- Commits je Repo auf `NoRestForTheWicked`; Pushen macht der Nutzer.
- Testläufe: je Task ein Aufruf pro betroffenem Repo (GPXEditor: `gradlew build uiTest '-PuiTests=…' -PofflineCheck`, GeoTagger: `gradlew build uiTest '-PuiTests=…'`, GeoHelper: `gradlew build`); volle Läufe aller drei Repos vor dem Review (parallel zu ihm) und nach den Fixes; `uiTestScreen` in GeoTagger und GPXEditor einmal vor der manuellen Prüfung.

## Für deine Prüfung (vom Plan selbst entschieden)

1. **Messung statt Zeit-Assert (K2):** `-Dgpxeditor.startupTiming=true` schreibt zwei Zeilen nach stdout – `STARTUP window <ms>` (Splash weg, Hauptfenster bedienbar) und `STARTUP map <ms>` (`TrackMap.isInitialized()` und `initializeAfterMapLoaded` gelaufen), jeweils seit JVM-Start (`RuntimeMXBean.getStartTime()`); mit `-Dgpxeditor.startupTiming.exit=true` beendet sich GPXEditor danach selbst. Ein Skript `tools/measure-startup.ps1` startet `build\install\GPXEditor\bin\GPXEditor.bat` fünfmal mit eigenem Einstellungsknoten `tf/gpx/edit/timing` und gibt die Mediane aus. Zielwerte: „window“ nicht später als vorher, „map“ höchstens 10 % langsamer. Die Kacheln kommen bei der Messung aus dem Netz (realistisch, aber mit Streuung – deshalb Median).
2. **Skripte bleiben zurückgestellt:** Der Hook `onMapCreated()` läuft nach `GeoMap.js` und den Features; `TrackMap` lädt darin Leaflet-CSS, `MapHelper.js` und `LayerControl.js` sofort und den Rest wie heute in `Platform.runLater`. `isInitialized()` bleibt TrackMaps eigenes „fertig“.
3. **Callback erweitert, keine JS-Umbenennung (K3):** `MapCallback` ist nicht mehr `final`; `TrackMapCallback extends MapCallback`. `LeafletMapView` hat einen `protected`-Konstruktor mit Callback. `TrackMapCallback.log` überschreibt GeoHelpers `log` und schreibt wie heute nach stdout. GeoHelper setzt `console` = Callback (`log`, `warn`, `error`; `warn` fehlte bisher in GPXEditor und wurde in `MapHelper.js` aufgerufen).
4. **`zIndex` wird jetzt ausgegeben:** GPXEditors Overlays haben `zIndex` 90–103, `getJSCode()` hat ihn nie in die Leaflet-Optionen geschrieben. GeoHelpers `jsCode()` gibt `zIndex` aus, wenn er ungleich 0 ist – die Overlays liegen dann in der vorgesehenen Reihenfolge übereinander (Bahnlinien über Höhenlinien). Basis-Layer haben 0, an ihnen und an GeoTagger ändert sich nichts.
5. **Layer-Katalog in GeoHelper (K5):** Alle 16 Basis-Layer und 7 Overlays von GPXEditor stehen als Konstanten in GeoHelpers `MapLayer` (die Werte der gemeinsamen Layer sind schon heute gleich). GPXEditors Konstanten werden daraus gebaut, Key = Name wie bisher. `MapLayer.withoutApiKey()` bleibt unverändert – GeoTagger zeigt dieselben 10 Layer.
6. **Attribution mit Anführungszeichen:** GPXEditors `getJSCode()` setzte Attribution und URL ungeschützt in `'…'`; GeoHelpers `jsCode()` maskiert mit `Js.string`. Eigene Layer mit `'` in der Attribution gehen damit nicht mehr kaputt.
7. **Ctrl-Rechteck (K7):** `TrackMap` nutzt `MapListener.areaSelected`. Rechtecke unter 3 px gelten als Klick und wählen nichts. Die Füllung des Rechtecks kommt aus GeoHelper (halbtransparentes Blau, gestrichelt); GPXEditors CSS-Klasse `selectRect` bleibt gesetzt und kann es übersteuern.
8. **Koordinatenanzeige (K6):** GPXEditor nutzt GeoHelpers `MapFeature.COORDINATES` statt der Plugins MousePosition und MapCenterCoord – gleicher Text („Mouse: lat | lon“, „Center: lat | lon“, 5 Nachkommastellen), gleiche Ecke oben links, aber ein Kasten statt zwei. Der Kasten steht ganz oben in der Ecke über allen anderen Controls, egal in welcher Reihenfolge sie dazukommen (Nutzerwunsch 02.12.2026) – das gilt über GeoHelper auch für GeoTagger, wo er bisher unter dem Zoom-Control saß.
9. **NPE beim Schließen (K8):** `MapLayerUsage.savePreferences` fragt Basis-Layer und Overlays über eine kleine Schnittstelle `MapLayerState` ab; ist die Karte noch nicht initialisiert, bleiben die geladenen Werte gespeichert (nichts geht verloren, nichts wird überschrieben). Der Test sitzt auf `MapLayerUsage` mit einem Fake-Zustand, weil die UI-Tests GPXEditor nur einmal pro JVM starten und erst nach dem Laden der Karte weitermachen.
10. **Was in `TrackMap` landet statt in GeoHelper:** `addMarker`, `updateMarker`, `moveMarker`, `removeMarker`, `addTrack`, `clearMarkersAndTracks`, `addPNGIcon`, `setView`, `setZoom` und das animierte `panTo(double, double)` aus der alten Basis werden private bzw. paketsichtbare Methoden von `TrackMap` – unverändert, bis Plan 3b sie auf GeoHelpers ID-API umstellt.
11. **`.min.js` von Hand:** GPXEditor lädt die `.min.js`-Dateien. Wo dieser Plan GPXEditor-JS ändert (`MapHelper.js`), werden `.js` und `.min.js` gleich geändert (nur Funktionen löschen, kein neues Minifizieren).
12. **Nicht in diesem Plan:** Marker/Tracks auf IDs (3b), Layer-Gruppen (3c), Umzug weiterer Erweiterungen wie Ruler oder Gitternetz (später als weitere `MapFeature`-Werte), Picture-Icons/Heatmap/Playback/Routing/Suche (bleiben GPXEditor, R1).

## Review Focus

1. GeoTagger: gleiche Karte wie vorher (Layer, Zoom-Control oben links, Koordinatenkasten, Cluster, Popups, Ctrl-Auswahl) – alle UI-Tests grün ohne Änderung an Tests oder `src/main`.
2. Zweites `displayMap` (Preferences → Import): kein Aufruf landet in der alten oder halb geladenen Seite; Hook, Features und TrackMaps Skripte laufen genau einmal pro Seite.
3. Reihenfolge und globale Namen im JS: `baseMaps`, `overlayMaps`, `controlLayer`, `myMap` existieren, bevor `LayerControl.js` läuft; keine doppelte Definition von `getLatLngForPoint`/`getPointForLatLng`; keine doppelt geladenen Bibliotheken.
4. Gespeicherte Layer-Einstellungen: Keys, Präferenz-Strings, aktueller Basis-Layer und Overlays je Basis-Layer überstehen Start → Umschalten → Schließen → Start; Schließen vor dem Laden ändert nichts.
5. Kacheln ohne Netz: `tf.geo.map.offlineTiles` ist in allen Testtasks gesetzt, aber nicht in `onlineTest` (GPXEditor) und `wikiScreenshots` (GeoTagger); ohne Property ist `jsCode()` byte-gleich zum Verhalten vorher (bis auf `zIndex`, Punkt 4).

---

### Task 1: GPXEditor – Startzeit messen (Ausgangswert)

**Files (GPXEditor):**
- Modify: `src/main/java/tf/gpx/edit/main/GPXEditorManager.java` (nach `splashStage.hide()`, Zeile ~190: `StartupTiming.mark("window")`), `src/main/java/tf/gpx/edit/viewer/TrackMap.java` (nach `myGPXEditor.initializeAfterMapLoaded()`, Zeile ~669: `StartupTiming.mark("map")`)
- Create: `src/main/java/tf/gpx/edit/main/StartupTiming.java`, `tools/measure-startup.ps1`
- Test: `src/test/java/tf/gpx/edit/main/TestStartupTiming.java`

**Interfaces:**
- Produces: `final class StartupTiming { static void mark(String what); static String line(String what, long jvmStart, long now) }` – ohne `gpxeditor.startupTiming` tut `mark` nichts; sonst `System.out.println(line(...))` = `"STARTUP " + what + " " + (now - jvmStart)`; bei `what == "map"` und `gpxeditor.startupTiming.exit=true` danach `Platform.exit()`.
- `tools/measure-startup.ps1 [-Runs 5]`: setzt `$env:JAVA_OPTS = '-Dgpxeditor.preferences=tf/gpx/edit/timing -Dgpxeditor.startupTiming=true -Dgpxeditor.startupTiming.exit=true'`, startet die Batch-Datei je Lauf, sammelt die `STARTUP`-Zeilen, gibt je Messpunkt alle Werte und den Median aus; Abbruch nach 120 s je Lauf.

- [ ] **Step 1: Failing test** – `TestStartupTiming`: `lineHasMillisSinceStart` (`line("map", 1000, 4500)` = `"STARTUP map 3500"`), `markIsSilentWithoutProperty` (stdout umgeleitet, nichts geschrieben).
- [ ] **Step 2: RED** – `gradlew build -PofflineCheck` → Kompilierfehler.
- [ ] **Step 3: Implementieren**, `gradlew installDist`.
- [ ] **Step 4: GREEN** – `gradlew build -PofflineCheck` grün.
- [ ] **Step 5: Messen** – `tools\measure-startup.ps1` (Hinweis an den Nutzer: GPXEditor-Fenster gehen fünfmal auf und zu, ~2 min); Ausgabe als **Ausgangswert** ins Ledger.
- [ ] **Step 6: Commit** – `Startup timing (-Dgpxeditor.startupTiming) and tools/measure-startup.ps1`

### Task 2: GPXEditor – Charakterisierungstests der Karte (gegen die alte Basis)

Alle Tests müssen mit dem **heutigen** Code grün sein; sie halten fest, was der Umbau nicht ändern darf. Ein Test, der sofort grün ist, bekommt die Mutationsprobe (Code kurz brechen → rot).

**Files (GPXEditor):**
- Create: `src/test/java/tf/gpx/edit/viewer/TrackMapUiTest.java` (Tag `UI`, Start über `UiTestSupport` wie `MapReinitializeUiTest`), `src/test/java/tf/gpx/edit/leafletmap/TestMapLayerDefaults.java`, `src/test/resources/trackmap/trackmap-test.gpx` (generiert: 1 Track mit 2 Segmenten à 30 Punkten, 1 Segment mit 200 Punkten in einem zweiten Track, 1 Route mit 5 Punkten, 2 Datei-Wegpunkte, Koordinaten um 47.0/11.0, keine privaten Daten)
- Modify: `src/test/java/tf/gpx/edit/main/UiTestSupport.java` nur falls ein Helfer fehlt (z. B. `js(String)` = Skript in der Kartenseite im FX-Thread)

**Tests (Werte, die beim Implementieren am heutigen Code abgelesen und fest eingetragen werden, sind mit „ablesen“ markiert):**
- `TestMapLayerDefaults` (ohne UI): `defaultBaselayersUnchanged`, `defaultOverlaysUnchanged` – je Standard-Layer Name, Key, URL, API-Key, min/max Zoom, Attribution, Typ, zIndex, `TileLayerClass` in Reihenfolge exakt wie heute (16 + 7 Einträge); `preferenceStringRoundTrip` – `toPreferenceString`/`fromPreferenceString` eines Standard-Layers und eines eigenen Layers ergibt dieselben Werte.
- `TrackMapUiTest`:
  - `layersFromPreferences` – `Object.keys(baseMaps)` = Namen von `MapLayerUsage.getEnabledSortedBaselayer()`, `Object.keys(overlayMaps)` = aktivierte Overlays; `getCurrentBaselayer()` = `INITIAL_BASELAYER`.
  - `overlaysPerBaselayerRoundTrip` – Overlay „Railways“ für den aktuellen Basis-Layer per `myMap.addLayer(overlayMaps['Railways'])` an → `getOverlaysForBaselayer(base)` meldet `Railways=true`; anderer Basis-Layer gewählt → Railways nicht auf der Karte; zurück → wieder da.
  - `layerControlEntries` – Anzahl Radio-Buttons = Basis-Layer, Checkboxen = Overlays in `.leaflet-control-layers`.
  - `controlsInPlace` – Zoom-Control in `.leaflet-top.leaflet-right`, Maßstab in `.leaflet-bottom.leaflet-left`; Text in `.leaflet-top.leaflet-left` enthält eine Zeile `Mouse: ` und eine Zeile passend zu `Center: -?\d+\.\d{5} \| -?\d+\.\d{5}`; die Koordinaten stehen in den ersten Kindern von `.leaflet-top.leaflet-left` vor allen anderen Controls.
  - `trackRouteAndWaypointsShown` – Test-GPX laden (wie die anderen UI-Tests eine Datei öffnen; sonst `GPXFile` aus der Ressource und `TrackMap.setGPXWaypoints(List.of(file), true)`); gezählt über `myMap.eachLayer`: Polylinien = 4 (3 Segmente + Route), Marker (`L.Marker`) = ablesen (Start/End je Linie bei `SHOW_TRACK_SYMBOLS` + 2 Datei-Wegpunkte), Route editierbar (`window[<Name>].editEnabled()` true), alle Punkte in `myMap.getBounds()`.
  - `trackIsThinned` – `MAX_WAYPOINTS_TO_SHOW` = 50 (Test-Knoten), nur das 200-Punkte-Segment gezeigt → Polylinie hat ablesen Punkte, erster und letzter Punkt des Segments sind dabei.
  - `selectionIsShown` – `setSelectedGPXWaypoints(2 Punkte, …)` → beobachtbares Ergebnis auf der Karte (Anzahl/Art der Auswahl-Marker: ablesen); `clearSelectedGPXWaypoints()` → wieder weg.
  - `ctrlDragSelectsWaypoints` – Ctrl + Maus gedrückt/gezogen/losgelassen per `Event.fireEvent` auf der WebView (MouseEvent mit `controlDown`, Koordinaten aus `getPointForLatLng` zweier Ecken um das erste Segment; x/y relativ zur WebView **und** passende screenX/screenY über `localToScreen`, weil die alte Basis Bildschirm-, GeoHelper lokale Koordinaten nutzt) → in GPXEditor sind genau die gezeigten Punkte im Rechteck ausgewählt (Anzahl ablesen); ohne Ctrl → keine Auswahl.
  - `markerDragMovesWaypoint` – `jscallback.moveMarker('<Marker eines Datei-Wegpunkts>', …, 47.5, 11.5)` per JS → Wegpunkt hat die neue Position.
  - `mapViewChangedUpdatesCenter` – `myMap.setView([46.5, 10.5], 12, {animate:false})` → `TrackMap.getMapCenter()` ≈ (46.5, 10.5) auf 3 Stellen.
  - `scriptsOfAllFeaturesLoaded` – je Skript eine globale Funktion/Variable vorhanden: `initRouting`, `playbackGeoJSON`, `addAndShowPictureIcons`, `setSunrise`, `toggleTimezonesButton`, `centerButton`, `searchControl`, `setChartsPaneButtonState`, `setHeatMapButtonState`, `makeEditable`, `getLatLngForRect`, `getKnownOverlayNames`, `CustomIcon24`.
  - `contextMenuItems` – Texte der Einträge des Kontextmenüs der Karte (ablesen, als Liste fest eingetragen).

- [ ] **Step 1:** Tests schreiben, `gradlew build uiTest '-PuiTests=tf.gpx.edit.viewer.TrackMapUiTest' -PofflineCheck` → grün (Charakterisierung); je sofort grünem Test die Mutationsprobe (Ledger).
- [ ] **Step 2: Commit** – `Characterization tests of TrackMap and the default map layers`

### Task 3: GeoHelper – erweiterbare Basis

**Files (GeoHelper):**
- Modify: `src/main/java/tf/geo/map/LeafletMapView.java`, `MapCallback.java`
- Test: `src/test/java/tf/geo/map/LeafletMapViewTest.java`, neu `src/test/java/tf/geo/map/ExtendedMapViewTest.java`, Ressource `src/test/resources/tf/geo/map/test/extension.js` (`var testExtensionLoaded = true; function testPing() { jscallback.ping('pong'); }`) und `extension.css` (`.test-extension { color: rgb(1, 2, 3); }`)

**Interfaces:**
- Produces:
  - `public class MapCallback` (nicht mehr `final`), `protected MapCallback()`; neu `public void warn(String message)`, `public void error(String message)` (Logger `WARNING`/`SEVERE`); `log` bleibt `FINE`.
  - `LeafletMapView`: `public LeafletMapView()` = `this(new MapCallback())`; `protected LeafletMapView(MapCallback callback)`; `protected MapCallback callback()`.
  - `protected Object execScript(String script)` (wie heute, Fehler geloggt, `null`), `protected void whenReady(String script)`, `protected void runScript(Class<?> anchor, String resource)` und `protected void addStyle(Class<?> anchor, String resource)` (Ressource absolut über `anchor.getResourceAsStream`, UTF-8; fehlend ⇒ `IllegalStateException`).
  - `protected void onMapCreated()` – leer; läuft nach `GeoMap.js` (und ab Task 4 nach den Features), bevor `ready` true wird und die zurückgestellten Aufrufe laufen.
  - `displayMap` setzt zu Beginn `ready = false`, leert `pending` und `shownMarkers` (zweite Seite); `setUpMap` setzt `window.console = callback`.

- [ ] **Step 1: Failing tests**
  - `LeafletMapViewTest.secondDisplayMapStartsAgain` – Karte bereit, Marker gezeigt; zweites `displayMap` → direkt danach `isReady()` false; `showMarkers(m)` vor Abschluss landet nach Abschluss auf der **neuen** Seite (`geoMarkerCount()` = 1).
  - `LeafletMapViewTest.consoleGoesToCallback` – eigenes `MapCallback`-Subclass-Objekt zählt `log`/`warn`/`error`; `console.warn('x')` per JS → gezählt.
  - `ExtendedMapViewTest` (Subklasse `TestMapView extends LeafletMapView` mit eigenem Callback `TestCallback extends MapCallback { public void ping(String s) }`): `hookRunsAfterGeoMapBeforeReady` (im Hook ist `typeof geoUpdateMarkers` `function` und `isReady()` false), `ownScriptsAndStyles` (`runScript(ExtendedMapViewTest.class, "/tf/geo/map/test/extension.js")`, `addStyle(...)` → `testExtensionLoaded` true, Farbe eines `.test-extension`-Elements `rgb(1, 2, 3)`), `ownCallbackMethodsReachable` (`testPing()` → `ping("pong")` empfangen), `hookRunsOncePerPage` (zwei `displayMap` → Hook zweimal, je Seite einmal).
- [ ] **Step 2: RED** – `gradlew build` → Kompilierfehler.
- [ ] **Step 3: Implementieren**.
- [ ] **Step 4: GREEN** – `gradlew build` grün (veröffentlicht 1.1 nach mavenLocal).
- [ ] **Step 5: Commit (GeoHelper)** – `LeafletMapView: protected script API, onMapCreated hook, extensible MapCallback, console bridge, new page resets ready`

### Task 4: GeoHelper – Overlays, Zoom-Control, `MapFeature`, Katalog, Kacheln ohne Netz

**Files (GeoHelper):**
- Modify: `src/main/java/tf/geo/map/MapLayer.java`, `MapConfig.java`, `LeafletMapView.java` (`setUpMap`), `src/main/resources/tf/geo/map/leaflet/GeoMap.js` (Koordinaten-Teil heraus), `build.gradle` (`systemProperty 'tf.geo.map.offlineTiles', 'true'` im Task `test`), `README.md`
- Create: `src/main/java/tf/geo/map/MapFeature.java`, `src/main/java/tf/geo/map/ZoomControl.java`, `src/main/resources/tf/geo/map/leaflet/GeoCoordinates.js` (unverändert aus `GeoMap.js` verschoben, inkl. `geoCoordinatesText()`)
- Test: `MapLayerTest.java`, `LeafletMapViewTest.java`, neu `MapConfigTest.java`

**Interfaces:**
- Produces:
  - `MapLayer`: Record um `LayerType type` und `int zIndex` erweitert (`public enum LayerType { BASE, OVERLAY }`); bisheriger 7-Argument-Konstruktor bleibt (`BASE`, 0). `withApiKey` behält Typ und zIndex. Neue Konstanten (Werte 1:1 aus GPXEditors `MapLayer`): `ES_TOPOIGN`, `HIKE_BIKE_MAP`, `MTB_MAP`, Overlays `CONTOUR_LINES` (90), `HILL_SHADING` (91), `HIKING_TRAILS` (100), `CYCLING_TRAILS` (101), `MTB_TRAILS` (102), `SLOPE_TRAILS` (103), `RAILWAY_LINES` (99); `withoutApiKey()` unverändert. `jsCode()`: `zIndex: n` wenn n ≠ 0; mit `Boolean.getBoolean("tf.geo.map.offlineTiles")` statt URL + Key eine 1×1-transparente PNG-Data-URI (`OFFLINE_TILE`).
  - `public enum ZoomControl { TOP_LEFT("topleft"), TOP_RIGHT("topright"), BOTTOM_LEFT("bottomleft"), BOTTOM_RIGHT("bottomright"), NONE(null) }`.
  - `public enum MapFeature { COORDINATES(List.of("GeoCoordinates.js"), List.of()); List<String> scripts(); List<String> styles() }` – Ressourcen relativ zu `/tf/geo/map/leaflet/`.
  - `MapConfig(List<MapLayer> baseLayers, List<MapLayer> overlays, LatLon initialCenter, int initialZoom, int clusterRadius, int noClusteringFromZoom, ZoomControl zoomControl, Set<MapFeature> features)` – kanonisch; bisheriger 5-Argument-Konstruktor bleibt = (…, `List.of()`, …, `ZoomControl.TOP_LEFT`, `EnumSet.of(COORDINATES)`); `defaults()` unverändert. Kompakt-Konstruktor: Listen/Set kopiert, nicht null; Overlays müssen Typ `OVERLAY` haben, Basis-Layer `BASE` (sonst `IllegalArgumentException`).
  - `setUpMap`: `L.map(… zoomControl: false …)`, danach `L.control.zoom({position})` außer `NONE` (vor allen anderen Controls – gleiche Reihenfolge wie heute); `var overlayMaps = {…}` (immer, ggf. leer); `var controlLayer = L.control.layers(baseMaps, overlayMaps).addTo(myMap);` wenn Basis-Layer + Overlays > 1; Maßstab wie heute; `GeoMap.js`; dann je Feature Styles und Skripte; dann `onMapCreated()`.
- Consumes: Task 3.

- [ ] **Step 1: Failing tests**
  - `MapLayerTest`: `overlayHasTypeAndZIndexInJs` (`RAILWAY_LINES.jsCode()` enthält `zIndex: 99`), `baseLayerJsWithoutZIndex`, `oldConstructorIsBase`, `offlineTilesReplaceUrl` (Property in try/finally gesetzt bzw. entfernt: mit Property Data-URI statt `openstreetmap.org`, ohne Property die URL), `catalogMatchesGpxEditor` (die neuen Konstanten mit Name/URL/Zoom/Attribution/zIndex wie in GPXEditor), `withoutApiKeyUnchanged` (dieselben 10 Namen in derselben Reihenfolge).
  - `MapConfigTest`: `oldConstructorKeepsTodaysMap` (keine Overlays, `TOP_LEFT`, `COORDINATES`), `overlayInBaseListRejected`.
  - `LeafletMapViewTest`: `overlaysAndLayerControl` (Config mit 2 Basis-Layern + 1 Overlay → `Object.keys(overlayMaps)` = [Name], Layer-Control hat 1 Checkbox), `zoomControlTopRightOrNone`, `coordinatesOnlyWithFeature` (ohne Feature `typeof geoCoordinatesText` `undefined`, kein `.geo-coordinates`), `coordinatesFirstInTopLeft` (mit `ZoomControl.TOP_LEFT` und einem danach per JS hinzugefügten `topleft`-Control ist `.geo-coordinates` das erste Kind von `.leaflet-top.leaflet-left`), bestehende Tests zu Koordinaten unverändert grün.
- [ ] **Step 2: RED** – `gradlew build` → Kompilierfehler.
- [ ] **Step 3: Implementieren**; README: Overlays, `MapFeature`, `ZoomControl`, Erweiterungspunkte aus Task 3, Property `tf.geo.map.offlineTiles`.
- [ ] **Step 4: GREEN** – `gradlew build` grün (veröffentlicht 1.1 nach mavenLocal).
- [ ] **Step 5: Commit (GeoHelper)** – `Map: overlays, zoom control, MapFeature (coordinates), layer catalog of GPXEditor, offline tiles for tests`

### Task 5: GeoTagger – Absicherung mit der neuen Basis

**Files (GeoTagger):** Modify `build.gradle` – `systemProperty 'tf.geo.map.offlineTiles', 'true'` in den gemeinsamen Testeinstellungen von `test`, `uiTest`, `uiTestScreen`, **nicht** in `wikiScreenshots` (die Wiki-Bilder brauchen echte Kacheln). Kein Code in `src`.

- [ ] **Step 1:** `gradlew build uiTest` (voller Lauf, ~5 min) → grün mit GeoHelper aus Task 3/4. Rot ⇒ Fehler in GeoHelper beheben (RED-Test in GeoHelper zuerst), nicht in GeoTagger.
- [ ] **Step 2: Commit (GeoTagger)** – `Tests use offline map tiles (GeoHelper 1.1)`

### Task 6: GPXEditor – `TrackMap` erbt von GeoHelpers `LeafletMapView`

**Files (GPXEditor):**
- Modify: `src/main/java/tf/gpx/edit/viewer/TrackMap.java`, `TrackMapCallback.java`, `src/main/java/tf/gpx/edit/leafletmap/MapLayer.java` (`toGeoLayer()`, Standard-Layer aus GeoHelpers Katalog), `MapLayerUsage.java` (nur falls für die Config nötig), `src/main/java/tf/gpx/edit/viewer/MarkerManager.java` (Kommentar/Aufruf `addPNGIcon` bleibt auf `TrackMap`), `src/main/resources/leaflet/MapHelper.js` und `MapHelper.min.js` (löschen: `disableCntrlDrag`, `enableCntrlDrag` samt `myMap.on('mousedown'|'mouseup', …)`, `getLatLngForPoint`, `getPointForLatLng`), `build.gradle` (`tf.geo.map.offlineTiles` in `test`, `uiTest`, `uiTestScreen`, nicht in `onlineTest`), `README.md` (Karte auf GeoHelper)
- Delete: `src/main/java/tf/gpx/edit/leafletmap/LeafletMapView.java`, `MapConfig.java`, `ZoomControlConfig.java`, `ScaleControlConfig.java`, `ControlPosition.java`; Ressourcen `src/main/resources/leaflet/leaflet/` (1.5.1, 1.7.1, 1.8.0, 1.9.4), `leaflet-color-markers/`, `markercluster/`, `QuadKeyTileLayer*.js`, `MousePosition/`, `MousePosition*.js`, `MapCenterCoord/`, `MapCenter*.js`, `leafletmap*.html`
- Test: `src/test/java/tf/gpx/edit/leafletmap/TestMapLayerDefaults.java` (+ `toGeoLayerKeepsValues`)

**Interfaces:**
- Consumes: Task 3/4 (`LeafletMapView(MapCallback)`, `onMapCreated`, `runScript/addStyle(Class, …)`, `execScript`, `MapConfig` kanonisch, `ZoomControl.TOP_RIGHT`, `MapFeature.COORDINATES`, `MapListener.areaSelected`, `MapLayer` mit Typ).
- Produces:
  - `MapLayer.toGeoLayer()` = `new tf.geo.map.MapLayer(name, url, apiKey, minZoom, maxZoom, attribution, TileLayerClass.valueOf(tileLayerClass.name()), type, zIndex)`; Standard-Konstanten über privaten Konstruktor aus der GeoHelper-Konstante (Key = Name).
  - `TrackMap extends tf.geo.map.LeafletMapView`: privater Konstruktor `super(new TrackMapCallback())`, danach `((TrackMapCallback) callback()).setTrackMap(this)` (privater Konstruktor ⇒ keine `this-escape`-Warnung); `initMap()` baut `new MapConfig(base.toGeoLayer…, overlays.toGeoLayer…, center, 10, 40, 15, ZoomControl.TOP_RIGHT, EnumSet.of(MapFeature.COORDINATES))` und ruft `displayMap`; `onMapCreated()` übernimmt den Inhalt von `initialize()` (Skripte über `runScript(TrackMap.class, "/leaflet/…")` / `addStyle(...)`, Aufteilung sofort / `Platform.runLater` wie heute, ohne MousePosition/MapCenterCoord und ohne Leaflet/markercluster-Kopien); `setMapListener` mit `areaSelected(sw, ne, shift)` → `selectGPXWaypointsInBoundingBox("", new BoundingBox(sw.lat, sw.lon, ne.lat - sw.lat, ne.lon - sw.lon), shift)`; eigene Ctrl-Maus-Handler und `selectRect` entfallen. Die Methoden aus Punkt 10 „Für deine Prüfung“ wandern unverändert in `TrackMap`; `getBaselayer()`/`getOverlays()` liefern die beim `initMap` benutzten GPXEditor-Layer.
  - `TrackMapCallback extends MapCallback`: öffentlicher Konstruktor ohne Argument, `void setTrackMap(TrackMap)`; `log`/`error` überschreiben (stdout/stderr wie heute), Rest unverändert.

- [ ] **Step 1: Failing test** – `TestMapLayerDefaults.toGeoLayerKeepsValues` (jeder Standard-Layer: alle Werte gleich, Typ `BASELAYER`→`BASE`, `OVERLAY`→`OVERLAY`) → RED (Kompilierfehler).
- [ ] **Step 2: Umbauen** wie oben; Löschungen; `build.gradle`.
- [ ] **Step 3: GREEN** – `gradlew build uiTest '-PuiTests=tf.gpx.edit.viewer.TrackMapUiTest,tf.gpx.edit.main.MapReinitializeUiTest,tf.gpx.edit.main.MapElevationUiTest' -PofflineCheck` grün, **ohne** Änderung an den Erwartungen aus Task 2; einzige erlaubte Anpassung: `ctrlDragSelectsWaypoints` darf keine Rechtecke unter 3 px benutzen (Ledger, falls nötig). Keine Warnung.
- [ ] **Step 4: Commit** – `TrackMap extends GeoHelper's LeafletMapView; duplicate Leaflet resources and own map base removed`

### Task 7: GPXEditor – Layer-Einstellungen sicher speichern (NPE beim Schließen)

**Files (GPXEditor):**
- Create: `src/main/java/tf/gpx/edit/leafletmap/MapLayerState.java`
- Modify: `src/main/java/tf/gpx/edit/leafletmap/MapLayerUsage.java` (`savePreferences` über `MapLayerState`), `src/main/java/tf/gpx/edit/viewer/TrackMap.java` (implementiert `MapLayerState`)
- Test: `src/test/java/tf/gpx/edit/leafletmap/TestMapLayerUsageSave.java`

**Interfaces:**
- Produces: `public interface MapLayerState { boolean isInitialized(); String getCurrentBaselayer(); Map<String, Boolean> getOverlaysForBaselayer(MapLayer base) }`; `MapLayerUsage`: paketsichtbar `void setMapLayerState(MapLayerState state)` (Standard `TrackMap.getInstance()`); `savePreferences`: ist `!state.isInitialized()`, werden `INITIAL_BASELAYER` und die Overlays je Basis-Layer aus den geladenen Werten geschrieben, die Karte wird nicht gefragt.

- [ ] **Step 1: Failing test** – `TestMapLayerUsageSave` (Test-Knoten, Store vorher mit `INITIAL_BASELAYER` = „OpenTopoMap“ und Overlay „Railways“ an für OpenTopoMap gefüllt, `loadPreferences`): `notInitializedKeepsStoredValues` (Fake mit `isInitialized` false, dessen andere Methoden werfen → nach `savePreferences` dieselben Werte im Store, keine Exception), `initializedTakesMapValues` (Fake liefert „OpenStreetMap“ und Railways aus → gespeichert).
- [ ] **Step 2: RED** – `gradlew build -PofflineCheck` → Kompilierfehler, nach Gerüst rot (NPE/Exception aus dem Fake).
- [ ] **Step 3: Implementieren**.
- [ ] **Step 4: GREEN** – `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.MapReinitializeUiTest' -PofflineCheck` grün.
- [ ] **Step 5: Commit** – `Map layer preferences are kept when GPXEditor closes before the map is loaded`

### Task 8: Abschluss

- [ ] **Step 1: Startzeit messen** – `gradlew installDist`, `tools\measure-startup.ps1` (Hinweis an den Nutzer); Ergebnis gegen den Ausgangswert aus Task 1 ins Ledger. Ziel verfehlt ⇒ Ursache messen (welches Skript/welcher Schritt), beheben, erneut messen, bevor es weitergeht.
- [ ] **Step 2:** Volle Läufe parallel zum frischen Reviewer (opus, nur lesend, Spec + Plan + Ledger, Review Focus 1–5): GeoHelper `gradlew build`, GeoTagger `gradlew build uiTest`, GPXEditor `gradlew build uiTest -PofflineCheck`.
- [ ] **Step 3:** Critical/Important RED→GREEN beheben, Minors sammeln; volle Läufe erneut; `uiTestScreen` in GeoTagger und GPXEditor („Hände weg“, ~8 + x min).
- [ ] **Step 4:** Spec: Plan 3a erledigt, Messwerte, Abweichungen als Entscheidungen mit Datum; READMEs (GeoHelper, GPXEditor). Commits je Repo.
- [ ] **Step 5: Manuelle Prüfung durch den Nutzer:**
  1. GPXEditor (`build\install\GPXEditor\bin\GPXEditor.bat`): Start fühlt sich nicht langsamer an; Karte mit deinem zuletzt gewählten Basis-Layer und deinen Overlays.
  2. Oben links ein Kasten „Mouse: … / Center: …“ (statt zwei), Zoom oben rechts, Maßstab unten links, Layer-Auswahl wie vorher.
  3. Basis-Layer wechseln, Overlay „Railways“ an, wieder zurück: Overlays je Basis-Layer wie gewohnt; Höhenlinien und Bahnlinien zusammen: Bahnlinien liegen oben.
  4. GPX-Datei öffnen: Track, Start/End-Marker, Wegpunkte, Route (Route ziehen/bearbeiten), Punkt auswählen, Marker eines Wegpunkts verschieben, Ctrl + Rechteck wählt Punkte (mit Shift: hinzufügen).
  5. Rechtsklick: Kontextmenü wie vorher; „What is here?“, Suche, Routing, Ruler, Gitternetz, Sonnenauf/-untergang, Zeitzonen, Charts- und Heatmap-Button, Bilder auf der Karte, Playback – je einmal antippen.
  6. Preferences → Import (Kopie deiner Einstellungen): Karte wieder vollständig; GPXEditor schließen und neu starten: Basis-Layer und Overlays wie vor dem Schließen.
  7. GeoTagger (`build\install\GeoTagger\bin\GeoTagger.bat`): Karte, Marker/Cluster, Popup, Ctrl-Auswahl wie vorher; Koordinatenkasten jetzt ganz oben links, Zoom-Control darunter.
