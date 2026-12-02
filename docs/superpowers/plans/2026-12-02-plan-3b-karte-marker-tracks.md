# Plan 3b – Karte: Marker & Tracks über GeoHelpers ID-API

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `TrackMap` zeichnet Marker und Linien nicht mehr über globale JS-Variablen (`marker17`, `circleMarker3`, `track5`), sondern über GeoHelpers ID-API. Was beide Apps brauchen (Marker mit eigenen PNG-Icons, Kreis-Marker, Tooltip, Namensschild, Hervorhebung, Klick/Ziehen/Hover über IDs, Linien mit Linienstil und Tooltip, Ziehen eines Linienpunkts), liegt danach in GeoHelper. Dazu wird der Fund des Nutzers behoben: Wer einen Trackpunkt verschiebt, sieht die Linie sofort am neuen Ort.

**Architecture:** GeoHelpers `MapMarker` bekommt ein Icon (`MapIcon`: Farbe, PNG oder Kreis) und Optionen (`MarkerOptions`: Cluster, ziehbar, klickbar, zIndex, Namensschild, Hervorhebung, Linienpunkt); der bisherige 5-Argument-Konstruktor bleibt und bildet GeoTaggers Verhalten ab. `TrackLine` bekommt Linienstil und Tooltip, `LeafletMapView` die Methoden `registerIcon`, `setTrackStyle` und den Rückruf `markerHovered`. `TrackMap` behält seine Logik und seine `BidiMap`s (die Schlüssel sind ab jetzt IDs statt Variablennamen), hält alle gewünschten Marker in einer Map und schickt sie am Ende jeder Aktion mit einem `showMarkers` (nur die Unterschiede gehen an die Seite). GPXEditors eigenes JS (Routen bearbeiten, Routing, Suche) greift über `geoTrackLines(id)` und `geoIcon(name)` zu.

**Tech Stack:** Java 25, GeoHelper 1.1 (`tf.geo.map`), Leaflet 1.8.0, Leaflet.Editable, JavaFX WebView, JUnit 5, TestFX/Monocle.

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) – F1, R1, K1, K2, K6, K9, Skizze 3b in der [Plan-Tabelle](../specs/2026-11-29-gpxeditor-umstellung-design.md#pläne), Fund „verschobener Trackpunkt zeichnet Linie nicht neu“ (02.12.2026). Vorgänger: [Plan 3a](2026-11-30-plan-3a-karte-basis.md), Punkt 10 „Für deine Prüfung“.

## Global Constraints

- Lizenzkopf in jeder neuen .java-Datei, vollständiges Javadoc (alle `@param`/`@return`/`@throws`, `{@code}` für `<…>`), keine Compiler-Warnungen in main und test.
- Tests ohne Netz (`tf.geo.map.offlineTiles` ist in allen Testtasks gesetzt), ohne echte Fremdprogramme, ohne die echten Einstellungen (Test-Knoten `tf/gpx/edit/test`, GeoTagger `tf/geotagger/test`).
- **`TrackMapUiTest` bleibt grün**, ohne Änderung an seinen Erwartungen; einzige erlaubte Anpassungen siehe „Für deine Prüfung“ Punkt 9.
- **GeoTagger bleibt unverändert:** kein Code in `src` von GeoTagger wird geändert. `new MapMarker(id, position, title, color, selected)`, `MapMarker.color()`, `new TrackLine(points, color)`, `showMarkers`, `showTrack`, `showPosition`, `geoMarkers[id]` im JS verhalten sich wie heute. Seine UI-Tests sind die Absicherung.
- **Startzeit (K2):** `tools/measure-startup.ps1 -mapCenter` vorher (Task 1) und nachher (Task 7), warm gegen warm auf demselben Rechnerstand (K17): „window“ nicht später, „map“ höchstens 10 % langsamer als der Ausgangswert.
- Erweiterungen bleiben Teil des Quellcodes; was beide Apps nutzen, liegt in GeoHelper unter `src/main/resources/tf/geo/map/leaflet/`, was nur GPXEditor nutzt, in GPXEditors `src/main/resources/leaflet/`.
- Commits je Repo auf `NoRestForTheWicked`; Pushen macht der Nutzer.
- Testläufe: je Task ein Aufruf pro betroffenem Repo (GPXEditor `gradlew build uiTest '-PuiTests=…' -PofflineCheck`, GeoHelper `gradlew build`, GeoTagger `gradlew build uiTest`); volle Läufe aller drei Repos parallel zum Review und nach den Fixes; `uiTestScreen` in GeoTagger und GPXEditor einmal vor der manuellen Prüfung.

## Für deine Prüfung (vom Plan selbst entschieden)

1. **Ursache des Funds (Vermutung, Task 1 prüft sie):** `TrackMap.addTrack` schreibt die Linienpunkte mit `%f`, also auf 6 Nachkommastellen gerundet; der Auswahl-Kreis steht mit voller Genauigkeit. `startDragMarker` in `MapHelper.js` sucht den Punkt in der Linie mit `LatLng.equals` (Toleranz 1e-9) – bei Geräten mit 7 und mehr Nachkommastellen findet es ihn nicht, die Linie bleibt stehen. Die Charakterisierungs-Testdatei hat genau 6 Stellen, deshalb fiel es dort nicht auf. Task 1 reproduziert das mit 8 Stellen (RED) und behebt es erst im alten Code (volle Genauigkeit in `addTrack`); ab Task 3 findet GeoHelper den Punkt über seinen Index statt über Koordinaten, und nach dem Loslassen zeichnet `TrackMap` Linie und Start/End-Marker aus den GPX-Daten neu (Task 5).
2. **IDs behalten das heutige Namensschema:** `marker<n>`, `circleMarker<n>`, `track<n>`, `route<n>` aus einem Zähler. So bleibt `TrackMaps` Logik mit `fileWaypoints`, `trackWaypoints`, `routes`, `NOT_SHOWN` usw. unverändert; nur die Bausteine darunter wechseln. Keine neue ID-Systematik in diesem Plan.
3. **Ein `showMarkers` pro Aktion:** `TrackMap` sammelt alle gewünschten Marker in `LinkedHashMap<String, MapMarker> mapMarkers` und ruft am Ende jeder öffentlichen Methode, die Marker ändert, `flushMarkers()` (= `showMarkers(mapMarkers.values())`). Bisher ging jeder Marker mit 1–3 eigenen `execScript`-Aufrufen an die Seite; jetzt sind es einer für die Icons und einer für die Marker. Die Liste der Methoden steht in Task 5.
4. **`MapMarker` neu geschnitten:** kanonisch `MapMarker(String id, LatLon position, String title, MapIcon icon, MarkerOptions options)`. Der alte Konstruktor `(id, position, title, MarkerColor color, boolean selected)` bleibt und bildet GeoTaggers „selected“ ab: nicht geclustert, ziehbar, zIndex 1000; sonst geclustert, nicht ziehbar, zIndex 0; immer klickbar. `color()` bleibt als Methode (Farbe oder `null`). Das Feld `selected` entfällt als Bestandteil – GeoTagger liest es nicht, nur GeoHelpers eigene Tests.
5. **Icons in GeoHelper:** `sealed interface MapIcon permits MarkerColor, PngIcon, CircleIcon`. Ein PNG wird pro Seite einmal an die Seite geschickt (`geoAddIcon`), danach nur sein Name; eine neue Seite (zweites `displayMap`, K9) bekommt es wieder. GPXEditors Flag `MarkerIcon.availableInLeaflet` und `TrackMarker.js` (Icon-Klassen `CustomIcon8/12/16/24/32/Long`) entfallen; die drei genutzten Größen werden als `PngIcon`-Maße gebaut (24×24 Anker 12/13, 8×8 Anker 3/4, „Long“ 8×88 Anker 4/84). Nebenbei behoben: Nach Preferences → Import fehlten die PNG-Icons auf der neuen Seite, weil das Flag „schon geladen“ stehen blieb (Test in Task 6).
6. **`ColorMarker` entfällt:** Werte und Icon-Namen sind identisch zu GeoHelpers `MarkerColor` (K6: Doppeltes entfällt).
7. **Klick auf Linien entfällt:** `addClickToLayer` auf Tracks ruft heute `selectMarker` mit einem Track-Namen auf; `selectGPXWaypointFromMarker` findet dazu nichts und tut nichts. GeoHelper bekommt deshalb keinen Linien-Klick.
8. **Neue Datei anzeigen räumt nur noch GPX-Marker und -Linien ab:** Heute löscht `clearMarkersAndTracks` jeden `L.Marker`/`L.Path` der Karte – auch die Linien von Sonnenauf/-untergang, eine Ruler-Messung und die Cluster-Symbole der Bild-Icons (die danach halb fehlen). Künftig entfernt es nur, was `TrackMap` selbst gezeigt hat (Marker über `showMarkers(leer)`, Linien über `removeTrack`, vorher `disableEdit` der Routen); Suchergebnisse, Routing und Playback räumt `setGPXWaypoints` wie heute eigens ab. **Wenn du das alte Verhalten willst, sag es** – dann löscht `clearMarkersAndTracks` zusätzlich wie bisher alle übrigen Pfade.
9. **Zwei Anpassungen an `TrackMapUiTest` (Erwartung bleibt):** `markerDragMovesWaypoint` sucht den Marker in `geoMarkers` statt in `window` und meldet das Ziehen über `jscallback.markerMoved(id, 47.5, 11.5)` statt `moveMarker(var, …)` – erwartet wird weiter, dass der Wegpunkt auf 47.5/11.5 steht. `scriptsOfAllFeaturesLoaded` prüft `geoIcon` statt `CustomIcon24`, weil `TrackMarker.js` entfällt. Beides steht im Ledger.
10. **`.min.js` der geänderten Skripte entfallen:** GPXEditor lädt bisher von `MapHelper`, `EditRoutes` und `Routing` die minifizierte Datei (Closure-Ausgabe, von Hand nicht sinnvoll änderbar; die Drift zeigt schon der Fund zu `LayerControl.min.js`). Diese drei lädt `TrackMap` künftig als `.js` und ihre `.min.js` werden gelöscht – zusammen rund 25 KB mehr zu parsen, die Startzeit-Messung zeigt, ob das zählt. Andere `.min.js` bleiben.
11. **Namensschild-Stil nach GeoHelper:** Die CSS-Regel `.waypoint-name` aus GPXEditors `leaflet.css` wandert als `.geo-label` in eine neue `GeoMap.css` in GeoHelper (gleiche Werte); in `leaflet.css` und `leaflet.min.css` wird die Regel gelöscht (nur löschen, kein neues Minifizieren).
12. **Hover über GeoHelper:** Das Kontextmenü braucht „welcher Wegpunkt liegt unter der Maus“ (heute `registerWaypoint`/`deregisterWaypoint` je Marker). Weil GeoHelper Marker bei jeder Änderung neu anlegt, würden eigene JS-Handler verloren gehen; deshalb meldet GeoHelper `MapListener.markerHovered(id, position, entered)` für jeden Marker. GeoTagger ignoriert das (leere Default-Methode). Hover und Werkzeuge an Routen (`registerRoute`, Leaflet.Editable) bleiben in GPXEditors `EditRoutes.js`.
13. **Nicht in diesem Plan:** Suchergebnisse und Bild-Icons (eigene Layer in GPXEditor, R1) – sie holen ihr Icon nur noch über `geoIcon(name)`; Layer-Gruppen (3c); `LayerControl.min.js` neu erzeugen (Entscheidung des Nutzers offen).

## Review Focus

1. **GeoTagger:** Cluster, ziehbarer ausgewählter Marker obenauf, Popup an geclustertem Marker, `markerIdAt`, Ctrl-Auswahl, Tracks mit Farbe – gleich wie vorher, alle UI-Tests grün ohne Änderung.
2. **Wechsel zwischen Einträgen/Dateien:** keine übrig gebliebenen Marker, Kreise, Namensschilder, Linien oder Leaflet.Editable-Eckpunkte; die Route der neuen Auswahl ist wieder bearbeitbar (Test `noLeftoversAfterOtherItem`, Task 5).
3. **Neue Seite (Preferences → Import, K9):** Icons, Marker und Linien erscheinen auf der neuen Seite; kein Aufruf landet in der alten (Test `iconsAfterNewPage`, Task 6).
4. **Sonderzeichen in Texten:** Wegpunkt-/Tracknamen mit `'`, `"`, `\`, Zeilenumbruch und `</script>` erscheinen wörtlich in Tooltip, Namensschild und Linien-Tooltip, ohne Skriptfehler (Tests `textsAreEscaped` in GeoHelper, Task 2, und `fileWaypointIconAndLabel`, Task 6).
5. **Viele Punkte:** eine Datei mit 5000 Trackpunkten und 500 Wegpunkten wird nicht langsamer angezeigt als vorher – Dauer von `setGPXWaypoints` bis „alles auf der Karte“ in Task 1 und Task 7 gemessen (`TrackMapMarkerUiTest.largeFileTiming`, gibt nur aus, kein Assert), Werte im Ledger.

---

### Task 1: GPXEditor – Ausgangswerte und Fund reproduzieren, im alten Code beheben

**Files (GPXEditor):**
- Create: `src/test/java/tf/gpx/edit/main/MapTestSupport.java` (paketsichtbare statische Helfer, aus `TrackMapUiTest` herausgezogen: `fx`, `js`, `jsInt`, `jsString`, `countLayers`, `polylines`, `waitFor`, `show`, `loadGpx(robot, controller, folder, name, content)`; `TrackMapUiTest` nutzt sie, Erwartungen unverändert), `src/test/java/tf/gpx/edit/main/TrackMapMarkerUiTest.java` (Tag `UI`, Start wie `TrackMapUiTest`)
- Modify: `src/test/java/tf/gpx/edit/main/TrackMapUiTest.java` (nur Helfer-Aufrufe), `src/main/java/tf/gpx/edit/viewer/TrackMap.java` (`addTrack`: Koordinaten mit voller Genauigkeit, z. B. `Double.toString`, wie `addCircleMarker`)

- [ ] **Step 1: Startzeit messen** – `gradlew installDist`, `tools\measure-startup.ps1 -mapCenter` (Hinweis an den Nutzer: GPXEditor-Fenster gehen fünfmal auf und zu, ~2 min); Mediane als **Ausgangswert** ins Ledger.
- [ ] **Step 2: Failing tests** in `TrackMapMarkerUiTest` (Testdatei je Test generiert, Koordinaten mit `%.8f`):
  - `movedTrackPointRedrawsLine` – ein Track, ein Segment mit 10 Punkten ab `47.00123456/11.00123456`; Datei gezeigt; Punkt 3 per `setSelectedGPXWaypoints(List.of(p3), false, false, false)` ausgewählt; den einzigen `L.CircleMarker` (über `myMap.eachLayer` gefunden) ziehen per `c.fire('mousedown'); myMap.fire('mousemove', {latlng: L.latLng(47.01, 11.01)}); c.fire('mouseup')`. Erwartet: `p3` steht auf 47.01/11.01 (1e-9); der Punkt mit Index 3 der Linie steht auf 47.01/11.01 (1e-9); alle anderen Linienpunkte unverändert.
  - `largeFileTiming` – generierte Datei mit 5000 Trackpunkten (ein Segment) und 500 Wegpunkten; Zeit von `show(...)` bis `polylines() == 1` und Markeranzahl stabil; Ausgabe `TIMING setGPXWaypoints <ms>` nach stdout, kein Assert.
- [ ] **Step 3: RED** – `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.TrackMapMarkerUiTest,tf.gpx.edit.main.TrackMapUiTest' -PofflineCheck` → `movedTrackPointRedrawsLine` rot (Linienpunkt unverändert), `TrackMapUiTest` grün. Ist der Test aus einem anderen Grund rot, Ursache klären, bevor es weitergeht (Ledger). `TIMING`-Wert als Ausgangswert ins Ledger.
- [ ] **Step 4: Beheben** – `addTrack` mit voller Genauigkeit.
- [ ] **Step 5: GREEN** – gleicher Aufruf grün; Mutationsprobe: `%f` kurz zurück → rot.
- [ ] **Step 6: Commit** – `Moving a selected track point moves its line point again (coordinates of the line no longer rounded to 6 digits)`

### Task 2: GeoHelper – Marker mit Icons und Optionen

**Files (GeoHelper):**
- Create: `src/main/java/tf/geo/map/MapIcon.java`, `PngIcon.java`, `CircleIcon.java`, `MarkerOptions.java`, `LinePoint.java`, `src/main/resources/tf/geo/map/leaflet/GeoMap.css`
- Modify: `MarkerColor.java` (`implements MapIcon`), `MapMarker.java`, `MapListener.java`, `MapCallback.java`, `LeafletMapView.java` (`showMarkers`, `markerJson`, `registerIcon`, `setUpMap` lädt `GeoMap.css`, `displayMap` leert die registrierten Icons), `GeoMap.js` (`geoUpdateMarkers`, Icons, Accessoren), `README.md`
- Test: `src/test/java/tf/geo/map/MapMarkerTest.java` (neu), `MarkerDiffTest.java`, `LeafletMapViewTest.java`

**Interfaces:**
- Produces:
  - `public sealed interface MapIcon permits MarkerColor, PngIcon, CircleIcon`.
  - `public record PngIcon(String name, String base64, int width, int height, int anchorX, int anchorY) implements MapIcon` – Name nicht leer.
  - `public record CircleIcon(int radius, String color, String fillColor, int weight, double fillOpacity) implements MapIcon`.
  - `public record LinePoint(String trackId, int line, int point)` – Punkt `point` der Linie `line` des Tracks `trackId` folgt dem Marker beim Ziehen.
  - `public record MarkerOptions(boolean clustered, boolean draggable, boolean clickable, int zIndexOffset, String label, boolean highlighted, LinePoint linePoint)`; `public static final MarkerOptions FIXED` = (false, false, false, 0, null, false, null); Wither `withClustered/withDraggable/withClickable/withZIndexOffset/withLabel/withHighlighted/withLinePoint`.
  - `MapMarker(String id, LatLon position, String title, MapIcon icon, MarkerOptions options)` kanonisch; `MapMarker(String id, LatLon position, String title, MarkerColor color, boolean selected)` wie in „Für deine Prüfung“ Punkt 4; `public MarkerColor color()`.
  - `MapListener`: `default void markerHovered(String id, LatLon position, boolean entered)`; `MapCallback`: `public void markerHovered(String id, double latitude, double longitude, boolean entered)` (normalisiert wie `markerMoved`).
  - `LeafletMapView`: `public void registerIcon(PngIcon icon)` – schickt das Icon einmal pro Seite (`geoAddIcon`), danach nichts; `showMarkers` registriert fehlende `PngIcon`s im selben Skript vor `geoUpdateMarkers`.
  - JS (`GeoMap.js`): Marker-JSON `{id, lat, lng, title, icon: {kind: 'color'|'png'|'circle', …}, clustered, draggable, clickable, zIndexOffset, label, highlighted, line: {track, index, point} | null}`; `geoAddIcon(name, url, w, h, ax, ay)`, `geoIcon(name)` (PNG oder Farbe), `geoMarker(id)`; nicht geclusterte Marker in `geoSelected` (direkt auf der Karte); Kreis = `L.circleMarker` mit `renderer: myMap.options.renderer`; `label` = `bindTooltip(label, {permanent: true, direction: 'right', className: 'geo-label'})`; `highlighted` = rote Icon-Hintergrundfarbe; `mouseover`/`mouseout` → `jscallback.markerHovered`; `click` nur wenn `clickable`. `GeoMap.css`: `.geo-label` mit den Werten von GPXEditors `.waypoint-name` (`margin: 0 0 16px 16px; padding: 2px; font-size: 14px; font-weight: bold; color: #888; text-shadow: 1px 1px black; background-color: transparent; border-style: none; box-shadow: none`).

- [ ] **Step 1: Failing tests**
  - `MapMarkerTest`: `legacyConstructorKeepsGeoTaggerBehaviour` (selected → nicht geclustert, ziehbar, zIndex 1000, klickbar; nicht selected → geclustert, nicht ziehbar, 0, klickbar; `color()` = übergebene Farbe), `colorIsNullForPng`, `pngNeedsName`.
  - `MarkerDiffTest`: `changedOptionsAreChanges` (gleiche ID, nur `highlighted` anders → in `changed`).
  - `LeafletMapViewTest`: `unclusteredMarkerIsOnMap` (`myMap.hasLayer(geoMarker('a'))` true, `geoClusteredCount()` 0), `pngIconSentOncePerPage` (zwei Marker mit demselben `PngIcon` → `geoAddIcon` einmal aufgerufen – gezählt über eine JS-Hülle; nach zweitem `displayMap` und erneutem `showMarkers` wieder einmal; `geoIcon(name).options.iconSize` = [24, 24]), `circleIconIsCircleMarker` (Radius 4, Farbe/Füllung wie gegeben), `labelIsPermanentTooltip` (`geoMarker('a').getTooltip().options.permanent` true, Klasse `geo-label`, Text = Label), `highlightedHasRedBackground` (`geoMarker('a')._icon.style.backgroundColor` = `red`, danach ohne Hervorhebung leer/`transparent`), `notClickableReportsNothing`, `hoverIsReported` (`geoMarker('a').fire('mouseover')` → Listener bekommt `('a', position, true)`, `mouseout` → `false`), `textsAreEscaped` (Titel und Label `O'Brien "x" \ </script>` + Zeilenumbruch → `geoMarker('a').options.title` und Tooltip-Text wörtlich gleich, kein `SEVERE` im Log), bestehende Marker-Tests unverändert grün.
- [ ] **Step 2: RED** – `gradlew build` → Kompilierfehler.
- [ ] **Step 3: Implementieren**; README: `MapIcon`, `MarkerOptions`, `registerIcon`, `markerHovered`, JS-Accessoren für Erweiterungen.
- [ ] **Step 4: GREEN** – `gradlew build` grün (veröffentlicht 1.1 nach mavenLocal).
- [ ] **Step 5: Commit (GeoHelper)** – `Map markers: PNG and circle icons, options (clustering, dragging, clicking, zIndex, label, highlight), hover callback`

### Task 3: GeoHelper – Linien mit Stil, Tooltip und ziehbaren Linienpunkten

**Files (GeoHelper):**
- Modify: `TrackLine.java`, `LeafletMapView.java` (`showTrack`, neu `setTrackStyle`), `GeoMap.js` (`geoShowTrack`, `geoSetTrackStyle`, `geoTrackLines`, `geoRegisterTrack`, Ziehen mit `line`), `README.md`
- Test: `LeafletMapViewTest.java`, neu `TrackLineTest.java`

**Interfaces:**
- Consumes: Task 2 (`LinePoint`, Marker-JSON `line`, `draggable`).
- Produces:
  - `TrackLine(List<LatLon> points, String color, double weight, double opacity, String lineCap, String tooltip)` kanonisch; `TrackLine(points, color)` = (…, 3, 0.8, `"round"`, `null`) – GeoTaggers Linien wie heute.
  - `public void setTrackStyle(String id, String color, double weight, double opacity, String lineCap)` – alle Linien des Tracks; neu zeichnen wie GPXEditors `updateMarkerStyle` (entfernen und wieder hinzufügen).
  - JS: `geoShowTrack` setzt `color/weight/opacity/lineCap`, Tooltip `bindTooltip(text, {sticky: true})` wenn gesetzt; `geoTrackLines(id)` = Array der Polylinien (leer für unbekannte ID); `geoRegisterTrack(id, layer)` nimmt eine schon bestehende Polylinie unter die ID (für neu gezeichnete Routen; `removeTrack` entfernt sie); ziehbarer `L.Marker` mit `line` setzt beim `drag` `latlngs[point]` der Linie neu, ziehbarer Kreis zieht über `mousedown` → Karten-`mousemove` → `mouseup` (Karte währenddessen nicht verschiebbar, wie heute `makeDraggable`) und setzt den Linienpunkt ebenso; Ende des Ziehens → `jscallback.markerMoved(id, lat, lng)`. Der Linienpunkt wird über den Index gefunden, nie über Koordinatenvergleich.

- [ ] **Step 1: Failing tests**
  - `TrackLineTest`: `legacyConstructorDefaults` (3, 0.8, `round`, kein Tooltip).
  - `LeafletMapViewTest`: `trackLineStyleAndTooltip` (Optionen der Polylinie = gegebene Werte, `getTooltip().getContent()` = Text), `setTrackStyleChangesAllLines`, `trackLinesAccessor` (`geoTrackLines('t').length` = 2, unbekannt → 0), `registeredLineIsRemovedWithTrack`, `draggedMarkerMovesItsLinePoint` (Marker mit `LinePoint('t', 0, 2)`: `setLatLng` + `fire('drag')` → Punkt 2 neu, andere gleich; `fire('dragend')` → `markerMoved` gemeldet), `draggedCircleMovesItsLinePoint` (Kreis mit `LinePoint('t', 0, 2)` und Koordinaten mit 8 Stellen, Linie mit denselben 8 Stellen: `mousedown`/Karten-`mousemove`/`mouseup` → Punkt 2 = Mausposition, `markerMoved` gemeldet, `myMap.dragging.enabled()` danach wieder true), bestehende Track-Tests unverändert grün.
- [ ] **Step 2: RED** – `gradlew build` → Kompilierfehler bzw. rot.
- [ ] **Step 3: Implementieren**; README ergänzen.
- [ ] **Step 4: GREEN** – `gradlew build` grün.
- [ ] **Step 5: Commit (GeoHelper)** – `Map tracks: line style, tooltip, style change, accessors; dragging a marker moves its line point by index`

### Task 4: GeoTagger – Absicherung

**Files (GeoTagger):** keine.

- [ ] **Step 1:** `gradlew build uiTest` (voller Lauf, ~5 min) → grün mit GeoHelper aus Task 2/3, ohne Änderung an GeoTagger. Rot ⇒ Fehler in GeoHelper beheben (RED-Test in GeoHelper zuerst), nicht in GeoTagger. Kein Commit.

### Task 5: GPXEditor – Linien und Routen über IDs

**Files (GPXEditor):**
- Modify: `src/main/java/tf/gpx/edit/viewer/TrackMap.java` (`addTrack`, `addTrackAndCallback`, `updateLineStyle`, `clearMarkersAndTracks`, „Add Route“, Routing-Start, `showWaypointsOnMap`), `src/main/resources/leaflet/MapHelper.js` (`updateMarkerStyle`, `addNameToLayer` löschen; in `makeDraggable` `window[line]` → `geoTrackLines(line)[0]`, bis Task 6 ihn entfernt), `EditRoutes.js` (`makeEditable(id)` über `geoTrackLines(id)[0]`; neu `startNewRoute(id)` = `geoRegisterTrack(id, myMap.editTools.startPolyline()); makeEditable(id);`, neu `makeUneditable(id)` = `disableEdit()` falls bearbeitbar), `Routing.js` (`startRouting(id, …)` über `geoTrackLines(id)[0]`); `TrackMap.onMapCreated` lädt `MapHelper.js`, `EditRoutes.js`, `Routing.js` statt der `.min.js`
- Delete: `MapHelper.min.js`, `EditRoutes.min.js`, `Routing.min.js`
- Test: `TrackMapMarkerUiTest.java`

**Interfaces:**
- Consumes: Task 3 (`showTrack(id, List<TrackLine>)`, `TrackLine` kanonisch, `setTrackStyle`, `removeTrack`, JS `geoTrackLines`, `geoRegisterTrack`).
- Produces (paketsichtbar bzw. privat in `TrackMap`):
  - `String nextId(String prefix)` – `prefix + counter++` (ersetzt `mapVarNameSuffix`/`varNameSuffix`).
  - `addTrack(List<LatLonElev> positions, LineStyle style, String tooltip)` → `showTrack(id, List.of(new TrackLine(points, style.getColor().getJSColor(), style.getWidth(), style.getOpacity(), style.getLinecap().toString(), tooltip)))`, merkt die ID in `Set<String> shownTracks`; liefert die ID.
  - `Map<String, List<GPXWaypoint>> shownLinePoints` – je Track-ID die gezeigten (ausgedünnten) Wegpunkte in Reihenfolge; Grundlage für `LinePoint` (Task 6) und das Neuzeichnen nach dem Ziehen.
  - `clearMarkersAndTracks()`: für jede Routen-ID `makeUneditable`, dann `removeTrack` für alle `shownTracks`, Sets/Maps leeren; Marker siehe Task 6 (bis dahin weiter das alte Löschen der `L.Marker`, aber nicht mehr der `L.Path`).

- [ ] **Step 1: Failing tests** (`TrackMapMarkerUiTest`, Testdatei wie in `TrackMapUiTest` plus Tracknamen mit Sonderzeichen):
  - `trackLineStyleAndTooltip` – Track `T1` mit `LineStyle` Farbe Rot/Breite 5/Deckkraft 0.5/Linecap `square` (über GPXEditors Line-Style-Erweiterung in der Testdatei bzw. per API gesetzt): `geoTrackLines(<ID von Segment 1>)[0].options` hat diese Werte; Tooltip = Trackname.
  - `lineStyleUpdated` – `LineStyle` von `T1` per API geändert, `TrackMap.updateLineStyle(t1)` → Optionen beider Segmente geändert.
  - `noLeftoversAfterOtherItem` – Datei gezeigt (Route bearbeitbar), dann nur Segment 1 gezeigt → `polylines()` = 1, `countLayers("l.editor")` = 0, `geoTrackLines(<alte Routen-ID>).length` = 0; zurück zur Datei → Route wieder `editEnabled()`.
  - `otherLayersSurviveNewItem` – eine fremde Polylinie per JS auf die Karte, anderes Element zeigen → noch auf der Karte („Für deine Prüfung“ Punkt 8).
  - `addRouteDrawsEditableLine` – Datei gezeigt, Kontextmenü wie in `contextMenuItems` geöffnet, Eintrag „Add Route“ `fire()` → `geoTrackLines('route<n>')[0].editEnabled()` true, Route in der Datei.
- [ ] **Step 2: RED** – `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.TrackMapMarkerUiTest,tf.gpx.edit.main.TrackMapUiTest' -PofflineCheck` → neue Tests rot.
- [ ] **Step 3: Umbauen** wie oben.
- [ ] **Step 4: GREEN** – gleicher Aufruf plus `tf.gpx.edit.main.MapReinitializeUiTest` grün, `TrackMapUiTest` unverändert grün, `movedTrackPointRedrawsLine` grün. Keine Warnung.
- [ ] **Step 5: Commit** – `TrackMap: tracks and routes via GeoHelper's track ids; MapHelper, EditRoutes, Routing loaded unminified`

### Task 6: GPXEditor – Marker und Icons über IDs

**Files (GPXEditor):**
- Modify: `TrackMap.java` (`addMarkerAndCallback`, `addMarker`, `addCircleMarker`, `updateMarker`, `moveMarker`, `removeMarker`, `updateGPXWaypointMarker`, `setSelectedGPXWaypoints`, `clearSomeSelectedGPXWaypoints`, `moveGPXWaypoint`, `updateGPXRoute`, „Add Waypoint“, `clearMarkersAndTracks`, `MapListener` im Konstruktor, `addPNGIcon` → `registerIcon`), `TrackMapCallback.java` (löschen: `selectMarker`, `moveMarker`, `registerWaypoint`, `deregisterWaypoint`), `MarkerManager.java` (`loadSpecialIcons` über `TrackMap.registerIcon`; `static PngIcon pngIcon(MarkerIcon icon, String size)` mit den Maßen aus „Für deine Prüfung“ Punkt 5), `MarkerIcon.java` (`availableInLeaflet` löschen), `MapHelper.js` (löschen: `updateMarkerIcon`, `highlightMarker`, `unlightMarker`, `updateMarkerLocation`, `addClickToLayer`, `startDragMarker`, `doDragMarker`, `endDragMarker`, `trackCursor`, `makeDraggable`, `setTitle`, `initCallback`, `addMouseOverToLayer`; `showSearchResults` holt das Icon über `geoIcon(iconName)`), `leaflet.css`/`leaflet.min.css` (Regel `.waypoint-name` löschen), `TrackMapUiTest.java` (nur „Für deine Prüfung“ Punkt 9), `README.md` (Karte: Marker/Linien über GeoHelper)
- Delete: `src/main/java/tf/gpx/edit/leafletmap/ColorMarker.java`, `src/main/resources/leaflet/TrackMarker.js`, `TrackMarker.min.js`
- Test: `TrackMapMarkerUiTest.java`, `MapReinitializeUiTest.java`, neu `src/test/java/tf/gpx/edit/viewer/TestMarkerManagerIcons.java`

**Interfaces:**
- Consumes: Task 2 (`MapMarker`, `MarkerOptions`, `PngIcon`, `CircleIcon`, `MarkerColor`, `registerIcon`, `markerHovered`), Task 3 (`LinePoint`), Task 5 (`nextId`, `shownLinePoints`).
- Produces:
  - `TrackMap`: `private final LinkedHashMap<String, MapMarker> mapMarkers`; `private void flushMarkers()`; `void registerIcon(PngIcon icon)` (für `MarkerManager`). `flushMarkers()` steht am Ende von `setGPXWaypoints` (im `runLater`), `updateGPXWaypoints`, `setSelectedGPXWaypoints`, `clearSelectedGPXWaypoints`, `moveGPXWaypoint`, `updateGPXRoute`, „Add Waypoint“ und `clearMarkersAndTracks`.
  - Abbildung in `addMarkerAndCallback` (Verhalten wie heute): Datei-Wegpunkt → PNG-Icon, klickbar, ziehbar, zIndex 0, Label = Name wenn `SHOW_WAYPOINT_NAMES`; Start/End → `MarkerColor.GREEN`/`RED`, nicht klickbar/ziehbar, zIndex 1000/2000; ausgewählter Punkt als Kreis → `CircleIcon(4, "red", "yellow", 1, 1.0)`, klickbar und ziehbar nur wenn in `trackWaypoints`, dann mit `LinePoint(segmentId, 0, index in shownLinePoints)`; „fancy“ Auswahl → PNG `TrackPointLine` („Long“), fest. Alle nicht geclustert. Titel wie heute (Name, Koordinate, Höhe).
  - Hervorheben eines ausgewählten Datei-Wegpunkts = `withHighlighted(true)` statt `highlightMarker`.
  - `MapListener` von `TrackMap`: `markerClicked(id, shift)` → `selectGPXWaypointFromMarker(id, …, shift)`; `markerMoved(id, pos)` → `moveGPXWaypoint(id, …)`; `markerHovered(id, pos, entered)` → `setCurrentWaypoint`/`removeCurrentWaypoint`; `areaSelected` wie in 3a.
  - `moveGPXWaypoint`: Wegpunkt setzen, Marker mit neuer Position und neuem Titel; gehört der Punkt zu einer gezeigten Linie, wird diese aus `shownLinePoints` neu geschickt (`showTrack`) und Start/End-Marker der Linie folgen; `flushMarkers()`; `myGPXEditor.refresh()` wie heute.

- [ ] **Step 1: Failing tests**
  - `TestMarkerManagerIcons` (ohne UI): `sizesMapToPngIcons` (24 → 24×24/12/13, 8 → 8×8/3/4, „Long“ → 8×88/4/84, Base64 = `MarkerManager.getIcon(name)`).
  - `TrackMapMarkerUiTest`:
    - `fileWaypointIconAndLabel` – `SHOW_WAYPOINT_NAMES` an, Wegpunktname `O'Brien "x"` + Zeilenumbruch: Marker `geoMarker(<ID>)` hat ein `img` mit `src` `data:image/png;base64,…`, Label-Text wörtlich, `title` beginnt mit dem Namen.
    - `clickSelectsWaypoint` – `geoMarker(<ID von W1>).fire('click')` → W1 in GPXEditors Auswahl.
    - `selectedFileWaypointHighlighted` – W1 ausgewählt → Icon-Hintergrund `red`; abgewählt → nicht mehr `red`.
    - `hoverOffersEditWaypoint` – `geoMarker(<ID von W1>).fire('mouseover')`, Kontextmenü öffnen → „Edit Waypoint“ sichtbar; `mouseout` → nicht mehr.
    - `movedTrackPointUpdatesStartMarker` – erster Punkt eines Segments ausgewählt und gezogen (wie in Task 1) → grüner Start-Marker steht an der neuen Position; Linie hat den Punkt.
    - `searchIconRegistered` – `typeof geoIcon(searchResultIcon)` ≠ `undefined`.
  - `MapReinitializeUiTest.iconsAfterNewPage` – nach der Neuinitialisierung (wie im bestehenden Test) Datei zeigen → Datei-Wegpunkte haben PNG-Icons (`geoMarker(id)._icon.src` beginnt mit `data:image/png`), keine `SEVERE`-Zeile „Script failed“.
- [ ] **Step 2: RED** – `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.TrackMapMarkerUiTest,tf.gpx.edit.main.MapReinitializeUiTest' -PofflineCheck` → rot.
- [ ] **Step 3: Umbauen** wie oben; `TrackMapUiTest` nur nach Punkt 9 anpassen (Ledger).
- [ ] **Step 4: GREEN** – `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.TrackMapMarkerUiTest,tf.gpx.edit.main.TrackMapUiTest,tf.gpx.edit.main.MapReinitializeUiTest,tf.gpx.edit.main.MapElevationUiTest' -PofflineCheck` grün; `grep` über `src/main` findet keine `window[` mehr in `MapHelper.js`/`EditRoutes.js`/`Routing.js` und keine `addPNGIcon`, `ColorMarker`, `CustomIcon`. Keine Warnung.
- [ ] **Step 5: Commit** – `TrackMap: markers via GeoHelper's marker ids and icons; ColorMarker and TrackMarker.js removed`

### Task 7: Abschluss

- [ ] **Step 1: Messen** – `gradlew installDist`, `tools\measure-startup.ps1 -mapCenter` (Hinweis an den Nutzer) und `largeFileTiming`; gegen die Ausgangswerte aus Task 1 ins Ledger. Ziel verfehlt ⇒ Ursache messen (z. B. die unminifizierten Skripte), beheben, erneut messen.
- [ ] **Step 2:** Volle Läufe parallel zum frischen Reviewer (opus, nur lesend, Spec + Plan + Ledger, Review Focus 1–5): GeoHelper `gradlew build`, GeoTagger `gradlew build uiTest`, GPXEditor `gradlew build uiTest -PofflineCheck`.
- [ ] **Step 3:** Critical/Important RED→GREEN beheben, Minors sammeln; volle Läufe erneut; `uiTestScreen` in GeoTagger und GPXEditor („Hände weg“, ~8 + x min).
- [ ] **Step 4:** Spec: Plan 3b erledigt, Messwerte, Abweichungen als Entscheidungen (K18 ff.) mit Datum, Fund „verschobener Trackpunkt“ als behoben mit Ursache; READMEs (GeoHelper, GPXEditor). Commits je Repo.
- [ ] **Step 5: Manuelle Prüfung durch den Nutzer** (`build\install\GPXEditor\bin\GPXEditor.bat`, eine eigene GPX-Datei mit Wegpunkten, Tracks und einer Route):
  1. Start fühlt sich nicht langsamer an; Datei öffnen: Tracks in ihren Farben/Breiten, grüne/rote Start/End-Marker, Wegpunkte mit ihren Symbolen, Namensschilder (Preferences „Show waypoint names“) wie vorher.
  2. Maus über Track: Tooltip mit Tracknamen; Maus über Wegpunkt: Tooltip mit Name/Koordinate/Höhe; Rechtsklick auf einen Wegpunkt: „Edit Waypoint“.
  3. Wegpunkt anklicken (wird in der Liste ausgewählt, rot hinterlegt), mit Shift einen zweiten dazu; Wegpunkt ziehen: Position in der Liste neu.
  4. **Fund:** Trackpunkt in der Liste auswählen (gelber Kreis), Kreis ziehen: die Linie folgt schon während des Ziehens und bleibt nach dem Loslassen am neuen Ort; beim ersten Punkt folgt auch der grüne Start-Marker.
  5. Linienstil eines Tracks ändern (Farbe/Breite): Karte zeigt ihn sofort.
  6. Route: Eckpunkt ziehen, neuen Eckpunkt einfügen; Rechtsklick „Add Route“ und eine neue Route zeichnen; Rechtsklick auf die Route „Add Route“ = Routing starten.
  7. Andere Datei/anderen Track wählen: nichts vom vorigen bleibt stehen. Sonnenauf/-untergang-Linien oder eine Ruler-Messung bleiben jetzt beim Wechsel stehen (Punkt 8 – passt das so?).
  8. Suche (z. B. Restaurants) zeigt ihre Symbole; Bilder auf der Karte wie vorher.
  9. Preferences → Import (Kopie deiner Einstellungen), dann Datei öffnen: Wegpunkt-Symbole wieder da.
  10. GeoTagger (`build\install\GeoTagger\bin\GeoTagger.bat`): Marker/Cluster, ausgewählten Marker ziehen, Popup, Tracks – wie vorher.
