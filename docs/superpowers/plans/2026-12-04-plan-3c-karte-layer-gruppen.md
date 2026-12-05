# Plan 3c – Karte: Layer-Gruppen

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Die Layer-Auswahl der Karte zeigt Basis-Layer und Overlays in Gruppen (Baum statt langer Liste) – in GPXEditor und GeoTagger. Die Gruppen stehen in GeoHelpers Katalog; in GPXEditor kann der Nutzer sie in den Preferences je Layer ändern. `LayerControl.js` wählt den Basis-Layer nach Namen statt nach Position in der Liste.

**Architecture:** GeoHelpers `MapLayer` bekommt eine Komponente `group` (`""` = keine Gruppe); der Katalog setzt sie. `LeafletMapView.setUpMap` baut, sobald ein Layer eine Gruppe hat, statt `L.control.layers` ein `L.control.layers.tree` (Leaflet.Control.Layers.Tree 1.2.0, als Ressource in GeoHelper); `baseMaps`/`overlayMaps` und `controlLayer` bleiben wie heute. GPXEditors `MapLayer` speichert die Gruppe als zehntes Feld im Präferenz-String, `MapLayerTable` zeigt sie in einer Spalte „Group“, `toGeoLayer` reicht sie weiter. GPXEditors `LayerControl.js` ordnet Ereignisse über das Layer-Objekt zu und schaltet den Basis-Layer über `myMap.addLayer` – unabhängig davon, ob die Auswahl flach oder ein Baum ist.

**Tech Stack:** Java 25, GeoHelper 1.1 (`tf.geo.map`), Leaflet 1.8.0, Leaflet.Control.Layers.Tree 1.2.0 (BSD-3-Clause), JavaFX WebView, JUnit 5, TestFX/Monocle.

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) – K12 (F10), K2, K9, K14, K17, K19, R1, Zeile 3c der [Plan-Tabelle](../specs/2026-11-29-gpxeditor-umstellung-design.md#pläne). Vorgänger: [Plan 3a](2026-11-30-plan-3a-karte-basis.md) (Fund `LayerControl.min.js` älter als `.js`), [Plan 3b](2026-12-02-plan-3b-karte-marker-tracks.md) Punkt 13.

## Global Constraints

- Lizenzkopf in jeder neuen .java-Datei, vollständiges Javadoc (alle `@param`/`@return`/`@throws`, `{@code}` für `<…>`), keine Compiler-Warnungen in main und test.
- Tests ohne Netz (`tf.geo.map.offlineTiles` in allen Testtasks), ohne echte Fremdprogramme, ohne die echten Einstellungen (Test-Knoten `tf/gpx/edit/test`, GeoTagger `tf/geotagger/test`).
- **Erweiterungen bleiben Teil des Quellcodes, kein Nachladen aus dem Netz** (K12): Leaflet.Control.Layers.Tree liegt in GeoHelper unter `src/main/resources/tf/geo/map/leaflet/layerstree/`, mit Lizenzdatei.
- **GeoTagger bleibt im Code unverändert:** kein Code in `src` von GeoTagger wird geändert; der Baum kommt über `MapConfig.defaults()` und den Katalog. Seine UI-Tests sind die Absicherung.
- Bestehende Aufrufer von GeoHelpers `MapLayer` kompilieren unverändert (7- und 9-Argument-Konstruktor bleiben).
- **Startzeit (K2, K17):** GPXEditor `tools/measure-startup.ps1 -mapCenter`, alter gegen neuen Build direkt hintereinander (alter Build in einem temporären Worktree), warm gegen warm: „window“ nicht später, „map“ höchstens 10 % langsamer.
- Commits je Repo auf `NoRestForTheWicked`; Pushen macht der Nutzer.
- Testläufe: je Task ein Aufruf pro betroffenem Repo (GeoHelper `gradlew build`, GeoTagger `gradlew build uiTest`, GPXEditor `gradlew build uiTest '-PuiTests=…' -PofflineCheck`); volle Läufe aller drei Repos parallel zum Review und nach den Fixes; `uiTestScreen` in GeoTagger und GPXEditor einmal vor der manuellen Prüfung.

## Für deine Prüfung (vom Plan selbst entschieden)

1. **Gruppenfeld in GeoHelper:** neue letzte Record-Komponente `String group` in `MapLayer` (`""` = ohne Gruppe, `null` wird `""`). Der 9-Argument-Konstruktor bleibt und setzt `""`; der 7-Argument-Konstruktor ebenso. `withApiKey` übernimmt die Gruppe.
2. **Gruppen im Katalog (Vorschlag, englisch wie die Oberfläche):**
   - Basis-Layer „Streets“: OpenStreetMap, Google Roadmap, Bing Maps
   - „Topo“: OpenTopoMap, Google Terrain, DE: TopPlusOpen, ES: Topo (IGN), MapBox (Stil „outdoors“)
   - „Satellite“: Satellite Esri, Google Aerial, Google Hybrid, Bing Aerial, MapBox Satellite
   - „Sport“: Hike & Bike Map, MTB Map, OpenCycleMap
   - Overlays „Terrain“: Contour Lines, Hill Shading; „Trails“: Hiking/Cycling/MTB Trails, Slopes; „Railways“ ohne Gruppe.

   Andere Namen oder eine andere Zuordnung kosten nur die Katalogzeilen. Sag Bescheid, wenn du sie anders willst.

   **Editierbar (Rückfrage des Nutzers 05.12.2026):** In GPXEditor ja: Preferences → Map Layers, Spalte „Group“ (Punkt 9), auch für Katalog-Layer; gespeichert im Präferenz-String (Punkt 8). Der Katalog liefert nur die Vorgabe. GeoTagger hat keine Layer-Einstellungen, dort gelten die Katalog-Gruppen fest.
3. **Baum nur, wenn nötig:** `setUpMap` lädt das Tree-Skript und sein CSS nur, wenn mindestens ein gezeigter Layer eine Gruppe hat **und** eine Layer-Auswahl entsteht (wie heute: mehr als ein Layer). Sonst bleibt alles wie heute: `L.control.layers` oder gar keine Auswahl. Der Baum entsteht so:
   - Gruppen erscheinen in der Reihenfolge ihres ersten Layers in der Liste.
   - Ein Layer ohne Gruppe steht an seiner Stelle auf oberster Ebene.
   - Innerhalb einer Gruppe gilt die Listenreihenfolge.
4. **Gruppen starten zugeklappt, außer der Gruppe des aktiven Basis-Layers.** Das übernimmt `controlLayer.expandSelected()` aus der Tree-Erweiterung: GeoHelper ruft es nach dem Aufbau auf, GPXEditors `setCurrentBaselayer` nach jedem Wechsel. Die Layer-Auswahl selbst klappt wie heute erst bei Mausberührung auf. Willst du alle Gruppen offen haben, ist das eine Option beim Aufbau. Ob es `expandSelected` in Version 1.2.0 gibt, prüft Task 2 beim Vendoren. Fehlt die Funktion, klappt GeoHelper die Gruppe des aktiven Layers selbst auf, über eine eigene kleine Funktion `geoExpandSelectedGroup()` in `GeoMap.js`. GPXEditor ruft dann diese Funktion auf.
5. **Namen als Text:** Die Erweiterung setzt Beschriftungen als HTML. Darum maskiert GeoHelper Gruppen- und Layernamen im Baum, so wie es K20 für Namensschilder festgelegt hat. Folge: Bei „Hike & Bike Map“ (Katalog!) meldet Leaflet in `baselayerchange`/`overlayadd` den maskierten Namen „Hike &amp; Bike Map“. Deshalb ordnet `LayerControl.js` Ereignisse über `e.layer` zu, nicht über `e.name` (Punkt 6). Die Schlüssel von `baseMaps`/`overlayMaps` bleiben die echten Namen.
6. **`LayerControl.js` nach Namen und Layer-Objekt (K12):**
   - `setCurrentBaselayer(name)` nimmt alle anderen Basis-Layer von der Karte und ruft `myMap.addLayer(baseMaps[name])`. Leaflets Auswahl meldet daraufhin selbst `baselayerchange` und setzt das Häkchen. Das gilt für flache Auswahl und Baum gleich und braucht keine Klicks auf `input[i]` und keine privaten Felder der Auswahl.
   - Ohne Auswahl (nur ein Layer) ruft es `baselayerchange` direkt.
   - `getCurrentBaselayer()` liefert den Namen statt des Index.
   - `baselayerchange` und `overlayChanged` suchen den Eintrag über `e.layer`.
   - `TrackMap.getCurrentBaselayer()`/`setCurrentBaselayer(key)` übersetzen zwischen Schlüssel und Name über `getBaselayer()`.
   - **Anpassung an `TrackMapUiTest`:** `setCurrentBaselayer(0/1)` und `getCurrentBaselayer()` in `overlaysPerBaselayerRoundTrip` nutzen Namen.
7. **`LayerControl.js` wird unminifiziert geladen, `LayerControl.min.js` gelöscht.** Vorbild ist K19, dazu eine Ausnahme in `build.gradle` wie bei `MapHelper`/`EditRoutes`/`Routing`. **Das ändert Verhalten und ist deine Entscheidung:** Die `.min.js` ist älter und schaltet beim Wechsel des Basis-Layers die Overlays nicht um (Fund aus 3a). Mit der `.js` gilt, was sie immer wollte:
   - Jeder Basis-Layer hat seine eigenen Overlays.
   - Wechselt man den Basis-Layer, verschwinden die Overlays des alten, und die des neuen erscheinen.

   `TrackMapUiTest.overlaysPerBaselayerRoundTrip` bekommt deshalb diese Erwartung: Overlay nach dem Wechsel weg, nach dem Rückwechsel wieder da. **Willst du das heutige Verhalten behalten** (Overlays bleiben beim Wechsel stehen), übernehme ich es in die `.js` und die Testerwartung bleibt. Empfehlung: das neue Verhalten, weil die gespeicherten Overlays je Basis-Layer sonst nur beim Start wirken.

   **Bedingung des Nutzers (05.12.2026): nur, wenn die Ladezeit beim Start nicht länger wird.** Gemessen wird wie bei K19 (Task 4, Step 1), also Lesen und Ausführen von `LayerControl.js` gegen `LayerControl.min.js`. Zusätzlich vergleicht Task 6 die Startzeit alt gegen neu. Ist die `.js` messbar langsamer, wird sie neu minifiziert, mit demselben Werkzeug wie die übrigen `.min.js` der Ressourcen. Die neue `.min.js` ersetzt dann die alte und wird geladen, die Ausnahme in `build.gradle` entfällt. Das neue Verhalten bleibt in beiden Fällen.
8. **Präferenz-String in GPXEditor:**
   - Die Gruppe kommt als zehntes Feld ans Ende.
   - Gelesen wird mit `split(PREF_STRING_SEP, -1)`, damit eine leere Gruppe am Ende nicht wegfällt.
   - Neun Felder (alter String): Der Layer behält die Gruppe, die er schon hat – ein Katalog-Layer die aus dem Katalog, ein eigener Layer `""`.
   - Zehn Felder: Die gespeicherte Gruppe gilt, auch eine leere. Wer eine Gruppe leert, behält das also.
   - Andere Anzahl: wie heute ignoriert.
9. **Spalte „Group“** in `MapLayerTable` direkt nach „Name“, als Textfeld, editierbar auch für Katalog-Layer. Ein neuer Gruppenname legt eine neue Gruppe an; ein leeres Feld heißt „ohne Gruppe“.
10. **Nicht in diesem Plan:**
    - zIndex (K14, unverändert)
    - eine eigene Gruppenverwaltung über die Spalte hinaus (z. B. Gruppenreihenfolge unabhängig von der Layer-Reihenfolge)
    - Overlays bei einem Wechsel im Baum automatisch aufklappen
    - weitere Erweiterungen nach GeoHelper

## Review Focus

1. **Gespeicherter Basis-Layer in einer zugeklappten Gruppe:** Beim Start (und nach `setCurrentBaselayer`) zeigt die Karte diesen Layer, sein Radioknopf ist gesetzt, seine Gruppe ist aufgeklappt. Tests: `storedBaselayerInGroupIsShown` (GPXEditor, Task 5) und `selectedGroupExpanded` (GeoHelper, Task 2).
2. **Alte Präferenz-Strings (9 Felder):** Sie behalten die Katalog-Gruppe. Eine geleerte Gruppe bleibt nach Speichern und Laden leer. Ein eigener Layer ohne Gruppe bleibt ohne. Tests: `oldPreferenceStringKeepsCatalogGroup`, `emptyGroupSurvivesRoundTrip` und `additionalLayerWithoutGroup` (Task 5).
3. **Wenige oder ungruppierte Layer:** Ein einzelner Layer zeigt keine Auswahl. Nur ungruppierte Layer zeigen die flache Auswahl wie heute, ohne dass das Tree-Skript geladen wird. Tests: `noGroupNoTree` und `singleLayerNoControl` (Task 2).
4. **Neue Seite (Preferences → Import, zweites `displayMap`, K9):** Der Baum steht auf der neuen Seite, Basis-Layer und Overlays je Basis-Layer kommen aus den Einstellungen. Tests: `treeOnSecondPage` (Task 2) und `treeAfterNewPage` (Task 5).
5. **Sonderzeichen in Namen:** „Hike & Bike Map“ und eine Gruppe `<b>A&B</b>` erscheinen wörtlich. Ein Wechsel auf „Hike & Bike Map“ schaltet die Overlays dieses Basis-Layers. Tests: `namesAreText` (Task 2) und `ampersandLayerKeepsOverlays` (Task 5).

---

### Task 1: GeoHelper – Gruppenfeld und Katalog-Gruppen; Ausgangswert Startzeit

**Files (GeoHelper):**
- Modify: `src/main/java/tf/geo/map/MapLayer.java`, `README.md` (Abschnitt Layer: Gruppen)
- Test: `src/test/java/tf/geo/map/MapLayerTest.java` (bestehend oder neu)

**Interfaces:**
- Produces:
  - `public record MapLayer(String name, String url, String apiKey, int minZoom, int maxZoom, String attribution, TileLayerClass tileLayerClass, LayerType type, int zIndex, String group)` – kanonisch. `null` → `""`.
  - Bleiben: 9-Argument-Konstruktor (Gruppe `""`) und 7-Argument-Konstruktor.
  - Neu: `public MapLayer withGroup(String group)`.
  - `public boolean hasGroup()`: `!group.isEmpty()`.
  - `withApiKey(key)` übernimmt die Gruppe.
  - Konstanten: `public static final String GROUP_STREETS = "Streets"`, `GROUP_TOPO = "Topo"`, `GROUP_SATELLITE = "Satellite"`, `GROUP_SPORT = "Sport"`, `GROUP_TERRAIN = "Terrain"`, `GROUP_TRAILS = "Trails"`.
  - Die Katalog-Konstanten tragen die Gruppen nach „Für deine Prüfung“ Punkt 2.

- [ ] **Step 1: Ausgangswert Startzeit** (vor jeder Änderung)
  - In GPXEditor `gradlew installDist` ausführen.
  - Den Build nach `%TEMP%\gpxeditor-3c-old` kopieren; er dient in Task 6 als „alt“.
  - Einmal `tools\measure-startup.ps1 -mapCenter` laufen lassen. Vorher den Nutzer informieren: Die Fenster gehen fünfmal auf und zu, etwa 2 min.
  - Die Mediane ins Ledger `sdd-plan-3c/progress.md` eintragen.
- [ ] **Step 2: Failing tests**
  - `catalogGroups`: `OPENSTREETMAP.group()` = `"Streets"`, `SATELLITE_ESRI` = `"Satellite"`, `HIKE_BIKE_MAP` = `"Sport"`, `CONTOUR_LINES` = `"Terrain"`, `SLOPE_TRAILS` = `"Trails"`, `RAILWAY_LINES.hasGroup()` = false. Jeder Layer aus `withoutApiKey()` hat eine Gruppe.
  - `oldConstructorsHaveNoGroup`: 7- und 9-Argument-Konstruktor ergeben `group()` = `""`.
  - `nullGroupIsEmpty`.
  - `withApiKeyKeepsGroup`: `MAPBOX.withApiKey("k").group()` = `"Topo"`.
  - `withGroupChangesOnlyGroup`.
- [ ] **Step 3: RED** – `gradlew build` endet mit Kompilierfehler.
- [ ] **Step 4: Implementieren**, README ergänzen.
- [ ] **Step 5: GREEN** – `gradlew build` ist grün und veröffentlicht 1.1 nach mavenLocal.
- [ ] **Step 6: Commit** – `MapLayer: optional group; catalog layers grouped (Streets, Topo, Satellite, Sport, Terrain, Trails)`

### Task 2: GeoHelper – Baum in der Layer-Auswahl

**Files (GeoHelper):**
- Create:
  - `src/main/resources/tf/geo/map/leaflet/layerstree/L.Control.Layers.Tree.js`
  - `src/main/resources/tf/geo/map/leaflet/layerstree/L.Control.Layers.Tree.css`
  - `src/main/resources/tf/geo/map/leaflet/layerstree/LICENSE`

  Alle drei unverändert aus dem npm-Paket `leaflet.control.layers.tree` 1.2.0. Download: `https://registry.npmjs.org/leaflet.control.layers.tree/-/leaflet.control.layers.tree-1.2.0.tgz`, in ein eigenes leeres Verzeichnis im Scratchpad entpacken. SHA-256 des Tarballs ins Ledger, Herkunft in die README.
- Modify:
  - `src/main/java/tf/geo/map/LeafletMapView.java`:
    - `setUpMap` baut den Baum.
    - Neue paketsichtbare statische Methode `layerTree(List<MapLayer>)` für den Test ohne Seite.
  - `README.md`: Baum, Herkunft und Lizenz der Erweiterung, Verhalten nach Punkt 3/4.
- Test: `src/test/java/tf/geo/map/LayerTreeTest.java` (neu, ohne Seite), `LeafletMapViewTest.java`

**Interfaces:**
- Consumes: `MapLayer.group()`, `hasGroup()` (Task 1).
- Produces:
  - `static String layerTree(List<MapLayer> layers)`: JS-Ausdruck eines Arrays von Knoten.
    - Ein Layer wird zu `{label: <HTML-maskierter Name>, layer: baseMaps|overlayMaps[<JSON-Name>]}`.
    - Eine Gruppe wird zu `{label: <HTML-maskierte Gruppe>, collapsed: true, children: [...]}`.
    - Reihenfolge nach Punkt 3.
    - Die Maskierung ersetzt `&`, `<`, `>`, `"`, `'`. Der Name geht als JSON-String in die Klammer und wird damit auch JS-sicher.
  - Auf der Seite, wenn mindestens ein Layer eine Gruppe hat und die Auswahl entsteht:
    - `var controlLayer = L.control.layers.tree(<Basis-Baum>, <Overlay-Baum oder null>, {namedToggle: true}).addTo(myMap); controlLayer.expandSelected();`
    - Vorher einmal je Seite `L.Control.Layers.Tree.js` und `.css` laden, auf dem Weg, auf dem `GeoMap.css` geladen wird.
    - Ohne Gruppe bleibt der Aufruf wie heute. `baseMaps`, `overlayMaps`, `controlLayer` und die Reihenfolge der Controls (K13) bleiben gleich.

- [ ] **Step 1: Failing tests**
  - `LayerTreeTest`:
    - `groupsInOrderOfFirstLayer`: Liste A(„X“), B(„“), C(„Y“), D(„X“) ergibt Knoten X[A, D], B, Y[C].
    - `labelsAreHtmlEscaped`: Name `Hike & Bike` ergibt das Label `Hike &amp; Bike`, der Schlüssel bleibt `baseMaps["Hike & Bike"]`.
    - `noGroupsFlatList`.
  - `LeafletMapViewTest`, mit Seite:
    - `groupedLayersShowTree`: Basis-Layer OSM, OpenTopoMap, Satellite Esri sowie Overlays Contour Lines und Railways.
      - `typeof L.Control.Layers.Tree` ist `function`.
      - Je Basis-Layer ein Radio und je Overlay eine Checkbox (wie `layerControlEntries` heute).
      - Die Gruppenköpfe „Streets“, „Topo“, „Satellite“, „Terrain“ erscheinen als Text. Ihre Klasse steht in `L.Control.Layers.Tree.js` 1.2.0; beim Vendoren nachsehen und im Test benutzen.
      - Railways steht auf oberster Ebene.
    - `selectedGroupExpanded`: Startet die Karte auf OpenTopoMap, ist die Gruppe „Topo“ aufgeklappt und „Satellite“ zugeklappt. Nach `myMap.addLayer(baseMaps['Satellite Esri'])` und `controlLayer.expandSelected()` ist der Radioknopf von Satellite Esri gesetzt.
    - `noGroupNoTree`: Layer ohne Gruppe ergeben `typeof L.Control.Layers.Tree` = `undefined`, und die Auswahl hat so viele Einträge wie heute.
    - `singleLayerNoControl`: ein einziger Layer mit Gruppe ergibt kein `.leaflet-control-layers` und kein Tree-Skript.
    - `treeOnSecondPage`: nach einem zweiten `displayMap` stehen Baum und Gruppenköpfe wieder da.
    - `namesAreText`: Ein Basis-Layer mit dem Namen `Hike & Bike Map` in der Gruppe `<b>A&B</b>` erscheint wörtlich (`textContent`), es gibt kein `<b>`-Element in der Auswahl und kein `SEVERE` im Log. Nach einem Klick auf seinen Radioknopf meldet `myMap.on('baselayerchange')` `e.layer === baseMaps['Hike & Bike Map']`.
- [ ] **Step 2: RED** – `gradlew build` → `LayerTreeTest` kompiliert nicht; die Seitentests sind rot.
- [ ] **Step 3: Implementieren**; README ergänzen.
- [ ] **Step 4: GREEN** – `gradlew build` ist grün, die bestehenden Layer-Tests bleiben unverändert grün.
- [ ] **Step 5: Commit** – `Layer control as tree (Leaflet.Control.Layers.Tree 1.2.0) once a layer has a group`

### Task 3: GeoTagger – Absicherung

Kein Code in `src`. GeoTagger bekommt den Baum über `MapConfig.defaults()`.

- [ ] **Step 1:** `gradlew build uiTest` muss grün sein. Ist ein Test rot, weil er die Layer-Auswahl als flache Liste erwartet: Ursache ins Ledger, dann den Nutzer fragen. Testerwartungen werden nicht stillschweigend geändert.
- [ ] **Step 2:** Ergebnis ins Ledger. `uiTestScreen` folgt erst in Task 6. Es gibt keinen Commit, außer der Nutzer hat in Step 1 eine Änderung freigegeben.

### Task 4: GPXEditor – `LayerControl.js` nach Namen und Layer-Objekt, unminifiziert

Dieser Task läuft noch mit flacher Auswahl: GPXEditors `toGeoLayer` reicht bis Task 5 keine Gruppe weiter.

**Files (GPXEditor):**
- Modify:
  - `src/main/resources/leaflet/LayerControl.js`
  - `src/main/java/tf/gpx/edit/viewer/TrackMap.java`: Laden ohne `MIN_EXT` (Zeile ~492), `getCurrentBaselayer()`/`setCurrentBaselayer(String)` über Namen (Zeilen ~2102/~2132)
  - `build.gradle`: Ausnahme für `LayerControl.js` neben den K19-Skripten
  - `src/test/java/tf/gpx/edit/main/TrackMapUiTest.java`: nach Punkt 6 und 7
- Delete: `src/main/resources/leaflet/LayerControl.min.js`

**Interfaces:**
- Produces (JS):
  - `setCurrentBaselayer(name)` und `getCurrentBaselayer()` liefern bzw. nehmen einen Namen. Unbekannte Namen ändern nichts und schreiben `jscallback.log`.
  - `baselayerchange(e)` und `overlayChanged(e, value)` suchen über `e.layer`.
  - Der Start ruft `baselayerchange({layer: baselayerList[0].layer})` auf.
  - Nach jedem Wechsel `controlLayer.expandSelected()`, falls `controlLayer` diese Funktion hat.
- Java: `TrackMap.setCurrentBaselayer(String layerKey)` schickt `setCurrentBaselayer(<JSON-Name>)`. `getCurrentBaselayer()` liest den Namen und gibt den Schlüssel des Layers mit diesem Namen aus `getBaselayer()` zurück; wird keiner gefunden, den ersten.

- [ ] **Step 0: Ladezeit messen (Bedingung zu Punkt 7)** – zuerst die heutige `.js` nach Task 4 umbauen, dann Lesen und Ausführen messen: einmal die neue `.js`, einmal die alte `.min.js`, jeweils mehrere Läufe in der Seite, wie bei K19. Werte ins Ledger.
  - Ist die `.js` nicht langsamer, läuft der Task wie beschrieben weiter.
  - Ist sie langsamer, wird die neue `.js` minifiziert. `TrackMap` lädt dann weiter `LayerControl.min.js`, es gibt keine Ausnahme in `build.gradle`, und `minifiedLayerControlGone` entfällt. Steht das Werkzeug der übrigen `.min.js` nicht fest, wird der Nutzer gefragt.
- [ ] **Step 1: Failing tests** in `TrackMapUiTest`
  - `overlaysPerBaselayerRoundTrip` nach Punkt 7, mit Namen statt Index:
    - `setCurrentBaselayer(<Name base>)`, Overlay per Checkbox einschalten.
    - Wechsel auf `other`: Das Overlay ist nicht mehr auf der Karte, `getOverlaysForBaselayer(other)` liefert dafür false.
    - Zurück auf `base`: Das Overlay ist wieder auf der Karte, `getCurrentBaselayer()` liefert den Namen von `base`.
    - Aufräumen wie heute.
  - `currentBaselayerByKey`: `TrackMap.setCurrentBaselayer(bases.get(1).getKey())`, danach gilt `myMap.hasLayer(baseMaps[<Name>])` und `TrackMap.getCurrentBaselayer()` liefert den Schlüssel, jeweils für den zweiten und den ersten Basis-Layer.
  - `minifiedLayerControlGone`: Die Klassenpfad-Ressource `leaflet/LayerControl.min.js` gibt es nicht mehr, `leaflet/LayerControl.js` gibt es.
- [ ] **Step 2: RED** – `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.TrackMapUiTest' -PofflineCheck`.
- [ ] **Step 3: Implementieren**, `.min.js` löschen, Ausnahme in `build.gradle`.
- [ ] **Step 4: GREEN** – derselbe Aufruf ist grün. Mutationsprobe: in `baselayerchange` wieder `e.name` vergleichen. Das darf erst in Task 5 (`ampersandLayerKeepsOverlays`) rot werden; im Ledger notieren.
- [ ] **Step 5: Commit** – `LayerControl.js: base layer by name, events by layer object; loaded unminified, stale LayerControl.min.js removed (overlays now switch per base layer)`

### Task 5: GPXEditor – Gruppe in `MapLayer`, Präferenzen und Tabelle

**Files (GPXEditor):**
- Modify:
  - `src/main/java/tf/gpx/edit/leafletmap/MapLayer.java`: Feld `myGroup`, `getGroup()`/`setGroup(String)`, `toPreferenceString`, `fromPreferenceString`, `toGeoLayer`, Konstruktor aus `tf.geo.map.MapLayer`
  - `src/main/java/tf/gpx/edit/leafletmap/MapLayerTable.java`: Spalte „Group“ nach „Name“
- Test:
  - `src/test/java/tf/gpx/edit/leafletmap/MapLayerPreferenceTest.java` (neu; Präferenzen nur über den Test-Knoten)
  - `src/test/java/tf/gpx/edit/main/TrackMapUiTest.java`

**Interfaces:**
- Consumes: der 10-Argument-Konstruktor `tf.geo.map.MapLayer` und `group()` aus Task 1, der Baum aus Task 2, `setCurrentBaselayer(name)` aus Task 4.
- Produces: `public String getGroup()`, `public void setGroup(String group)` (`null` → `""`); Präferenz-String nach Punkt 8.

- [ ] **Step 1: Failing tests**
  - `MapLayerPreferenceTest`:
    - `groupRoundTrip`: Ein Layer mit Gruppe `"Mine"` übersteht `toPreferenceString` und `fromPreferenceString`.
    - `oldPreferenceStringKeepsCatalogGroup`: Ein Katalog-OSM bekommt den 9-Feld-String von heute (`toPreferenceString` ohne Gruppe nachgebaut) und behält `getGroup()` = `"Streets"`; die übrigen Felder stammen aus dem String.
    - `emptyGroupSurvivesRoundTrip`: Die Gruppe von OSM auf `""` setzen, Präferenz-String schreiben und lesen ergibt `""`.
    - `additionalLayerWithoutGroup`: Ein eigener Layer aus einem 9-Feld-String hat `""`.
    - `wrongFieldCountIgnored`: 8 und 11 Felder ändern nichts.
    - `toGeoLayerPassesGroup`.
  - `TrackMapUiTest`:
    - `layerControlEntries` bleibt mit ihren Zählungen; zusätzlich gibt es je Gruppe der aktivierten Layer einen Gruppenkopf.
    - `storedBaselayerInGroupIsShown`: `setCurrentBaselayer` auf einen Basis-Layer, dessen Gruppe nicht die des ersten ist; danach zeigt die Karte ihn, sein Radioknopf ist gesetzt und seine Gruppe aufgeklappt.
    - `ampersandLayerKeepsOverlays`: „Hike & Bike Map“ in den aktivierten Layern des Test-Knotens sicherstellen. Auf ihm ein Overlay einschalten, auf einen anderen Basis-Layer wechseln und zurück: Das Overlay ist wieder da, `getOverlaysForBaselayer(Hike & Bike)` liefert true.
    - `treeAfterNewPage`: der Weg von Preferences → Import, wie im K9-Test aus 3a. Danach stehen die Gruppenköpfe wieder da, und `getCurrentBaselayer()` ist der vorher gesetzte Basis-Layer.
- [ ] **Step 2: RED** – `gradlew build uiTest '-PuiTests=tf.gpx.edit.leafletmap.MapLayerPreferenceTest,tf.gpx.edit.main.TrackMapUiTest' -PofflineCheck`. `MapLayerPreferenceTest` ist ein normaler Unit-Test; falls `uiTests` ihn nicht aufnimmt, läuft er im `build`-Teil desselben Aufrufs.
- [ ] **Step 3: Implementieren**: Feld, String, Spalte (Textfeld wie „Name“, Commit setzt `setGroup`), `toGeoLayer`.
- [ ] **Step 4: GREEN** – derselbe Aufruf ist grün. Mutationsprobe: `split` ohne `-1` lässt `emptyGroupSurvivesRoundTrip` rot werden.
- [ ] **Step 5: Commit** – `Map layers: group per layer (preferences, column "Group"); layer control shows groups as tree`

### Task 6: Abschluss

- [ ] **Step 1: Messen**
  - `gradlew installDist` ausführen.
  - `tools\measure-startup.ps1 -mapCenter` zuerst gegen den alten Build aus `%TEMP%\gpxeditor-3c-old`, direkt danach gegen den neuen (K17). Vorher den Nutzer informieren.
  - Die Werte ins Ledger.
  - Wird das Ziel verfehlt, die Ursache messen (Tree-Skript, unminifiziertes `LayerControl.js`), beheben und erneut messen.
- [ ] **Step 2:** Volle Läufe parallel zum frischen Reviewer: GeoHelper `gradlew build`, GeoTagger `gradlew build uiTest`, GPXEditor `gradlew build uiTest -PofflineCheck`. Der Reviewer läuft mit opus, nur lesend, bekommt Spec, Plan und Ledger und prüft Review Focus 1–5.
- [ ] **Step 3:** Critical/Important RED→GREEN beheben, Minors sammeln. Volle Läufe erneut, dann `uiTestScreen` in GeoTagger und GPXEditor. Vorher den Nutzer warnen: Hände weg, etwa 8 + x min.
- [ ] **Step 4:** Spec und READMEs nachziehen, dann Commits je Repo:
  - Spec: Plan 3c als erledigt eintragen, mit den Messwerten.
  - Spec: Abweichungen als Entscheidungen K24 ff. mit Datum. Dazu gehört deine Entscheidung zu Punkt 7, als Nachtrag zum Fund `LayerControl.min.js` aus 3a.
  - READMEs von GeoHelper und GPXEditor.
- [ ] **Step 5: Manuelle Prüfung durch den Nutzer** (`build\install\GPXEditor\bin\GPXEditor.bat` mit deinen echten Einstellungen):
  1. Der Start fühlt sich nicht langsamer an. Maus auf die Layer-Auswahl: Gruppen erscheinen, nur die Gruppe des aktiven Basis-Layers ist offen, Railways steht ohne Gruppe da.
  2. Basis-Layer in einer anderen Gruppe wählen: Die Karte wechselt. Nach einem Neustart ist dieser Layer wieder aktiv, und seine Gruppe ist offen.
  3. Overlays je Basis-Layer (Punkt 7): Auf OpenStreetMap „Contour Lines“ einschalten, auf OpenTopoMap wechseln – die Höhenlinien verschwinden. Zurück auf OpenStreetMap – sie sind wieder da. Nach einem Neustart gilt dasselbe.
  4. „Hike & Bike Map“: Name richtig geschrieben, Wechsel und Overlays wie in Punkt 3.
  5. Preferences → Map Layers:
     - Die Spalte „Group“ zeigt die Gruppen.
     - Einen Layer in eine neue Gruppe „Test“ stecken und bei einem anderen die Gruppe leeren, dann OK.
     - Nach einem Neustart (Map-Layer-Änderungen wirken wie bisher erst dann – Korrektur nach dem Review) zeigt die Karte „Test“, der andere Layer steht auf oberster Ebene; nach einem weiteren Neustart ist beides noch so.
  6. Preferences → Import (Kopie deiner Einstellungen): Der Baum ist wieder da.
  7. Alle Layer bis auf einen abschalten: Es gibt keine Layer-Auswahl mehr. Danach den alten Stand wiederherstellen.
  8. GeoTagger (`build\install\GeoTagger\bin\GeoTagger.bat`): Die Layer-Auswahl zeigt Gruppen, der Wechsel des Basis-Layers funktioniert, Marker und Tracks verhalten sich wie vorher.
