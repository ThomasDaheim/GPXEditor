# Plan 3d – Karte: tote Dienste ersetzen, Baum-Zustand merken

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Alle Kartenquellen und Dienste der drei Repos funktionieren wieder oder sind bewusst entfernt, eine wiederholbare Online-Prüfung zeigt tote URLs künftig an, und der Layer-Baum merkt sich geöffnete und geschlossene Gruppen über einen Neustart hinweg – in GPXEditor und GeoTagger.

**Architecture:** GeoHelpers Katalog (`tf.geo.map.MapLayer`) bekommt neue URLs bzw. verliert tote Layer; eine Tabelle „abgelöste Katalog-URL → aktuelle URL“ in GeoHelper lässt GPXEditor gespeicherte alte URLs beim Laden ersetzen. Ein neuer Gradle-Task `onlineTest` in GeoHelper prüft jede Katalog-URL gegen das Netz. Für den Baum liefert `LeafletMapView` die offenen Gruppen und `MapConfig` nimmt sie beim Start entgegen; beide Apps speichern sie in einem eigenen Präferenz-Schlüssel (Regel aus K27). GPXEditors Overpass-Suche bekommt eine erreichbare Instanz, einen eigenen User-Agent und eine Fehlermeldung.

**Tech Stack:** Java 25, GeoHelper 1.1 (`tf.geo.map`), Leaflet 1.8.0, Leaflet.Control.Layers.Tree 1.2.0, JavaFX WebView, JUnit 5, TestFX/Monocle, `java.net.http.HttpClient`.

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) – K12, K24, K27 (Regel: Format bestehender Präferenzen nie ändern), Befunde „Tote Kachel-Dienste“ und „Wünsche aus der manuellen Prüfung von 3c“, R1. Vorgänger: [Plan 3c](2026-12-04-plan-3c-karte-layer-gruppen.md).

## Global Constraints

- Lizenzkopf in jeder neuen .java-Datei, vollständiges Javadoc (alle `@param`/`@return`/`@throws`, `{@code}` für `<…>`), keine Compiler-Warnungen in main und test.
- Normale Tests ohne Netz (`tf.geo.map.offlineTiles` in allen Testtasks), ohne echte Fremdprogramme, ohne die echten Einstellungen (Test-Knoten `tf/gpx/edit/test`, GeoTagger `tf/geotagger/test`). Netz nur im neuen GeoHelper-Task `onlineTest` (Tag `online`, nicht Teil von `build`) und in GPXEditors bestehendem `onlineTest`.
- **Präferenzen (K27):** kein bestehendes Präferenzformat ändern; neue Werte in neue Schlüssel. Ältere GPXEditor-/GeoTagger-Versionen müssen die Einstellungen weiter lesen können, auch parallel gestartet.
- Bestehende Aufrufer von GeoHelpers `MapLayer` und `MapConfig` kompilieren unverändert (vorhandene Konstruktoren bleiben).
- **Startzeit (K2, K17):** GPXEditor `tools/measure-startup.ps1 -mapCenter`, alter gegen neuen Build direkt hintereinander, warm gegen warm: „window“ nicht später, „map“ höchstens 10 % langsamer.
- Commits je Repo auf `NoRestForTheWicked`; Pushen macht der Nutzer. GeoHelper nie nach mavenLocal veröffentlichen, während Tests eines anderen Repos laufen.
- Testläufe: je Task ein Aufruf pro betroffenem Repo (GeoHelper `gradlew build`, GeoTagger `gradlew build uiTest`, GPXEditor `gradlew build uiTest '-PuiTests=…' -PofflineCheck`); volle Läufe aller drei Repos parallel zum Review und nach den Fixes; `uiTestScreen` in GeoTagger und GPXEditor einmal vor der manuellen Prüfung.

## Bestandsaufnahme (10.12.2026, je URL ein echter Abruf)

| Quelle | Wo | Ergebnis |
|---|---|---|
| OSM, OpenTopoMap, Satellite Esri, Google (4), Bing (2), TopPlusOpen, IGN | GeoHelper-Katalog | funktionieren |
| Waymarked Trails (4 Overlays), OpenRailwayMap | GeoHelper-Katalog | funktionieren, transparente PNGs |
| OpenCycleMap, MapBox, MapBox Satellite | GeoHelper-Katalog | brauchen Key (401 ohne) – unverändert |
| **Hike & Bike Map** (`tiles.wmflabs.org/hikebike`) | GeoHelper-Katalog | **tot** (Host existiert nicht mehr) |
| **MTB Map** (`tile.mtbmap.cz`) | GeoHelper-Katalog | **tot** (keine Verbindung) |
| **Contour Lines** (`maps.heigit.org/openmapsurfer`) | GeoHelper-Katalog | **tot** (410 Gone) |
| **Hill Shading** (`tiles.wmflabs.org/hillshading`) | GeoHelper-Katalog | **tot** (Host existiert nicht mehr) |
| Hill Shading des Nutzers (ArcGIS `World_Shaded_Relief`) | GPXEditor-Präferenzen | funktioniert, aber deckendes JPG – verdeckt die Karte |
| GeoNames, Mapbox-Geocoding/-Matching, ORS Höhe/Routing (`api.heigit.org`) | GeoHelper, GPXEditor | brauchen Key, antworten |
| SRTM-Downloads (ESA, viewfinderpanoramas) | GeoHelper | funktionieren |
| Nominatim (Suche, Routing), ipapi.co, Hilfe-/Wiki-Links | GPXEditor, GeoTagger | funktionieren (ipapi drosselt bei vielen Starts: 429) |
| **Overpass** (`overpass-api.de`, Umgebungssuche im Kontextmenü) | GPXEditor `TrackMap.searchItems` | **gesperrt:** Java-User-Agent → „permanently banned“, mit App-User-Agent Zeitüberschreitung |

Auskommentierte Liste in GPXEditors `MapLayer.java` (GPS Visualizer): noch erreichbar sind die ArcGIS-Dienste (`World_Shaded_Relief`, `World_Topo_Map`, `World_Terrain_Base`, `NatGeo_World_Map`), OpenTopoMap, Thunderforest (nur mit Key, sonst Wasserzeichen) und OpenSeaMap; Komoot, 4UMaps, OpenMapSurfer-Relief, Stamen und CalTopo-Relief sind tot.

Alternativen (je Kachel geprüft): **Hill Shading** – Waymarked Trails `https://hillshading.waymarkedtrails.org/srtm/{z}/{x}/{-y}.png` (transparent, ohne Key, Kacheln bis Zoom 16); Esri `Elevation/World_Hillshade` (deckend). **Höhenlinien** – keine freie, transparente Overlay-Quelle gefunden; Höhenlinien zeigen OpenTopoMap und TopPlusOpen schon als Basis-Layer. **Hike & Bike** – CyclOSM `https://{s}.tile-cyclosm.openstreetmap.fr/cyclosm/{z}/{x}/{y}.png` (ohne Key, bis Zoom 20); OpenTopoMap; freemap.sk Outdoor.

## Für deine Prüfung (vom Plan selbst entschieden)

1. **Hill Shading → Waymarked Trails** (`…/srtm/{z}/{x}/{-y}.png`, Kacheln bis Zoom 16, Attribution „Hillshading: waymarkedtrails.org (SRTM)“). Transparent, also keine Deckkraft-Einstellung nötig. `{-y}` (TMS-Zählung) kann Leaflet 1.8 im URL-Muster selbst; es braucht keine neue `TileLayerClass`. Eine neue Klasse hätte die alte GPXEditor-Version gebrochen (sie kennt nur STANDARD/MAPBOX/QUADKEY).
2. **Gespeicherte alte URLs werden beim Laden ersetzt.** GPXEditor liest die URL eines Katalog-Layers aus den Präferenzen, eine neue Katalog-URL käme also nie bei dir an. GeoHelper führt deshalb eine Tabelle abgelöster Katalog-URLs; GPXEditor ersetzt beim Laden eine gespeicherte URL, die darin steht. **Für dich heißt das:** Dein Hill Shading steht auf ArcGIS `World_Shaded_Relief` – ich nehme diese URL mit in die Tabelle, damit dein Hill Shading nach dem Update nicht mehr deckt. Willst du deine ArcGIS-URL behalten, streiche ich sie aus der Tabelle.
3. **Contour Lines fliegt aus dem Katalog** (beide Apps). Eine freie transparente Quelle gibt es nicht; Höhenlinien zeigen OpenTopoMap und DE: TopPlusOpen. Deine gespeicherten Häkchen für Contour Lines bleiben ungenutzt in der Registry (die alte Version liest sie weiter).
4. **Hike & Bike Map und MTB Map fliegen aus dem Katalog.** Neu im GeoHelper-Katalog: **„CyclOSM“** (Gruppe „Sport“), auch in `withoutApiKey()` – GeoTagger bekommt damit eine Sport-Karte. **GPXEditor nimmt CyclOSM nicht in seine Standardliste auf**, weil du CyclOSM schon als eigenen Layer hast (zwei Layer gleichen Namens würden sich in `baseMaps` überschreiben).
5. **Keine Deckkraft-Spalte.** Mit dem transparenten Hill Shading braucht es sie nicht (YAGNI). Wenn du sie trotzdem willst (z. B. für eigene deckende Overlays), ist das ein eigener kleiner Schritt.
6. **Overpass:** Instanz als neue Einstellung `overpassUrl` (Preferences, unter „Search URL“), Vorgabe ist die Instanz, die in Task 4 Step 1 von deinem Rechner aus antwortet (Kandidaten: `overpass-api.de`, `overpass.private.coffee`, `overpass.kumi.systems`). Dazu User-Agent `GPXEditor/<Version> (+https://github.com/ThomasDaheim/GPXEditor)`, POST als `application/x-www-form-urlencoded` (heute falsch `application/json`) und bei einem Fehler eine Meldung statt Stille (offener Punkt „Overpass-Fehlermeldung“ aus 3b).
7. **Online-Prüfung:** neuer GeoHelper-Task `gradlew onlineTest` (Tag `online`): je Katalog-Layer ohne Key eine Kachel bei Innsbruck, erwartet HTTP 200 und einen Bild-Content-Type; Layer mit Key: Antwort 401/403 gilt als „lebt“. Dazu die SRTM-Quellen per HEAD. Läuft nie in `build`, nur auf Zuruf.
8. **Baum-Zustand:** gemerkt werden die **Namen der offenen Gruppen** (beide Bäume zusammen). Gespeichert beim Beenden (GPXEditor auch beim Speichern der Präferenzen), neuer Schlüssel `mapExpandedGroups` in beiden Apps, Format `[ Topo ::: Trails ]`, `[  ]` = alle zu. Ist nichts gespeichert, gilt das Verhalten aus 3c (Gruppe des aktiven Basis-Layers offen). Ist etwas gespeichert, gilt nur das Gespeicherte – auch wenn die Gruppe des aktiven Layers zu war.
9. **Nicht geändert:** Google-Kacheln (inoffizielle Endpunkte, funktionieren), MapBox-Stile `…-v11` (alt, funktionieren), ipapi.co (429 nur bei vielen Starts kurz hintereinander).

## Review Focus

1. **Alte GPXEditor-Version parallel:** liest nach dem Lauf der neuen Version alle Layer und schreibt keine eigenen Layer leer zurück; die neuen Schlüssel stören sie nicht. Test: `newKeysLeaveLayerStringsReadableByOldVersion` (Task 3).
2. **Gespeicherte URL eines Katalog-Layers:** eine abgelöste URL wird ersetzt, eine vom Nutzer geänderte andere URL bleibt. Tests: `retiredUrlReplacedOnLoad`, `ownUrlKept` (Task 3).
3. **Gespeicherter Baum-Zustand mit Gruppen, die es nicht mehr gibt** (z. B. umbenannte Gruppe): kein Fehler, die übrigen Gruppen wie gespeichert. Test: `unknownStoredGroupIgnored` (Task 2).
4. **Gruppe gleichen Namens in beiden Bäumen** (Nutzer legt Basis-Gruppe „Trails“ an): beide folgen demselben gespeicherten Zustand, kein Fehler. Test: `sameGroupNameInBothTrees` (Task 2).
5. **Overpass antwortet nicht / mit Fehler:** Meldung an den Nutzer, kein hängendes UI, kein Stacktrace als einzige Spur. Test: `overpassErrorShowsMessage` (Task 4).

---

### Task 1: GeoHelper – Katalog: tote Layer ersetzen/entfernen, abgelöste URLs, Online-Prüfung

**Files (GeoHelper):**
- Modify: `src/main/java/tf/geo/map/MapLayer.java`, `build.gradle` (Task `onlineTest`, `test` schließt Tag `online` aus), `README.md` (Katalog, Online-Prüfung)
- Create: `src/test/java/tf/geo/map/CatalogOnlineTest.java`
- Test: `src/test/java/tf/geo/map/MapLayerTest.java`, `src/test/java/tf/geo/map/LeafletMapViewTest.java` (CONTOUR_LINES → HILL_SHADING/HIKING_TRAILS)

**Interfaces:**
- Produces:
  - `MapLayer.HILL_SHADING` mit URL `https://hillshading.waymarkedtrails.org/srtm/{z}/{x}/{-y}.png`, maxZoom 16, Attribution `Hillshading: <a href="https://waymarkedtrails.org">waymarkedtrails.org</a> (SRTM)`, Gruppe „Terrain“, zIndex 91.
  - `MapLayer.CYCLOSM` = Basis-Layer `"CyclOSM"`, `https://{s}.tile-cyclosm.openstreetmap.fr/cyclosm/{z}/{x}/{y}.png`, 0–20, Attribution `<a href="https://www.cyclosm.org">CyclOSM</a> | Map data &copy; OpenStreetMap contributors`, Gruppe „Sport“; in `withoutApiKey()` hinter DE_TOPOPLUSOPEN.
  - Entfernt: `HIKE_BIKE_MAP`, `MTB_MAP`, `CONTOUR_LINES`.
  - `public static Optional<String> replacementUrl(String storedUrl)` – aktuelle URL für eine abgelöste Katalog-URL, sonst leer. Einträge: die alte Hill-Shading-URL `https://tiles.wmflabs.org/hillshading/{z}/{x}/{y}.png` und `https://services.arcgisonline.com/ArcGIS/rest/services/World_Shaded_Relief/MapServer/tile/{z}/{y}/{x}.jpg` → neue Hill-Shading-URL (Punkt 2).

- [ ] **Step 1: Failing tests in `MapLayerTest`**

```java
@Test void hillShadingTransparentTms() {
    assertEquals("https://hillshading.waymarkedtrails.org/srtm/{z}/{x}/{-y}.png", MapLayer.HILL_SHADING.url());
    assertEquals(16, MapLayer.HILL_SHADING.maxZoom());
    assertEquals(MapLayer.GROUP_TERRAIN, MapLayer.HILL_SHADING.group());
}
@Test void cyclosmInCatalogWithoutKey() {
    assertTrue(MapLayer.withoutApiKey().contains(MapLayer.CYCLOSM));
    assertEquals(MapLayer.GROUP_SPORT, MapLayer.CYCLOSM.group());
    assertEquals(20, MapLayer.CYCLOSM.maxZoom());
}
@Test void retiredUrlsReplaced() {
    assertEquals(Optional.of(MapLayer.HILL_SHADING.url()), MapLayer.replacementUrl("https://tiles.wmflabs.org/hillshading/{z}/{x}/{y}.png"));
    assertEquals(Optional.of(MapLayer.HILL_SHADING.url()), MapLayer.replacementUrl(
            "https://services.arcgisonline.com/ArcGIS/rest/services/World_Shaded_Relief/MapServer/tile/{z}/{y}/{x}.jpg"));
    assertEquals(Optional.empty(), MapLayer.replacementUrl(MapLayer.OPENSTREETMAP.url()));
    assertEquals(Optional.empty(), MapLayer.replacementUrl(null));
}
```
`catalogGroups` anpassen (ohne Hike & Bike/MTB/Contour, mit CyclOSM). In `LeafletMapViewTest` jede Verwendung von `CONTOUR_LINES` durch `HILL_SHADING` ersetzen (Gruppe „Terrain“ bleibt, Erwartungen der Baumnamen entsprechend „Hill Shading“).

- [ ] **Step 2:** `gradlew test --tests 'tf.geo.map.MapLayerTest'` → FAIL (Symbole fehlen / alte URL).
- [ ] **Step 3: Katalog ändern** wie unter Interfaces; `replacementUrl` über eine `Map.of(...)`.
- [ ] **Step 4: `CatalogOnlineTest`** (`@Tag("online")`): für jeden Layer aus `withoutApiKey()` plus `HILL_SHADING`, `HIKING_TRAILS`, `CYCLING_TRAILS`, `MTB_TRAILS`, `SLOPE_TRAILS`, `RAILWAY_LINES` eine Kachel z=12, x=2170, y=1450 (`{s}`→`a`, `{q}`→Quadkey aus x/y/z, `{-y}`→`2^z-1-y`), `HttpClient` mit User-Agent `GeoHelper-catalog-check`, Timeout 20 s; erwartet 200 und `Content-Type` beginnt mit `image/`. Für `OPENCYCLEMAP`, `MAPBOX`, `MAPBOX_SATELLITE` ohne Key: Status 401 oder 403. SRTM: HEAD auf `N47E011` (SRTM1) und `M32` (SRTM3) → 200. Jede Abweichung in einer Sammelmeldung (alle Layer prüfen, dann einmal `fail`).
- [ ] **Step 5: `build.gradle`:** `test { useJUnitPlatform { excludeTags 'online' } }`, neuer Task `onlineTest` (Test, `includeTags 'online'`, ohne `tf.geo.map.offlineTiles`).
- [ ] **Step 6:** `gradlew build` → grün; `gradlew onlineTest` einmal → grün (Ergebnis in den Commit-Text).
- [ ] **Step 7: Commit** „Catalog: hill shading from Waymarked Trails, CyclOSM; dead Hike & Bike, MTB Map, contour lines removed; onlineTest“.

### Task 2: GeoHelper – Baum-Zustand auslesen und beim Start vorgeben

**Files (GeoHelper):**
- Modify: `src/main/java/tf/geo/map/MapConfig.java`, `src/main/java/tf/geo/map/LeafletMapView.java`, `src/main/resources/tf/geo/map/leaflet/LayersTreeState.js`, `README.md`
- Create: `src/main/java/tf/geo/map/ExpandedGroups.java`
- Test: `src/test/java/tf/geo/map/LeafletMapViewTest.java`, `src/test/java/tf/geo/map/ExpandedGroupsTest.java`

**Interfaces:**
- Produces:
  - `MapConfig`: neue letzte Komponente `Set<String> expandedGroups` (`null` = nicht vorgegeben → Verhalten aus 3c); bestehende Konstruktoren setzen `null`; `public MapConfig withExpandedGroups(Set<String> groups)`.
  - `LeafletMapView`: `public Optional<Set<String>> getExpandedGroups()` – Namen der offenen Gruppen beider Bäume; leer, solange die Karte nicht bereit ist oder kein Baum da ist.
  - `ExpandedGroups` (final, statisch): `public static String toPreference(Set<String> groups)` → `"[ a ::: b ]"` (sortiert, `"[  ]"` für leer); `public static Optional<Set<String>> fromPreference(String value)` → leer für `null`/`""`/ungültig, sonst die Menge (auch leer).
  - JS: `geoExpandedGroups()` in `LayersTreeState.js` liefert die Namen als Array.

- [ ] **Step 1: Failing tests**

```java
// ExpandedGroupsTest
@Test void roundTrip() {
    assertEquals(Optional.of(Set.of("Topo", "Trails")), ExpandedGroups.fromPreference(ExpandedGroups.toPreference(Set.of("Trails", "Topo"))));
    assertEquals("[ Topo ::: Trails ]", ExpandedGroups.toPreference(Set.of("Trails", "Topo")));
}
@Test void emptyStoredMeansAllClosed() { assertEquals(Optional.of(Set.of()), ExpandedGroups.fromPreference("[  ]")); }
@Test void nothingStored() {
    assertEquals(Optional.empty(), ExpandedGroups.fromPreference(""));
    assertEquals(Optional.empty(), ExpandedGroups.fromPreference(null));
    assertEquals(Optional.empty(), ExpandedGroups.fromPreference("Topo"));
}

// LeafletMapViewTest
@Test void expandedGroupsReadBack() {   // Gruppen auf/zu klicken (toggleGroup aus 3c), dann lesen
    // Start: Topo offen (expandSelected); Satellite öffnen, Topo schließen
    assertEquals(Optional.of(Set.of("Satellite")), FxTestSupport.onFx(map::getExpandedGroups)...);
}
@Test void storedGroupsAtStart() {      // withExpandedGroups(Set.of("Satellite", "Terrain"))
    assertEquals(Boolean.TRUE, js(map, groupOpen("Satellite")));
    assertEquals(Boolean.TRUE, js(map, groupOpen("Terrain")));
    assertEquals(Boolean.FALSE, js(map, groupOpen("Topo")));   // aktiver Basis-Layer, aber nicht gespeichert
}
@Test void unknownStoredGroupIgnored() { // Set.of("Gone", "Satellite") → Satellite offen, kein Fehler, getExpandedGroups = {Satellite}
}
@Test void sameGroupNameInBothTrees() { // Basis-Layer mit Gruppe "Trails" + Overlay-Gruppe "Trails", gespeichert {"Trails"} → beide offen
}
@Test void noTreeNoGroups() { // nur ungruppierte Layer → getExpandedGroups() == Optional.empty()
}
```

- [ ] **Step 2:** `gradlew test --tests 'tf.geo.map.*'` → FAIL.
- [ ] **Step 3:** `layerTree(...)` setzt bei vorgegebener Menge `collapsed: !groups.contains(name)` je Gruppe; `setUpMap` ruft `controlLayer.expandSelected()` nur ohne Vorgabe. `getExpandedGroups()` über `execScript("geoExpandedGroups();")` (Muster wie `markerIdAt`), `JSObject` → Menge.
- [ ] **Step 4:** `gradlew build` → grün.
- [ ] **Step 5: Commit** „Layer tree: expanded groups can be read and given at the start (MapConfig.expandedGroups)“; danach `gradlew publishToMavenLocal` (keine anderen Tests laufen).

### Task 3: GPXEditor – Katalog übernehmen, abgelöste URLs, Baum-Zustand

**Files (GPXEditor):**
- Modify: `src/main/java/tf/gpx/edit/leafletmap/MapLayer.java` (Konstanten, Default-Listen, `fromPreferenceString`), `MapLayerUsage.java` (Default-Aktivierung, Speichern/Laden des Baum-Zustands), `MapLayerState.java`, `src/main/java/tf/gpx/edit/viewer/TrackMap.java` (`initMap`, `getExpandedGroups`), `src/main/java/tf/gpx/edit/helper/GPXEditorPreferences.java` (`MAP_EXPANDED_GROUPS("mapExpandedGroups", "", String.class)`)
- Test: `src/test/java/tf/gpx/edit/leafletmap/TestMapLayerGroup.java`, neu `src/test/java/tf/gpx/edit/leafletmap/TestMapLayerUrls.java`, `src/test/java/tf/gpx/edit/main/MapReinitializeUiTest.java`, `TrackMapUiTest.java`

**Interfaces:**
- Consumes: Task 1 (`CYCLOSM` nicht in GPXEditors Liste, `replacementUrl`), Task 2 (`withExpandedGroups`, `getExpandedGroups`, `ExpandedGroups`).
- Produces: `MapLayerState.getExpandedGroups()` als `default Optional<Set<String>>` → `Optional.empty()` (bestehende Test-Stubs kompilieren weiter); `TrackMap` überschreibt es mit `super.getExpandedGroups()`.

- [ ] **Step 1: Failing tests**
  - `TestMapLayerUrls.retiredUrlReplacedOnLoad`: Hill-Shading-Kopie liest einen 9-Feld-String mit der wmflabs-URL → `getURL()` ist die neue Katalog-URL; ebenso mit der ArcGIS-`World_Shaded_Relief`-URL.
  - `TestMapLayerUrls.ownUrlKept`: OpenStreetMap-Kopie liest `https://example.org/{z}/{x}/{y}.png` → bleibt.
  - `TestMapLayerUrls.newKeysLeaveLayerStringsReadableByOldVersion`: nach `savePreferences` (Test-Knoten) hat jeder `maplayer-*`-Wert genau 9 Felder (`split(SEP)` ohne -1) und `mapExpandedGroups` ist ein eigener Schlüssel.
  - `TestMapLayerGroup.catalogGroups` ohne `HIKE_BIKE_MAP`/`CONTOUR_LINES`.
  - `TrackMapUiTest.expandedGroupsStoredAndRestored`: Gruppe „Satellite“ per Klick öffnen, `savePreferences` → `mapExpandedGroups` enthält „Satellite“; neue Seite (`initialize`) → „Satellite“ offen.
  - `MapReinitializeUiTest.ampersandLayerKeepsOverlays`: Hike & Bike gibt es nicht mehr – stattdessen ein eigener Test-Layer `"A & B Map"` (OSM-URL, offline-Kachel) über `MapLayerUsage` angelegt und im `finally` gelöscht.
- [ ] **Step 2:** `gradlew test --tests 'tf.gpx.edit.leafletmap.*'` → FAIL.
- [ ] **Step 3:** Konstanten `HIKE_BIKE_MAP`, `MTB_MAP`, `CONTOUR_LINES` und ihre Default-Aktivierung entfernen; in `fromPreferenceString` nach dem Lesen `MapLayer.replacementUrl(myURL).ifPresent(...)` nur für Katalog-Layer (`!additional`). `MapLayerUsage.savePreferences`: bei geladener Karte `mapState.getExpandedGroups().ifPresent(g -> MAP_EXPANDED_GROUPS.put(ExpandedGroups.toPreference(g)))`. `TrackMap.initMap`: `ExpandedGroups.fromPreference(MAP_EXPANDED_GROUPS.getAsString())` → `config.withExpandedGroups(...)`.
- [ ] **Step 4:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.TrackMapUiTest,tf.gpx.edit.main.MapReinitializeUiTest' -PofflineCheck` → grün.
- [ ] **Step 5: Commit** „Map layers: catalog of GeoHelper (no dead layers), retired URLs replaced, layer tree remembers open groups“.

### Task 4: GPXEditor – Overpass

**Files (GPXEditor):**
- Modify: `src/main/java/tf/gpx/edit/viewer/TrackMap.java` (`searchItems` → eigene Klasse), `GPXEditorPreferences.java` (`OVERPASS_URL("overpassUrl", <Instanz aus Step 1>, String.class)`), `src/main/java/tf/gpx/edit/main/PreferenceEditor.java` (Feld „Overpass URL:“ unter „Search URL“)
- Create: `src/main/java/tf/gpx/edit/viewer/OverpassSearch.java`
- Test: `src/test/java/tf/gpx/edit/viewer/TestOverpassSearch.java` (lokaler `HttpServer` aus dem JDK, kein Netz), ein Online-Test im bestehenden `onlineTest`

**Interfaces:**
- Produces: `OverpassSearch(String endpoint, HttpClient client)`; `public String search(String overpassQuery) throws IOException` – POST `data=<query>` als `application/x-www-form-urlencoded`, User-Agent `GPXEditor/<Version> (+https://github.com/ThomasDaheim/GPXEditor)`, Timeout 30 s; Status ≠ 200 oder Antwort mit `"remark"`/`"error"` → `IOException` mit lesbarer Meldung.

- [ ] **Step 1: Instanz bestimmen (einmalig, kein Test):** je Kandidat (`https://overpass-api.de/api/interpreter`, `https://overpass.private.coffee/api/interpreter`, `https://overpass.kumi.systems/api/interpreter`) eine POST-Abfrage `[out:json];node(around:500,47.26,11.39)[amenity=cafe];out;` mit dem User-Agent oben. Vorgabe = erste mit HTTP 200 und JSON mit `elements`. Ergebnis als Ruling ins Ledger und in die Spec.
- [ ] **Step 2: Failing tests** `TestOverpassSearch`: `sendsFormAndUserAgent` (Server prüft Content-Type, `data=`-Body, User-Agent beginnt mit `GPXEditor/`), `returnsJson`, `overpassErrorShowsMessage` (Server antwortet 429 bzw. `{"remark":"runtime error…"}` → `IOException`, Meldung enthält Status bzw. Text).
- [ ] **Step 3:** `OverpassSearch` umsetzen; `TrackMap.searchItems` nutzt sie im Hintergrund-Thread und zeigt bei `IOException` über `ShowAlerts` „Overpass search failed: <Meldung>“; Endpunkt aus `OVERPASS_URL`.
- [ ] **Step 4:** `gradlew build -PofflineCheck` → grün; `gradlew onlineTest --tests '*Overpass*'` einmal → grün.
- [ ] **Step 5: Commit** „Overpass search: reachable instance as preference, own User-Agent, form encoding, error message“.

### Task 5: GeoTagger – Baum-Zustand merken

**Files (GeoTagger):**
- Modify: `src/main/java/tf/geotagger/main/GeoTaggerPreferences.java` (`MAP_EXPANDED_GROUPS("mapExpandedGroups", "", …)`), `MapPane.java` (`start` mit `MapConfig.defaults().withExpandedGroups(...)`, neue Methode `Optional<Set<String>> getExpandedGroups()`), `GeoTagger.java` (`stop` speichert vor `mapPane.dispose()`)
- Test: bestehende Map-UI-Testklasse von GeoTagger (neuer Test `expandedGroupsStoredAndRestored`)

**Interfaces:**
- Consumes: Task 2.

- [ ] **Step 1: Failing test** `expandedGroupsStoredAndRestored`: nach dem Start Gruppe „Satellite“ öffnen, `stop()`-Pfad bzw. `GeoTagger.stop()` ausführen → `mapExpandedGroups` im Test-Knoten enthält „Satellite“; Neustart der Karte → „Satellite“ offen. Zusätzlich: mit `"[  ]"` gespeichert → keine Gruppe offen.
- [ ] **Step 2:** `gradlew build uiTest` → FAIL (nur der neue Test).
- [ ] **Step 3:** umsetzen.
- [ ] **Step 4:** `gradlew build uiTest` → grün.
- [ ] **Step 5: Commit** „Map: layer tree remembers open groups (GeoHelper 1.1)“.

### Task 6: Startzeit, Doku, Abschluss

- [ ] **Step 1: Startzeit** alter gegen neuen GPXEditor-Build direkt hintereinander (K17), Ergebnis in die Spec.
- [ ] **Step 2: Spec:** Entscheidungen K29 (Katalog: Hill Shading Waymarked, CyclOSM, Entfernungen, abgelöste URLs), K30 (Baum-Zustand, Schlüssel `mapExpandedGroups`), K31 (Overpass-Instanz und User-Agent), K32 (Online-Prüfung `onlineTest`); Plan-Tabelle Zeile 3d; Befunde „Tote Kachel-Dienste“ und „Wünsche … 3c“ als erledigt markieren. READMEs von GeoHelper, GPXEditor, GeoTagger.
- [ ] **Step 3:** volle Läufe aller drei Repos, `uiTestScreen` in GeoTagger und GPXEditor, `installDist` beider Apps.
- [ ] **Step 4: Manuelle Prüfung (Nutzer):**
  1. GPXEditor: Hill Shading zeigt Relief **über** der Karte, die Karte bleibt sichtbar (auch mit deiner bisherigen ArcGIS-Einstellung).
  2. Hike & Bike Map, MTB Map und Contour Lines sind weg; dein eigenes CyclOSM ist da.
  3. Gruppen auf-/zuklappen, GPXEditor beenden und neu starten: Baum wie verlassen. Dasselbe nach Preferences → Import.
  4. Rechtsklick auf die Karte → eine Suche (z. B. Cafés): Ergebnisse erscheinen; Overpass-URL in den Preferences auf eine ungültige Adresse stellen → verständliche Meldung; zurückstellen.
  5. Alte GPXEditor-Version parallel starten und beenden, dann die neue: alle eigenen Layer und Keys sind noch da.
  6. GeoTagger: CyclOSM in „Sport“, Hill Shading transparent, Baum-Zustand nach Neustart erhalten.
