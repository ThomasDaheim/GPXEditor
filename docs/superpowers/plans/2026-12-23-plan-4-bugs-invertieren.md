# Plan 4 – Bugs & Invertieren

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Die noch offenen Zufallsfunde sind behoben, und ein invertierter Track läuft mit aufsteigenden Zeiten und unveränderter Dauer (F7).

**Architecture:** Nur GPXEditor, keine neue Klasse im Hauptcode. Das Spiegeln der Zeiten sitzt in `GPXLineItem.invert()`, einmal am invertierten Element und vor dem Umdrehen der Reihenfolge; dadurch bleibt `invert()` seine eigene Umkehrung, und Undo funktioniert ohne Änderung an der Action. Voraussetzung ist, dass eine geänderte Zeit die abgeleiteten Werte zurücksetzt (Task 2). Die übrigen Tasks sind voneinander unabhängig.

**Tech Stack:** Java 25, JavaFX 25.0.1, JUnit 5, TestFX/Monocle, gpx-parser 1.14, JavaHelper 1.18 (`UnitConverter`, `AppInfo`).

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) – F7, Befund „Zufallsfunde“, K27 (Präferenzformate). Vorgänger: [Plan 3d](2026-12-10-plan-3d-karte-dienste-baumzustand.md).

## Global Constraints

- Lizenzkopf in jeder neuen .java-Datei, vollständiges Javadoc (alle `@param`/`@return`/`@throws`, `{@code}` für `<…>`), keine Compiler-Warnungen in main und test. UI-Texte englisch.
- Tests ohne Netz, ohne Fremdprogramme, ohne die echten Einstellungen (Knoten `tf/gpx/edit/test`).
- **Präferenzen (K27):** Schlüssel und Formate bleiben, wie sie sind.
- F7 wörtlich: „Zeiten spiegeln, t' = Start + Ende − t je invertiertem Element; Dauer bleibt positiv und gleich lang.“
- Commits auf `NoRestForTheWicked`, einer je Task; Push, Release und Versionsnummern macht der Nutzer.
- Testlauf je Task: ein Aufruf `gradlew build uiTest '-PuiTests=<Klasse>' -PofflineCheck` (Tasks ohne UI-Test: `gradlew build -PofflineCheck`). Voller Lauf parallel zum Review und nach den Fixes, `uiTestScreen` einmal vor der manuellen Prüfung.
- Keine Startzeit-Messung: kein Task ändert den Start.

## Bestandsaufnahme (23.12.2026)

**Zufallsfunde aus der Spec:**

| Fund | Stand | Beleg |
|---|---|---|
| Cluster-Anzahl und -Dauer vertauscht | **offen** | `PreferenceEditor` 1094 f.; jedes „Save“ tauscht die Werte erneut. Deine Werte: am 10.12. noch 30/15, heute 15/30 |
| „Nur fehlende Höhen“ verdreht | **erledigt** in Plan 2a (f859055) | `needsElevation`, `TestAssignElevationWorker` |
| Breite doppelt geschrieben | **offen**, allein harmlos | `LineStyle.setWidth` 344 ff.: der zweite Wert (Pixel) gewinnt. Dahinter ein echter Fehler: Bei `lsUnits=MILLIMETERS` liest `getWidth` diese Pixel als Millimeter, aus 5 px werden nach Speichern und Laden rund 19 px |
| Version im About-Dialog fest im Code | **praktisch gelöst** | Die installierte App liest 6.0 aus dem Jar; „v6.0“ (`GPXEditor` 473) greift nur ohne Jar (IDE, `gradlew run`) und landet dort auch als `creator` in gespeicherten Dateien |

**Neu gefunden beim Nachprüfen:**

| Fund | Beleg |
|---|---|
| **Stationary radius wird bei jedem „Save“ 0** | Das Feld nimmt nur Ganzzahlen, bekommt aber „50.0“ und ist deshalb schon beim Öffnen leer; mit Probe bestätigt, dein gespeicherter Wert ist 0.0. „Find Stationaries“ findet so kaum etwas |
| Smoothing „Hampel“ überschreibt beim Speichern den Savitzky-Golay-Wert | `PreferenceEditor` 1040: `break` fehlt; bei dir steht dort 3 (Hampel-Fenster) statt der Vorgabe 8 |
| Abstieg einer Route ohne den ersten Schritt | `GPXRoute` 403 `i > 1`, der Aufstieg rechnet mit `i > 0`; Probe: 50 m statt 150 m |
| Geänderte Zeit lässt Geschwindigkeit und Startzeit alt | `GPXWaypoint.setDate` setzt die zwischengespeicherten Werte nicht zurück |
| „Edit waypoint(s)“: früheres Datum verschiebt die Punkte **nach hinten** | `UpdateWaypointInformationAction` 194 `Math.abs`; geleertes Datum → NPE. Aus dem Code gelesen, nicht ausgeführt |
| Invertieren heute | Probe: Dauer 40 min wird −40 min, Zeiten fallen ab |

## Für deine Prüfung (vom Plan selbst entschieden)

1. **Gespiegelt wird über die Spanne des Elements, das du auswählst.** Track mit mehreren Segmenten: über den ganzen Track, Segmente tauschen Reihenfolge und Zeiten, Pausen bleiben gleich lang. Einzelnes Segment: nur über seine eigene Spanne, sein Nachbar bleibt unverändert. Datei: über alle Tracks zusammen.
2. **Start und Ende sind die früheste und die späteste Zeit**, nicht die des ersten und letzten Punkts. So bleibt Invertieren auch bei ungeordneten Zeiten umkehrbar.
3. **Zeiten behalten:** Datei-Wegpunkte (POIs) und Metadaten. Punkte ohne Zeit bekommen keine. Eine Route mit Zeiten wird über ihre eigene Spanne gespiegelt.
4. **Deine Präferenzen repariere ich nicht automatisch.** GPXEditor kann nicht erkennen, wie oft getauscht wurde. Nach dem Update stellst du einmal ein: Radius 50, Nachbarn 30, Dauer 15, Savitzky-Golay 8 (Vorgaben) – steht in der manuellen Prüfung.
5. **„Edit waypoint(s)“ ist mit drin (Task 4),** obwohl es kein Zufallsfund der Spec ist: gleiche Baustelle (Zeiten), kleiner Eingriff. Ein geleertes Datum entfernt die Zeit der bearbeiteten Punkte. Eigener Task, du kannst ihn streichen.
6. **Linienbreite in der Einheit der Datei:** Bei `lsUnits=MILLIMETERS` schreibt GPXEditor Millimeter, sonst Pixel. Das Attribut `lsWidth` fasst Plan 4 nicht an, das gehört zu Plan 6 (LocusMap).
7. **Version ohne Jar heißt künftig „development“** statt „v6.0“; dann steht die Nummer nur noch in `build.gradle`.
8. **Nicht in Plan 4:** die 10 zurückgestellten Kleinigkeiten aus dem Review von 2a (keine zeigt falsche Werte; Task 6 trägt sie in die Spec ein, damit sie nicht verloren gehen), offene Minors aus 3a/3c/3d, fehlendes Undo (Plan 5).

## Review Focus

1. **Undo und Redo nach dem Invertieren:** Reihenfolge und Zeiten sind exakt wie vorher. Tests: `invertTwiceRestoresEverything`, `undoRestoresTimes` (Task 3).
2. **Punkte teilweise oder ganz ohne Zeit:** kein Fehler, keine erfundenen Zeiten. Test: `pointsWithoutTimeStayWithout` (Task 3).
3. **Datei mit Tracks von verschiedenen Tagen, POIs und Route:** Pausen bleiben, POIs behalten ihre Zeit. Test: `fileMirrorsTracksTogetherAndKeepsWaypoints` (Task 3).
4. **Preferences öffnen und ohne Änderung speichern:** kein einziger Wert ändert sich, auch keiner mit Nachkommastellen. Test: `saveWithoutChangesKeepsAllNumbers` (Task 1).
5. **Mehrere Punkte bearbeiten, Datum früher oder geleert:** Abstände bleiben, Undo stellt die alten Zeiten her. Tests: `earlierDateShiftsBack`, `clearedDateRemovesDates`, `undoRestoresDates` (Task 4).

---

### Task 1: Preferences-Dialog speichert, was er zeigt

**Files:**
- Modify: `src/main/java/tf/gpx/edit/main/PreferenceEditor.java`
- Create: `src/test/java/tf/gpx/edit/main/PreferenceEditorUiTest.java` (Tag `UI`, Start über `UiTestSupport` wie `HeightChartAfterAssignUiTest`)

**Interfaces:**
- Produces: `void initPreferences()` und `void savePreferences()` paketsichtbar (bisher `private`), nur für den Test.

- [x] **Step 1: Failing test** `saveWithoutChangesKeepsAllNumbers`, auf dem FX-Thread, einmal je `SmoothingAlgorithm`: diese Werte setzen, `initPreferences()`, `savePreferences()`, dann jeden Wert einzeln mit `assertEquals` und dem Präferenznamen als Meldung prüfen (`assertAll`):

```java
Map.ofEntries(
    entry(CLUSTER_RADIUS, 25.5), entry(CLUSTER_COUNT, 31), entry(CLUSTER_DURATION, 16),
    entry(HAMPEL_WINDOW, 4), entry(HAMPEL_THRESHOLD, 2.5), entry(SAVITZKYGOLAY_ORDER, 7),
    entry(DOUBLEEXP_ALPHA, 0.3), entry(DOUBLEEXP_GAMMA, 0.6),
    entry(REDUCE_EPSILON, 12.5), entry(FIX_DISTANCE, 900.5), entry(HEATMAP_EVENTRADIUS, 21.5),
    entry(MAX_WAYPOINTS_TO_SHOW, 1234), entry(SEARCH_RADIUS, 4321), entry(IMAGE_SIZE, 321),
    entry(BREAK_DURATION, 7), entry(WAYPOINT_ICON_SIZE, 19), entry(WAYPOINT_LABEL_SIZE, 11),
    entry(WAYPOINT_LABEL_ANGLE, 45), entry(WAYPOINT_THRESHOLD, 17))
```

- [x] **Step 2:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.PreferenceEditorUiTest' -PofflineCheck` → FAIL mit genau vier Werten: `CLUSTER_RADIUS` 0.0, `CLUSTER_COUNT` 16, `CLUSTER_DURATION` 31, `SAVITZKYGOLAY_ORDER` 4 (nur bei Hampel). Fällt ein weiterer Wert auf, ist er ein neuer Fund: beheben und im Ledger festhalten.
- [x] **Step 3:** umsetzen: `radiusText` als Dezimalfeld (`initNumberField(…, true)`), `CLUSTER_COUNT` aus `neighbourText` und `CLUSTER_DURATION` aus `durationText`, `break` nach dem Hampel-Zweig.
- [x] **Step 4:** Aufruf aus Step 2 → grün.
- [x] **Step 5: Commit** „Preferences: stationary radius, count and duration and Savitzky-Golay order are saved as shown“.

### Task 2: Abgeleitete Werte stimmen nach jeder Änderung

**Files:**
- Modify: `src/main/java/tf/gpx/edit/items/GPXWaypoint.java`, `GPXTrackSegment.java`, `GPXRoute.java`, Kommentar von `GPXLineItem.waypointValuesChanged()` (gilt jetzt auch für die Zeit)
- Create: `src/test/java/tf/gpx/edit/items/TestDerivedValues.java` (kleine GPX-Dateien im Test, `@TempDir`, wie `TestElevationChange`)

**Interfaces:**
- Produces: `GPXWaypoint.setDate(Date)` setzt die abgeleiteten Werte des Punkts, seines Nachfolgers und des Segments zurück (Task 3 und 4 verlassen sich darauf).

- [x] **Step 1: Failing tests:**
  - `speedAndTimesFollowDate`: Segment 10:00, 10:10, 10:20; alle Werte einmal lesen, dann Punkt 2 auf 10:05 → `getSpeed()` von Punkt 2 doppelt so groß wie vorher, von Punkt 3 zwei Drittel; Punkt 1 auf 09:50 → `getStartTime()` des Segments 09:50.
  - `routeDescentCountsFirstStep`: Route mit Höhen 300, 200, 150 → Abstieg 150, Aufstieg 0; nach `invert()` Aufstieg 150, Abstieg 0.
  - `maxElevationFollowsRemovedPoint`: Höhen 100, 300, 200, Maximum lesen, den Punkt mit 300 aus `getGPXWaypoints()` entfernen → 200; für Segment und Route.
- [x] **Step 2:** `gradlew build -PofflineCheck` → die drei Tests FAIL.
- [x] **Step 3:** umsetzen: `setDate` ruft `valuesChanged()`; `GPXTrackSegment.waypointValuesChanged()` setzt auch Start- und Endzeit zurück; `setGPXWaypoints` und `updateListValues` von Segment und Route rufen `waypointValuesChanged()` statt eigener Listen; Abstieg der Route ab `i > 0`.
- [x] **Step 4:** `gradlew build -PofflineCheck` → grün.
- [x] **Step 5: Commit** „Derived values follow a changed date and removed points, route descent counts the first step“.

### Task 3: Invertieren spiegelt die Zeiten (F7)

**Files:**
- Modify: `src/main/java/tf/gpx/edit/items/GPXLineItem.java` (`invert()`)
- Create: `src/test/java/tf/gpx/edit/items/TestInvert.java`, `src/test/java/tf/gpx/edit/main/InvertUiTest.java` (Tag `UI`)

**Interfaces:**
- Consumes: `setDate` aus Task 2.
- Produces: `public void invert()` unverändert in der Signatur; zweimal aufgerufen stellt es Reihenfolge und Zeiten wieder her (Undo in `InvertMeasurablesAction` nutzt genau das).

Ausgangsdaten der Tests, Track mit zwei Segmenten:

| Segment | Breite @ Zeit |
|---|---|
| 1 | 46.50 @ 10:00, 46.51 @ 10:10, 46.52 @ 10:30 |
| 2 | 46.53 @ 11:00, 46.54 @ 11:10 |

- [x] **Step 1: Failing tests** in `TestInvert`:
  - `trackMirrorsOverWholeTrack`: danach 46.54 @ 10:00, 46.53 @ 10:10 | 46.52 @ 10:40, 46.51 @ 11:00, 46.50 @ 11:10; `getCumulativeDuration()` vorher und nachher 40 min, `getOverallDuration()` 70 min.
  - `segmentMirrorsOverItself`: nur Segment 1 invertiert → 46.52 @ 10:00, 46.51 @ 10:20, 46.50 @ 10:30; Segment 2 unverändert.
  - `invertTwiceRestoresEverything`: für Datei, Track, Segment und Route; auch mit ungeordneten Zeiten (10:00, 10:30, 10:10).
  - `fileMirrorsTracksTogetherAndKeepsWaypoints`: Track A 01.06. 10:00–11:00, Track B 02.06. 10:00–12:00, POI mit Zeit 01.06. 08:00 → Track B 01.06. 10:00–12:00, Track A 02.06. 11:00–12:00, Pause dazwischen wie vorher 23 h, POI-Zeit unverändert.
  - `routeMirrorsOverItself`: Datei mit dem Track oben und einer Route 12:00, 12:10, 12:30 → Route danach 12:00, 12:20, 12:30.
  - `pointsWithoutTimeStayWithout`: ein Segment ganz ohne Zeiten (nur Reihenfolge gedreht) und eines mit 10:00, –, 10:30 (danach 10:00, –, 10:30 in umgekehrter Punktfolge).
- [x] **Step 2:** `gradlew build -PofflineCheck` → alle FAIL bis auf den Teil ohne Zeiten.
- [x] **Step 3:** umsetzen. `invert()` spiegelt erst die Zeiten und ruft dann das bisherige Umdrehen auf, das als eigene private Methode rekursiv läuft – so wird nur einmal gespiegelt, am obersten Element. Eine Spanne bilden alle Trackpunkte des Elements zusammen (`getCombinedGPXWaypoints(GPXLineItemType.GPXTrack)`), dazu je eine die Punkte jeder Route aus `getGPXRoutes()`. Je Spanne: früheste und späteste Zeit, dann `setDate(new Date(min + max − t))` für jeden Punkt mit Zeit. Für `GPXWaypoint` passiert wie bisher nichts (dessen `getGPXRoutes()` liefert die Eltern-Route).
- [x] **Step 4: UI-Test** `undoRestoresTimes` in `InvertUiTest`: Datei laden, Track im Baum auswählen, `invertItems(null)` → Zeiten wie in `trackMirrorsOverWholeTrack`; `undoAction()` → Ausgangszeiten; `redoAction()` → wieder gespiegelt.
- [x] **Step 5:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.InvertUiTest' -PofflineCheck` → grün, auch der bestehende `TestLineItem.testInvert`.
- [x] **Step 6: Commit** „Invert mirrors the times: duration stays positive (F7)“.

### Task 4: „Edit waypoint(s)“ – Datum früher oder leer

**Files:**
- Modify: `src/main/java/tf/gpx/edit/actions/UpdateWaypointInformationAction.java`
- Create: `src/test/java/tf/gpx/edit/actions/TestShiftDates.java`, `src/test/java/tf/gpx/edit/main/EditDateUiTest.java` (Tag `UI`)

**Interfaces:**
- Consumes: `setDate` aus Task 2.
- Produces: `static void shiftDates(List<GPXWaypoint> waypoints, Date oldDate, Date newDate)` (paketsichtbar), ersetzt `setMultipleDateValues`; `oldDate` ist die bisherige Zeit des ersten Punkts, beide dürfen `null` sein.

- [x] **Step 1: Failing tests** in `TestShiftDates`, Punkte 10:00, 10:10, 10:30:
  - `earlierDateShiftsBack`: 10:00 → 09:00 ergibt 09:00, 09:10, 09:30.
  - `laterDateShiftsForward`: 10:00 → 11:00 ergibt 11:00, 11:10, 11:30.
  - `clearedDateRemovesDates`: neue Zeit `null` → alle drei ohne Zeit, kein Fehler.
  - `noOldDateSetsNewDate`: erster Punkt ohne Zeit, neue Zeit 09:00 → alle 09:00 (wie bisher), und jeder Punkt hat ein eigenes `Date`-Objekt (`assertNotSame`).
- [x] **Step 2:** `gradlew build -PofflineCheck` → FAIL (Methode fehlt).
- [x] **Step 3:** umsetzen: Differenz mit Vorzeichen, je Punkt `setDate(new Date(…))` statt das vorhandene `Date` zu ändern.
- [x] **Step 4: UI-Test** `undoRestoresDates` in `EditDateUiTest`: drei Trackpunkte über `GPXEditor.setWaypointInformation(waypoints, datapoint)` (Datenpunkt = Klon des ersten Punkts mit 09:00) verschieben → 09:00, 09:10, 09:30; `undoAction()` → 10:00, 10:10, 10:30.
- [x] **Step 5:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.EditDateUiTest' -PofflineCheck` → grün.
- [x] **Step 6: Commit** „Edit waypoints: an earlier date shifts back, a cleared date removes the time“.

### Task 5: Linienbreite in der Einheit der Datei, Version nur in build.gradle

**Files:**
- Modify: `src/main/java/tf/gpx/edit/extension/LineStyle.java` (`getWidth`, `setWidth`), `src/main/java/tf/gpx/edit/main/GPXEditor.java` (`lateInitialize`, Zeile 473)
- Test: `src/test/java/tf/gpx/edit/items/TestLineStyle.java`

- [x] **Step 1: Failing test** `widthSurvivesSaveInUnitOfFile`: Track mit Locus-Erweiterung, einmal `lsUnits` `PIXELS`, einmal `MILLIMETERS` (Vorlage: `testxmnls.gpx`); `setWidth(5.0)`, speichern, neu laden → `getWidth()` 5.0 ± 0.01. Bei `PIXELS` steht in der Datei `5.0`.
- [x] **Step 2:** `gradlew build -PofflineCheck` → FAIL nur für `MILLIMETERS`.
- [x] **Step 3:** umsetzen: Einheit in eine private Methode, die `getWidth` und `setWidth` nutzen; `setWidth` schreibt genau einmal – Millimeter auf 4 Nachkommastellen gerundet oder Pixel wie bisher. Den auskommentierten Code in `setWidth` entfernen. In `lateInitialize` `"v6.0"` durch `"development"` ersetzen, mit Kommentar, dass die Version aus dem Jar kommt.
- [x] **Step 4:** `gradlew build -PofflineCheck` → grün, auch `TestGPXEditorExtensions` (erwartet weiter `6.0`).
- [x] **Step 5: Commit** „Line width is written once in the unit of the file, version only in build.gradle“.

### Task 6: Doku, Abschluss

- [x] **Step 1: Spec:** Entscheidungen B1 (Invertieren: Spanne, Min/Max, POIs, Routen), B2 (Präferenzen: vier Fehler, keine automatische Reparatur), B3 (Datum in „Edit waypoint(s)“), B4 (Breite in der Einheit der Datei, `lsWidth` in Plan 6); Plan-Tabelle Zeile 4; Zufallsfunde als erledigt markieren, „nur fehlende Höhen“ mit Verweis auf 2a. Dazu die zurückgestellten Minors aus 2a:
  1. openrouteservice pausiert beim Zuweisen auf dem FX-Thread
  2. `SRTM_FIRST` fragt SRTM bei einem Fehlschlag zweimal
  3. nur das erste Problem steht im Log, ein leerer SRTM-Ordner gar nicht
  4. jeder `build()` legt einen openrouteservice-Provider mit eigenem `HttpClient` an
  5. `SRTM_FIRST` mit fehlendem Ordner: eine Exception je Abfrage
  6. der 3D-Viewer lehnt ESA-Namen wie `N46E011.SRTMGL1.hgt` ab
  7. ohne gespeicherte Interpolation gilt BILINEAR, der Import alter Exporte übergeht `SRTMDataAverage`
  8. Testnamen versprechen mehr, als sie prüfen
  9. Javadoc-, Zeilenende- und Import-Stil (`SRTMDataOptions` u. a.)
  10. der 3D-Viewer nimmt den Ordner der ersten Datei
- [x] **Step 2:** voller Lauf `gradlew build uiTest -PofflineCheck` parallel zum Review (frischer Reviewer), Fixes, voller Lauf, `uiTestScreen`, `installDist`. Commit „Spec: plan 4 implemented“.
- [ ] **Step 3: Manuelle Prüfung (Nutzer):**
  1. Preferences: Stationary radius 50, Nachbarn 30, Dauer 15 eintragen; Smoothing kurz auf SavitzkyGolay, 8 eintragen, „Save“; danach wieder öffnen, auf Hampel stellen, „Save“. Beim dritten Öffnen stehen alle Werte noch so da.
  2. „Find Stationaries“ auf einem Track mit einer langen Pause: die Pause wird gefunden.
  3. Track mit Zeiten invertieren: Zeiten steigen, Dauer wie vorher; Geschwindigkeitsprofil gespiegelt, Playback läuft vom neuen Start. Undo: alles wie vorher.
  4. Nur ein Segment und eine ganze Datei invertieren.
  5. Mehrere Trackpunkte bearbeiten, Datum eine Stunde früher: alle rücken eine Stunde zurück; Undo.
  6. Route mit Höhen: Auf- und Abstieg plausibel, nach dem Invertieren vertauscht.
  7. Linienbreite eines Tracks ändern, speichern, neu laden: gleich breit.
