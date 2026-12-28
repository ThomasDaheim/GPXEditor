# Plan 5b – Undo vervollständigen (zweiter Schritt)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Auch Umbenennen, neue Elemente, Metadaten, „Split below“ und die Route aus markierten Punkten bekommen Undo und Redo, jede Nutzeraktion ist genau ein Schritt je Datei, und eine Route verliert beim Bearbeiten auf der Karte keine Namen und Zeiten mehr.

**Architecture:** Alles, was Listen ändert (neue Elemente, „Split below“, Route aus Punkten, Wegpunkte ziehen), läuft über `changeLists`/`FileLists` aus Plan 5. Dazu kommen drei kleine Actions: `RenameAction` (Datei, Track, Route, Wegpunkt), `ChangeMetadataAction` (ersetzt die Metadaten als Ganzes) und `ChangeWaypointsAction` (Werte von Wegpunkten einer Datei). Sie lösen vier vorhandene Actions ab.

**Tech Stack:** Java 25, JavaFX 25.0.1, JUnit 5 (JavaHelper: JUnit-4-Stil), TestFX/Monocle, JavaHelper 1.18 (`tf.helper.doundo`), Leaflet.Editable.

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) – Zeile 5b der Plan-Tabelle und Entscheidungen U1–U6. Vorgänger: [Plan 5](2026-12-26-plan-5-undo.md).

## Global Constraints

- Lizenzkopf in jeder neuen .java-Datei, vollständiges Javadoc (alle `@param`/`@return`/`@throws`, `{@code}` für `<…>`), keine Compiler-Warnungen in main und test. UI-Texte englisch.
- Tests ohne Netz, ohne die echten Einstellungen (Knoten `tf/gpx/edit/test`); Präferenzformate bleiben (K27).
- Commits auf `NoRestForTheWicked`, einer je Task; Push, Release und Versionsnummern macht der Nutzer. JavaHelper bleibt 1.18 und wird nur veröffentlicht (`publishToMavenLocal`), wenn gerade kein anderer Build läuft.
- Testlauf je Task: ein Aufruf `gradlew build uiTest '-PuiTests=<Klasse>,<Klasse>' -PofflineCheck`. Voller Lauf parallel zum Review und nach den Fixes, `uiTestScreen` einmal vor der manuellen Prüfung.
- Ein Undo-Schritt je Nutzeraktion und Datei (U5). Undo stellt dieselben Objekte wieder her (U6). Nach Undo **und** Redo zeigen Baum, Wegpunktliste, Karte und Metadaten-Formular den neuen Stand.
- Undo nimmt nur zurück, was der Schritt selbst geändert hat (Plan 5, Review).

## Bestandsaufnahme (28.12.2026)

Aus dem Code gelesen; jeder Fehler wird im genannten Task zuerst mit einem Test belegt.

| Aktion | Heute | Task |
|---|---|---|
| Umbenennen in Baum (Datei, Track, Route) und Wegpunktliste | `GPXMeasurableView` 784, `GPXWaypointView` 656, kein Undo | 2 |
| Kontextmenü der Metadaten: „Delete“, „File from Metadata“, „Metadata from file“ | `GPXMeasurableView` 419–445, kein Undo | 2, 3 |
| „New…“ Track, Route, Metadata, Tracksegment | `GPXMeasurableView` 189–227, kein Undo; ein neuer Track steht im Baum unter den Routen | 3, 4 |
| „Split below“ | `GPXWaypointView` 359, kein Undo; der neue Teil landet am **Ende** der Liste, nicht hinter dem geteilten; unter dem letzten Punkt entsteht ein leerer Teil | 4 |
| Route aus markierten Punkten | `GPXEditor` 2292, kein Undo | 4 |
| Löschen, Attribute, „Edit properties“, Interpolieren mit Punkten mehrerer Dateien; Invert, Convert, Split Items mit Elementen mehrerer Dateien | Schritt steht nur bei einer Datei | 5 |
| „Add Waypoint“ mit automatischer Höhe | zwei Schritte | 6 |
| „Replace by Center“, Find Stationaries | ein Schritt je Segment | 6 |
| Route auf der Karte bearbeiten | `TrackMap.setPointsOfRoute` 1783 baut alle Punkte neu: Namen, Zeiten und ausgedünnte Punkte sind weg | 8 |
| Abgebrochene Zeichnung | leere Route bleibt | 8 |
| Einfg im Baum | verschiebt statt zu kopieren (`onDroppedOrPasted` fragt nur, ob Strg gedrückt ist) | 7 |
| Mehrere Elemente einfügen oder ziehen | `acceptableClipboardForTreeItem` dreht die Liste der Zwischenablage bei **jedem** Aufruf um, auch bei jeder Mausbewegung; die Reihenfolge ist Zufall | 7 |

**Neu gefunden, nicht in Zeile 5b:**

| Fund | Folge | Task |
|---|---|---|
| `GPXRoute.fromGPXWaypoints` übernimmt die Punkte ohne Kopie | Verschiebt man einen Punkt der neuen Route, wandert der Trackpunkt mit | 4 |
| `SplitMeasurablesAction.undoHook` läuft auch über markierte Tracks, die nie geteilt wurden | Undo bricht mit einer NPE ab | 5 |
| Schritte aus Fix und Reduce merken sich „nicht neu zeichnen“ auch für Undo (`isRunningAction`) | Nach Undo bleibt die Karte alt | 6 |
| Wegpunkte in der Liste ziehen: Einfügen und Löschen sind zwei Schritte, und das Löschen merkt sich die Plätze von **vor** dem Einfügen | zweimal Strg+Z, und danach stimmt die Reihenfolge nicht | 7 |

## Für deine Prüfung

1. **Umbenennen einer Datei** ändert wie bisher nur den Namen in der Liste, nicht die Datei auf der Platte. Undo stellt den alten Namen exakt wieder her, auch mit Umlauten und Leerzeichen. Hat die Datei inzwischen durch „Save As“ einen anderen Namen, lässt Undo ihn stehen.
2. **„Split below“ fügt den neuen Teil direkt hinter dem geteilten ein** statt am Ende, wie „Split Items“ es schon tut. Hat der Track mehrere Segmente, gerät die Reihenfolge der Punkte sonst durcheinander. Unter dem letzten Punkt passiert nichts mehr.
3. **Punkte mehrerer Dateien: ein Schritt je Datei, ohne Meldung.** Anders als beim Verschieben fehlt nach dem ersten Undo nichts, jede Datei ist für sich vollständig. Ausnahme: Wegpunkte zwischen Dateien **ziehen** (Punkt 6), dort kommt dieselbe Meldung wie bei Tracks.
4. **Route auf der Karte bearbeiten:** Nicht angefasste Punkte bleiben, wie sie sind. Ein gezogener Punkt behält Name, Zeit und Höhe (bei automatischer Höhe bekommt er eine neue). Bei langen Routen, die ausgedünnt gezeichnet werden, fallen nur die verborgenen Punkte in den beiden Abschnitten neben dem geänderten Punkt weg, denn dort verläuft die Linie jetzt anders. Beim Routing werden weiterhin alle Punkte zwischen Anfang und Ende ersetzt.
5. **Zeichnung mit weniger als zwei Punkten:** Die Route verschwindet wieder, ohne Undo-Schritt. Das gilt auch, wenn du während des Zeichnens etwas anderes im Baum anklickst.
6. **Wegpunkte ziehen** wird ein Schritt je Datei (zusätzlich, siehe „Neu gefunden“).
7. **Einfg kopiert wie Strg+V,** Umschalt+Einfg wie Umschalt+Strg+V. Die Reihenfolge bleibt wie im Baum, beim Einfügen und beim Ziehen. Ziehen verschiebt weiterhin, mit Strg kopiert es.
8. **Route aus markierten Punkten** bekommt Kopien der Punkte, Track und Route sind danach unabhängig.
9. **Metadaten:** Undo lädt das Formular neu; was dort eingetippt, aber noch nicht gespeichert ist, geht dabei verloren.
10. **JavaHelper wird mitgeändert (Task 1):** dein Wunsch `redoStack` und eine neue Methode, die einen gerade abgelegten Schritt wieder herausnimmt. Du müsstest JavaHelper mit pushen; für GeoTagger ändert sich nichts.
11. **Nach „New…“ bleibt die Markierung, wo sie ist.** Sonst zeigte die Karte plötzlich nur noch den leeren Track.

## Review Focus

1. **„Edit properties“ mit drei Punkten in A und einem in B:** Der Punkt in B darf nicht die Koordinaten des ersten Punkts bekommen, und das Datum verschiebt sich überall um denselben Betrag. Test: `editPointsOfTwoFiles` (Task 5).
2. **Umbenennen, „Save As“, Undo:** Der neue Dateiname bleibt, sonst schriebe „Save“ in die falsche Datei. Test: `undoKeepsNameOfSaveAs` (Task 2).
3. **Metadaten umbenennen, im Formular speichern, zweimal Undo, zweimal Redo:** jeder Stand erscheint wieder, obwohl Speichern die Metadaten-Objekte ersetzt. Test: `renameAndSaveAndBack` (Task 3).
4. **„Split below“, dann Undo und Redo, dann einen Punkt des neuen Teils löschen:** Der Punkt gehört nach Redo zum neuen Teil. Test: `pointsBelongToNewPartAfterRedo` (Task 4).
5. **Beim Zeichnen etwas anderes anklicken oder Undo drücken:** keine leere Route, kein Fehler, kein leerer Undo-Schritt. Tests: `selectionWhileDrawing` (Task 8), vorhandener `undoWhileDrawing`.

---

### Task 1: JavaHelper – `redoStack` und ein Schritt, der nicht stattgefunden hat

**Files (Repo `D:\Thomas\Development\NetBeansProjects\JavaHelper`):**
- Modify: `src/main/java/tf/helper/doundo/DoUndoStack.java`, `DoUndoManager.java`, `IDoUndoStack.java`
- Test: `src/test/java/tf/helper/TestDoUndoStacks.java`

**Interfaces:**
- Produces: `boolean IDoUndoStack.removeLastDoneAction(IDoUndoAction action, String... key)` – nimmt die Aktion vom Undo-Stapel, wenn sie (dasselbe Objekt) zuoberst liegt; führt nichts aus, lässt Redo unberührt, zählt `changeCountProperty` hoch. Sonst `false` und keine Änderung.

- [ ] **Step 1: Failing test** `removeLastDoneAction`, auf `DoUndoStack` und über `DoUndoManager`:

```java
stack.addDoneActions(Arrays.asList(action1, action2), key);
Assert.assertFalse(stack.removeLastDoneAction(action1, key));
Assert.assertEquals(2, stack.getUndoStackSize(key));
Assert.assertTrue(stack.removeLastDoneAction(action2, key));
Assert.assertEquals(1, stack.getUndoStackSize(key));
Assert.assertEquals(0, stack.getDoStackSize(key));
Assert.assertEquals(0, action2.undoneCount());
```

  Dazu im Manager: unbekannter Schlüssel → `false`, ohne Stacktrace auf der Konsole.
- [ ] **Step 2:** `gradlew build` → FAIL (Methode fehlt).
- [ ] **Step 3:** umsetzen; das private Feld `doStack` in `redoStack` umbenennen. `canDo`, `singleDo`, `getDoStackSize` behalten ihre Namen.
- [ ] **Step 4:** `gradlew build publishToMavenLocal` → grün. Danach GeoTagger `gradlew build uiTest` → grün, kein Commit dort.
- [ ] **Step 5: Commit** (JavaHelper) „DoUndoStack: redoStack instead of doStack, last action can be removed“.

### Task 2: Umbenennen

**Files:**
- Create: `actions/RenameAction.java`, `src/test/java/tf/gpx/edit/main/RenameUndoUiTest.java` (Tag `UI`, Muster `UndoKeyUiTest`)
- Modify: `main/GPXEditor.java`, `helper/GPXMeasurableView.java` (784, 431), `helper/GPXWaypointView.java` (656), `actions/GPXLineItemAction.java` (Enum)

**Interfaces:**
- Produces:
  - `public RenameAction(GPXEditor editor, GPXLineItem item, String newName)` für Datei, Track, Route und Wegpunkt.
  - `public void GPXEditor.renameItem(GPXLineItem item, String newName)` – legt den Schritt bei `item.getGPXFile()` ab; ergibt sich derselbe Name wie vorher, gibt es keinen Schritt. Metadaten kommen in Task 3 dazu.
  - `LineItemAction.RENAME_ITEMS`: „Rename for 1 items“.

- [ ] **Step 1: Failing tests:**
  - `renameTrackRouteAndWaypoint`: je `renameItem(…, "neu")`, dann `undoAction()` → alter Name in Modell, Baum- bzw. Listenzelle; `redoAction()` → `"neu"`. Genau ein Schritt.
  - `itemWithoutName`: Track ohne Namen umbenennen, Undo → `getName()` ist `null`, gespeicherte Datei gleich der vorher gespeicherten (bis auf die Zeit in den Metadaten).
  - `undoRestoresFileName`: Datei „Tour Süd.gpx“ → `renameItem(file, "Tour Nord")` → `Tour_Nord.gpx`; Undo → exakt „Tour Süd.gpx“; Redo → `Tour_Nord.gpx`.
  - `undoKeepsNameOfSaveAs`: umbenennen, danach `file.setName("other.gpx")` (das macht „Save As“), Undo → `other.gpx`.
  - `fileFromMetadata`: Menüpunkt „File from Metadata“, Undo → alter Dateiname.
  - `sameNameIsNoStep`: `renameItem(track, track.getName())` → kein Schritt.
- [ ] **Step 2:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.RenameUndoUiTest' -PofflineCheck` → FAIL.
- [ ] **Step 3:** umsetzen. Undo setzt den alten Namen nur, wenn der aktuelle noch der des Schritts ist; bei Dateien über `restoreName`. Danach `refresh()`, bei Wegpunkten `updateGPXWaypoints(List.of(item))`, bei Tracks und Routen `showGPXWaypoints(getShownGPXMeasurables(), true, false)`, damit die Beschriftung auf der Karte folgt. Die drei Stellen in den Views rufen nur noch `renameItem`.
- [ ] **Step 4:** Aufruf aus Step 2 → grün, auch `UndoKeyUiTest`, `MergeFilesUndoUiTest` und `MergeItemsUndoUiTest`.
- [ ] **Step 5: Commit** „Renaming can be undone“.

### Task 3: Metadaten

**Files:**
- Create: `actions/ChangeMetadataAction.java`, `src/test/java/tf/gpx/edit/main/MetadataUndoUiTest.java` (Tag `UI`)
- Delete: `actions/UpdateMetadataAction.java`, `actions/MergeDeleteMetadataAction.java`
- Modify: `main/GPXEditor.java` (`setMetadataInformation`, `mergeDeleteItems`, `renameItem`), `helper/GPXMeasurableView.java` (208–216, 419–445), `values/EditGPXMetadata.java`

**Interfaces:**
- Consumes: `GPXEditor.renameItem` (Task 2).
- Produces:
  - `public ChangeMetadataAction(LineItemAction action, GPXEditor editor, GPXFile file, GPXMetadata metadata)` – `null` löscht; merkt sich beim Anlegen die Metadaten der Datei. „… for 1 meta data“.
  - `public void GPXEditor.changeMetadata(LineItemAction action, GPXFile file, GPXMetadata metadata)` – führt sie aus und legt den Schritt ab.
  - `public void GPXEditor.showMetadata(GPXFile file, Runnable change)` – für Do, Undo und Redo: Auswahl-Listener aus, `changeAndKeepExpanded(change)`. War die Metadaten-Zeile dieser Datei markiert, ist es danach ihre neue, ohne Metadaten die Datei.
  - `public void EditGPXMetadata.reload(GPXFile file)` – lädt das Formular neu, wenn es diese Datei zeigt; `EditGPXMetadata.setName` entfällt.

- [ ] **Step 1: Failing tests:**
  - `newMetadata`: „New… → Metadata“, Undo → `getGPXMetadata()` `null` und keine Zeile; Redo → Zeile „New Metadata“, vor den Tracks.
  - `deleteMetadata`: Kontextmenü „Delete“ → ein Schritt; Undo → alle Felder wie vorher, Zeile wieder **vor** den Tracks (bisher am Ende). Dasselbe mit Entf auf der Zeile.
  - `metadataFromFile`: Undo → alter Name in Zeile **und** Formularfeld.
  - `saveMetadata`: Formular mit neuem Namen, Beschreibung und Autor speichern, Undo → alte Werte in Modell und Formular, Redo → neue.
  - `renameAndSaveAndBack`: Name „a“ → „b“ über die Zelle, im Formular Beschreibung speichern; Undo, Undo → „a“ ohne Beschreibung; Redo, Redo → „b“ mit Beschreibung.
- [ ] **Step 2:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.MetadataUndoUiTest' -PofflineCheck` → FAIL.
- [ ] **Step 3:** umsetzen. Metadaten werden nie mehr am Objekt geändert, sondern durch eine geänderte Kopie (`cloneMe(true)`) ersetzt: Speichern überträgt die sechs Felder wie bisher (Name, Desc, Author, Copyright, Keywords, Links) auf die Kopie, `renameItem` nur den Namen. Das ist nötig, weil `GPXFile.updateMetadata` und Speichern die `GPXMetadata`-Objekte austauschen. `mergeDeleteItems` legt den Schritt nur bei DELETE an; das Kontextmenü „Delete“ geht denselben Weg wie Entf.
- [ ] **Step 4:** Aufruf aus Step 2 → grün, auch `MergeItemsUndoUiTest`.
- [ ] **Step 5: Commit** „New, changed, renamed and deleted metadata can be undone“.

### Task 4: Neue Elemente, „Split below“, Route aus Punkten

**Files:**
- Create: `src/test/java/tf/gpx/edit/main/NewItemsUndoUiTest.java` (Tag `UI`)
- Modify: `main/GPXEditor.java`, `helper/GPXMeasurableView.java` (191–229), `helper/GPXWaypointView.java` (359–400), `helper/GPXStructureHelper.java`, `actions/FileLists.java` (`now()`), `items/GPXRoute.java` (`fromGPXWaypoints`)
- Test: `src/test/java/tf/gpx/edit/actions/TestChangeLists.java`

**Interfaces:**
- Consumes: `GPXEditor.changeLists(action, itemCount, files, segments, change)` (Plan 5).
- Produces:
  - `public void GPXEditor.addNewItem(GPXMeasurable parent, GPXLineItem.GPXLineItemType type)` – Track oder Route in einer Datei, Segment in einem Track; Namen wie bisher „New Track“, „New Route“; `INSERT_MEASURABLES`.
  - `public GPXMeasurable GPXStructureHelper.splitBelow(GPXWaypoint waypoint)` – neuer Teil direkt hinter dem alten, mit **denselben** Punkten; `null` bei Datei-Wegpunkten und beim letzten Punkt.
  - `public void GPXEditor.splitBelow(GPXWaypoint waypoint)` – `SPLIT_MEASURABLES`.
  - `FileLists.now()` enthält auch die Punkte von Segmenten, die seit dem ersten Stand dazugekommen sind, sofern dieser Segmentpunkte hat.

- [ ] **Step 1: Failing test** in `TestChangeLists`, `pointsBelongToNewPartAfterRedo` (`testsplitmerge.gpx`): Segment 1 von Track 1 unter dem zweiten Punkt teilen; `restore` zurück → `assertSame` für alle Punkte, ein Segment weniger; `restore` vor → `getParent()` jedes Punkts ist sein Segment, Punktzahlen wie nach dem Teilen. Dazu `splitBelowInsertsBehind`: Track mit drei Segmenten, das erste teilen → der neue Teil steht an Platz 2.
- [ ] **Step 2: Failing UI-Tests:**
  - `newTrackRouteAndSegment`: je `addNewItem` → ein Schritt, neuer Track im Baum über den Routen, Markierung unverändert; Undo → weg; Redo → `assertSame` mit dem ersten.
  - `newItemInOtherFile`: A und B markiert, B zuletzt, `addNewItem(A, …)`, ohne weiteren Klick `undoAction()` → der neue Track in A ist weg.
  - `splitSegmentAndRoute`: Undo → ein Teil mit allen Punkten; Redo → zwei; auf der Karte zwei Linien statt einer und zurück.
  - `splitShownSegment`: nur das Segment ist markiert → danach sind beide Teile markiert, die Wegpunktliste zeigt weiter alle Punkte.
  - `splitBelowLastPoint`: kein neues Segment, kein Schritt.
  - `routeFromPoints`: drei Trackpunkte markieren, `createRouteFromSelectedWaypoints()` → ein Schritt, Undo → Route weg; Redo, dann `updateWaypointLatLonElev` auf den ersten Routenpunkt → der Trackpunkt hat seine alte Position.
- [ ] **Step 3:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.NewItemsUndoUiTest' -PofflineCheck` → FAIL.
- [ ] **Step 4:** umsetzen, alles direkt statt über `TaskExecutor`, Baumänderungen in `changeAndKeepExpanded`. `fromGPXWaypoints` kopiert mit `ExtensionCloner.deepClone`. Damit Undo die Datei trifft: `private void GPXEditor.undoFollows(GPXFile file)` wählt dieselben Elemente noch einmal mit denen dieser Datei zuletzt, wenn `getCurrentUndoKey()` eine andere Datei nennt (die Sortierung steht schon in `restoreLists`, von dort herausziehen). In `GPXEditor` 2048/2049 fehlt eine Leerzeile, dabei richten.
- [ ] **Step 5:** Aufruf aus Step 3 → grün, auch `MoveItemsUndoUiTest`, `MergeItemsUndoUiTest` und `RouteUndoUiTest`.
- [ ] **Step 6: Commit** „New items, Split below and routes from waypoints can be undone“.

### Task 5: Ein Schritt je Datei

**Files:**
- Create: `actions/ChangeWaypointsAction.java`, `helper/WaypointValues.java`, `src/test/java/tf/gpx/edit/main/WaypointsUndoUiTest.java` (Tag `UI`)
- Delete: `actions/UpdateWaypointInformationAction.java`, `actions/InterpolateWaypointInformationAction.java`
- Modify: `main/GPXEditor.java` (`deleteWaypoints`, `updateLineItemInformation`, `setWaypointInformation`, `interpolateWaypointInformation`, `invertItems`, `convertItems`, `splitMeasurables`), `src/test/java/tf/gpx/edit/actions/TestShiftDates.java` (Aufruf)

**Interfaces:**
- Produces:
  - `WaypointValues`: `static void set(List<GPXWaypoint> waypoints, GPXWaypoint datapoint)` (bisher `setMultipleProperties`), `static void shiftDates(List<GPXWaypoint>, Date, Date)` (unverändert übernommen), `static void copy(GPXWaypoint from, GPXWaypoint to)` (alle Werte der bisherigen `copyValues`, auch Position und Genauigkeit).
  - `public ChangeWaypointsAction(GPXEditor editor, List<GPXWaypoint> waypoints, List<GPXWaypoint> before)` – Punkte **einer** Datei, die Änderung ist schon geschehen; `before` sind Kopien von vorher. Kopien des neuen Stands legt erst `undoHook` an. `UPDATE_WAYPOINTS`.
  - `private void GPXEditor.changeWaypoints(List<GPXWaypoint> waypoints, Runnable change)` – kopieren, ändern, ein Schritt je Datei.
  - `void GPXEditor.splitMeasurables(List<GPXMeasurable> items, SplitValue splitValue)` (paketsichtbar) – alles nach dem Dialog; nur Segmente und Routen.

- [ ] **Step 1: Failing tests** (Dateien A und B, beide markiert, ihre Punkte in der Liste):
  - `deletePointsOfTwoFiles`: je zwei Punkte löschen → je ein Schritt; Undo in B lässt A, wie sie ist; Undo in A stellt A her.
  - `editPointsOfTwoFiles`: drei Punkte in A, einer in B; Beschreibung „x“, Datum des ersten eine Stunde später → alle vier haben „x“ und eine Stunde mehr, der Punkt in B seine eigene Position und Höhe; Undo je Datei → alte Werte.
  - `interpolateAcrossFiles`: Zeiten von A nach B interpolieren → dieselben Zeiten wie `WaypointInterpolation.apply` auf der ganzen Liste; je ein Schritt.
  - `undoKeepsMissingValues`: Punkte ohne Zeit, Höhe und Namen bearbeiten, Undo → gespeicherte Datei gleich der vorher gespeicherten.
  - `attributesOfTwoFiles`: „Delete attribute(s) → Name“ → je ein Schritt.
  - `invertConvertSplitInTwoFiles`: je Aktion ein Schritt je Datei, Undo in der einen lässt die andere.
  - `undoSplitWithTrackSelected`: Track und seine Segmente markieren, teilen, Undo → alte Segmente (`assertSame`), kein Fehler.
- [ ] **Step 2:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.WaypointsUndoUiTest' -PofflineCheck` → FAIL.
- [ ] **Step 3:** umsetzen. `WaypointValues.set` und `WaypointInterpolation` laufen **einmal über alle Punkte**, erst die Undo-Schritte werden nach Datei getrennt (Review Focus 1). Die übrigen Actions behandeln jedes Element für sich, dort vor dem Anlegen nach `getGPXFile()` gruppieren (`LinkedHashMap`, wie in `updateLineStyle`). Ein Aufruf mit nur einer Datei verhält sich wie bisher.
- [ ] **Step 4:** Aufruf aus Step 2 → grün, auch `EditDateUiTest`, `InvertUiTest`, `TestShiftDates`, `TestInterpolate` und `TestSplitMerge`.
- [ ] **Step 5: Commit** „Changes of several files: one undo step per file“.

### Task 6: Ein Schritt statt mehrerer, Karte nach Undo

**Files:**
- Modify: `main/GPXEditor.java` (`findReplaceStationaries`, `doFindReplaceStationaries`, `replaceByCenter`), `actions/InsertDeleteWaypointsAction.java`, `viewer/TrackMap.java` („Add Waypoint“ 895–963, `setPointsOfRoute` 1803), `elevation/AssignElevation.java`, `worker/GPXAssignElevationWorker.java`
- Test: `WaypointsUndoUiTest`, `RouteUndoUiTest`

**Interfaces:**
- Produces:
  - `public boolean AssignElevation.assignElevations(List<GPXWaypoint> waypoints)` – **eine** Abfrage für genau diese Punkte, unabhängig von „Assign Elevation“ (always/missing), ohne Undo-Schritt und ohne Neuzeichnen; auch für Punkte, die noch in keiner Liste stehen. Ohne Ergebnis bleibt die Höhe. Ersetzt beide Fassungen von `assignElevationNoUI`.
  - `public void GPXAssignElevationWorker.assignElevations(Collection<GPXWaypoint> waypoints)`; mit `doUndo == false` setzt der Worker die Höhe direkt statt über `updateLineItemInformation`.
  - `public void GPXEditor.showChangedWaypoints()` – `showGPXWaypoints(getShownGPXMeasurables(), true, false)` und `refreshGPXFileList()`; mehrere Aufrufe, bevor es läuft, zeichnen einmal (Zähler wie `drawingCount` in `TrackMap`).

- [ ] **Step 1: Failing tests:**
  - `addWaypointWithHeightIsOneStep` (`AUTO_ASSIGN_HEIGHT` an, Kachel `N46W122.hgt`, eingestellt wie in `heightIsPartOfTheStep`): „Add Waypoint“ → ein Schritt, der Punkt hat eine Höhe; Undo → weg, auch von der Karte; Redo → mit Höhe.
  - `replaceByCenterIsOneStep`: je ein Haufen in zwei Segmenten, alle Punkte markieren → ein Schritt; Undo → alle Punkte in alter Reihenfolge.
  - `stationariesAreOneStep`: `testalgorithms.gpx` mit zwei Tracks, Radius 50, 30 Punkte, 15 min, „Replace“ → ein Schritt.
  - `undoOfReduceRedrawsMap`: „Reduce“ auf eine Datei mit zwei Tracks → Undo: beide Linien auf der Karte haben wieder ihre Punktzahl, ebenso die Liste.
- [ ] **Step 2:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.WaypointsUndoUiTest,tf.gpx.edit.main.RouteUndoUiTest' -PofflineCheck` → die neuen FAIL.
- [ ] **Step 3:** umsetzen. Stationaries und Center sammeln die Punkte aller Segmente und rufen `deleteWaypoints` einmal auf. „Add Waypoint“ bestimmt die Höhe **vor** dem Einfügen. `InsertDeleteWaypointsAction` zeichnet beim ersten Mal wie bisher (bei `isRunningAction` nicht), bei Undo und Redo immer über `showChangedWaypoints`.
- [ ] **Step 4:** Aufruf aus Step 2 → grün, auch `FindStationariesUiTest`, `HeightChartAfterAssignUiTest`, `AssignElevationUiTest` und `TestAssignElevationWorker`.
- [ ] **Step 5: Commit** „Add Waypoint, Replace by Center and Find Stationaries are one undo step, undo redraws the map“.

### Task 7: Wegpunkte ziehen, Einfügen in der richtigen Reihenfolge

**Files:**
- Modify: `main/GPXEditor.java` (`doInsertMeasureables`), `helper/GPXMeasurableView.java` (513, 624, `onDroppedOrPasted`, `acceptableClipboardForTreeItem`), `helper/GPXWaypointView.java` (`onDroppedOrPasted`), `actions/GPXLineItemAction.java` (Enum)
- Test: `src/test/java/tf/gpx/edit/main/MoveItemsUndoUiTest.java`

**Interfaces:**
- Produces:
  - `insertMeasureablesAtPosition(…)`: `items` jetzt in der Reihenfolge der Datei („first one first“).
  - `public void GPXEditor.moveWaypoints(GPXLineItem target, List<GPXWaypoint> waypoints, RelativePosition position)` – dieselben Punkte, keine Kopien; `LineItemAction.MOVE_WAYPOINTS`: „Move for N waypoints“.

- [ ] **Step 1: Failing tests:**
  - `severalItemsKeepTheirOrder`: Tracks 1 und 2 über bzw. unter Track 4 sowie auf eine andere Datei, je kopiert und verschoben → Reihenfolge 1, 2.
  - `pasteTwiceKeepsOrder`: über die Tasten: zwei Tracks markieren, Strg+C, zweimal Strg+V → beide Male dieselbe Reihenfolge.
  - `insertKeyCopies`: Strg+C, Einfg → der Track ist zweimal da. Umschalt+Einfg fügt darunter ein.
  - `moveWaypointsWithinSegment`: Punkte 3 und 4 von vier über Punkt 1 → 3, 4, 1, 2 und ein Schritt; Undo → 1, 2, 3, 4 (`assertSame`); Redo.
  - `moveWaypointsBetweenFiles`: je ein Schritt; nach dem ersten Undo die Meldung aus Plan 5, Task 5 (Zeile 1 der Tabelle).
  - `moveWaypointsOntoThemselves`: Ziel ist einer der gezogenen Punkte → sie stehen zusammen an seinem Platz, keiner fehlt.
- [ ] **Step 2:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.MoveItemsUndoUiTest' -PofflineCheck` → die neuen FAIL.
- [ ] **Step 3:** umsetzen. Kein `Collections.reverse` mehr; Strg+C und Ziehen legen die Elemente nach Baumzeile sortiert ab. Einfügen, für Elemente je Typ und für Wegpunkte gleich: erst alle zu verschiebenden herausnehmen, dann den Platz **einmal** bestimmen (vor bzw. hinter dem Ziel; ist das Ziel selbst dabei, sein alter Platz abzüglich der vor ihm entnommenen), dann der Reihe nach einfügen. Eingefügt wird kopierend, außer beim Ziehen ohne Strg. `moveWaypoints` läuft über `changeLists` mit allen betroffenen Segmenten und ruft bei einer anderen Zieldatei `extendHeader` wie `doInsertMeasureables`.
- [ ] **Step 4:** Aufruf aus Step 2 → grün, auch `MergeItemsUndoUiTest`.
- [ ] **Step 5: Commit** „Dragging waypoints is one undo step, pasted items keep their order, Insert copies“.

### Task 8: Route auf der Karte

**Files:**
- Modify: `viewer/TrackMap.java` (`updateGPXRoute`, `setPointsOfRoute`, `setGPXWaypoints`)
- Test: `src/test/java/tf/gpx/edit/main/RouteUndoUiTest.java`

**Interfaces:**
- Consumes: `removeLastDoneAction` (Task 1), `AssignElevation.assignElevations` (Task 6).
- Produces: `static List<GPXWaypoint> TrackMap.mergeRoutePoints(GPXRoute route, List<GPXWaypoint> shown, List<LatLonElev> positions)` – alle Punkte der Route nach der Änderung; `shown` sind die bisher gezeichneten.

**Welche Punkte bleiben:** Vom Anfang und vom Ende her vergleichen, solange gezeichnete und gemeldete Position gleich sind (beide Bereiche überlappen sich nicht).

| Bereich | Ergebnis |
|---|---|
| gleich am Anfang bzw. am Ende | dieselben Objekte, mit den verborgenen Punkten dazwischen |
| geändert, alt und neu gleich viele | Kopie (`cloneMe`) des alten Punkts mit neuer Position – so stellt Undo das Original her |
| geändert, sonst | neue Punkte |
| verborgene Punkte zwischen dem geänderten Bereich und seinen Nachbarn | entfallen |

- [ ] **Step 1: Failing tests** (Route mit vier Punkten, je mit Name, Zeit und Höhe):
  - `draggedPointKeepsItsValues`: Punkt 2 ziehen → Name, Zeit und Höhe wie vorher, neue Position; Punkte 1, 3, 4 `assertSame`; Undo → Punkt 2 `assertSame`.
  - `insertedAndDeletedPoint`: einfügen → fünf Punkte, die vier alten `assertSame`; löschen → die übrigen `assertSame`.
  - `hiddenPointsStay`: Route mit 100 Punkten, höchstens 10 gezeichnet, den fünften gezeichneten ziehen → es fehlen genau die verborgenen Punkte zwischen dem vierten und dem sechsten gezeichneten.
  - `onlyMovedPointGetsHeight` (`AUTO_ASSIGN_HEIGHT` an, Kachel `N46W122.hgt`): Punkt 2 ziehen → er hat die Höhe der Kachel, die anderen ihre alte.
  - `cancelledDrawingLeavesNothing`: „Add Route“, ohne bzw. mit einem Klick `myMap.editTools.stopDrawing()` → keine neue Route in Datei, Baum und Karte, Zahl der Undo-Schritte wie vorher.
  - `selectionWhileDrawing`: „Add Route“, ein Klick, im Baum den Track markieren → dasselbe; mit zwei Klicks bleibt die Route, und Undo nimmt sie weg.
- [ ] **Step 2:** `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.RouteUndoUiTest' -PofflineCheck` → die neuen FAIL.
- [ ] **Step 3:** umsetzen. Höhen nur für neue und verschobene Punkte. Unfertig ist eine Route, wenn ihr Schritt noch offen ist, gezeichnet wird und sie beim Ende weniger als zwei Punkte hat: aus der Datei nehmen, dann `removeLastDoneAction(openRouteStep, file.getUndoKey())`. Das Ende kommt über `editable:drawing:end` oder, wenn anderes gezeigt wird, am Anfang von `setGPXWaypoints`; dort per `Platform.runLater`, weil sich sonst der Baum mitten in seinem Auswahl-Ereignis ändert. Ist der Schritt nicht mehr offen (Undo oder eine andere Änderung kam dazwischen), bleibt alles, wie es ist.
- [ ] **Step 4:** Aufruf aus Step 2 → grün, auch `TrackMapMarkerUiTest` und `MapElevationUiTest`.
- [ ] **Step 5: Commit** „Editing a route on the map keeps its other points, a cancelled route leaves nothing“.

### Task 9: Doku, Abschluss

- [ ] **Step 1: Spec:** Zeile 5b auf „umgesetzt“ mit den Funden aus „Neu gefunden“; Entscheidungen U7 ff. aus „Für deine Prüfung“, soweit bestätigt.
- [ ] **Step 2:** voller Lauf `gradlew build uiTest -PofflineCheck` parallel zum Review (frischer Reviewer), Fixes, voller Lauf, `uiTestScreen`, `installDist` (nur, wenn GPXEditor nicht läuft). Commit „Spec: plan 5b implemented“.
- [ ] **Step 3: Manuelle Prüfung (Nutzer):**
  1. Datei, Track, Route und Wegpunkt umbenennen, je Strg+Z und Strg+Y.
  2. Metadaten anlegen, im Formular ändern und speichern, löschen; dreimal Strg+Z: Schritt für Schritt zurück, das Formular geht mit.
  3. „New… → Track“, Strg+Z.
  4. In einem Track mit mehreren Segmenten „Split below“ im ersten: Der neue Teil steht direkt dahinter; Strg+Z.
  5. Route aus markierten Trackpunkten, einen Punkt der Route ziehen: Der Track bleibt, wie er ist.
  6. Zwei Dateien markieren, in der Liste Punkte aus beiden löschen: in jeder Datei ein Strg+Z.
  7. „Add Waypoint“ auf der Karte mit automatischer Höhe: ein Strg+Z. „Reduce“ und Strg+Z: Die Karte zeigt wieder alle Punkte.
  8. Wegpunkte in der Liste ziehen, Strg+Z: alte Reihenfolge. Zwei Tracks mit Strg+C und Einfg kopieren: Reihenfolge bleibt, die Originale auch.
  9. Eine Route mit benannten Punkten auf der Karte ändern: Die Namen bleiben. „Add Route“ und dann einen Track anklicken: keine leere Route.
