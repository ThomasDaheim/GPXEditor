# Plan 6b – Garmin und LocusMap einstellbar, freie Farbwahl

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** In den Preferences wählt man, ob GPXEditor Garmin- und/oder LocusMap-Angaben schreibt; ohne Garmin ist jede Farbe wählbar, und eine genaue Farbe wird überall genau angezeigt.

**Architecture:** `LineStyle` arbeitet mit `javafx.scene.paint.Color` statt mit `GarminColor`; Garmin-Farben gibt es nur noch an den Rändern (Lesen von `gpxx:DisplayColor`, Schreiben in `LineStyleWriter`, Auswahlliste im Dialog). `LineStyleWriter` fragt die beiden Einstellungen ab und schreibt oder entfernt die Werte des jeweiligen Formats. `GPXFile.setHeader` läuft auch beim Speichern und deklariert, was eingeschaltet ist oder in der Datei vorkommt.

**Tech Stack:** Java 25, JavaFX 25 (`ColorPicker`), JUnit 5, TestFX/Monocle, gpx-parser 1.14, JavaHelper 1.18 (`ColorConverter`) – keine Änderung an den Bibliotheken.

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) – Zeile 6b der Plan-Tabelle, Entscheidungen L3–L11.

## Global Constraints

- Lizenzkopf in jeder neuen .java-Datei, vollständiges Javadoc (alle `@param`/`@return`/`@throws`, `{@code}` für `<…>`), keine Compiler-Warnungen in main und test. UI-Texte englisch.
- Tests ohne Netz, ohne die echten Einstellungen, keine privaten Touren im Repo. Tests, die eine der beiden Einstellungen ändern, entfernen sie danach wieder (`GPXEditorPreferences.store().remove(<Einstellung>.getKey())` in `@AfterEach`).
- Commits auf `NoRestForTheWicked`, einer je Task; Push und Versionsnummern macht der Nutzer. Nur GPXEditor ist betroffen.
- Testlauf je Task: ein Aufruf `gradlew build uiTest '-PuiTests=<Klasse>' -PofflineCheck`. Voller Lauf parallel zum Review und nach den Fixes, `uiTestScreen` einmal vor der manuellen Prüfung.
- Gelesen wird immer alles, unabhängig von den Einstellungen.
- `line` selbst (`color`, `opacity`, `width`, `linecap`) gehört zu keinem der beiden Formate und wird immer geschrieben.
- Die Garmin-Farbe steht weiter vor `line` (L6), Breiten bleiben Pixel (L2).
- Nicht in diesem Plan: `GarminCrapFilter`, Symbolnamen und Icons der Wegpunkte, `TrackPointExtension` (Puls, Temperatur), Schreiben von `locus:activity`, das Wiki (Plan 7).

## Was sich für den Nutzer ändert

| Fall | Heute | Danach (Voreinstellung: LocusMap an, Garmin aus) |
|---|---|---|
| Locus-Track in `#483D8B` öffnen | Liste, Karte, Diagramm, 3D zeigen `DarkMagenta` | überall `#483D8B` |
| Datei nur öffnen | `gpxx:DisplayColor` wird ergänzt, Datei gilt als geändert | nichts wird ergänzt, Datei bleibt unverändert – auch mit Garmin an |
| Stil speichern | Garmin-, `line`- und Locus-Werte | `line` und Locus; eine vorhandene Garmin-Farbe wird entfernt |
| Farbe wählen | 17 Garmin-Farben | `ColorPicker`; die 16 sichtbaren Garmin-Farben stehen darin unter „Custom Colors“ |
| Neue Datei | drei Garmin-Angaben im Kopf | nur `xmlns:locus`; Garmin kommt dazu, sobald es in der Datei vorkommt |

Mit Garmin an bleibt der Dialog bei den 17 Farben, und Regel L3 gilt weiter: Eine genaue Farbe in der Datei bleibt, wenn die gewählte Garmin-Farbe die nächstliegende zu ihr ist.
Beim Speichern bekommen wie bisher alle markierten Tracks denselben Stil, ohne Garmin also auch genau dieselbe Farbe.

### Welche Farbe gilt beim Lesen

1. `line/color` lesbar und kein `DisplayColor`: die genaue Farbe.
2. Beide da, `DisplayColor` ist die nächstliegende Garmin-Farbe zu `line/color`: die genaue Farbe.
3. Beide da, aber widersprüchlich: `DisplayColor`. So sehen Dateien aus, deren Farbe GPXEditor vor Plan 6 geändert hat (nur `DisplayColor` war neu); die Anzeige bleibt damit wie heute. `Transparent` fällt auch hierunter (`line/color` ist dann `000000`).
4. Nur `DisplayColor`: dessen Farbe. Nichts Lesbares: Voreinstellung der Art (Track rot, Route blau).

### Was beim Speichern eines Stils geschrieben und entfernt wird

| | eingeschaltet | ausgeschaltet |
|---|---|---|
| Garmin | `DisplayColor` = nächstliegende Garmin-Farbe | `DisplayColor` von Track **und** Route entfernen (nach „Convert“ kann das der anderen Art dastehen); ein dadurch leeres `gpxx:TrackExtension`/`RouteExtension` auch. Alles andere von Garmin bleibt |
| LocusMap | `lsColorBase`, `lsWidth`, `lsUnits` | diese drei entfernen, ein dadurch leeres `line/extensions` auch. `locus:activity` bleibt |

Das Entfernen verhindert Widersprüche: In LocusMap gewinnen `lsWidth` und `lsColorBase`, alte Werte würden den neuen Stil verdecken.

## Review Focus

1. Garmin aus, ein Track mit Garmin-Angaben kommt aus einer anderen Datei (Kopieren, Verschieben, neuer Track): Die gespeicherte Datei ist wohlgeformtes XML, jedes benutzte Präfix ist deklariert (Task 2).
2. Einstellung zwischen Laden und Speichern umgeschaltet: der Kopf passt zum Inhalt (Task 2).
3. Zweimal hintereinander gespeichert, dazwischen Garmin aus- und wieder eingeschaltet: Nach dem Entfernen landen neue Werte in der Datei, nicht in gemerkten alten Knoten (Task 2).
4. Farbe mit Deckkraft aus dem „Custom Color“-Dialog des `ColorPicker`: Die Deckkraft geht in den Opacity-Regler, die Farbe bleibt deckend (Task 3).
5. Track mit `DisplayColor` `Transparent` bei ausgeschaltetem Garmin: Der Dialog zeigt Schwarz mit Deckkraft 0; Speichern ohne Änderung macht ihn nicht sichtbar (Task 3).

---

### Task 1: `LineStyle` kennt die genaue Farbe

**Files:**
- Modify: `src/main/java/tf/gpx/edit/extension/LineStyle.java`, `LineStyleWriter.java`, `GarminColor.java`, `TrackActivity.java`
- Modify (Aufrufer): `values/EditLineStyle.java`, `actions/UpdateLineStyleAction.java`, `parser/KMLParser.java`, `parser/KMLWriter.java`, `parser/KMLLineStyle.java`, `viewer/TrackMap.java`, `helper/GPXMeasurableView.java`, `viewer/charts/AbstractChart.java`, `elevation/SRTMDataViewer_fxyz3d.java` (alle Fundstellen: Suche nach `getLineStyle().getColor()`, `getJSColor`, `getHexColor`, `DEFAULT_*_COLOR`)
- Test: `items/TestLineStyle.java`, `actions/TestUpdateLineStyle.java`, `parser/TestKMLTracksRoutes.java`, `main/TrackMapMarkerUiTest.java`, `main/LineStyleUndoUiTest.java`, `extension/TestGarminColor.java`, `extension/TestTrackActivity.java`

**Interfaces:**
- Produces:
  - `LineStyle.DEFAULT_COLOR`, `DEFAULT_ROUTE_COLOR`, `DEFAULT_TRACK_COLOR`: `Color` (`Color.BLACK`, `BLUE`, `RED`)
  - `Color LineStyle.getColor()` – deckend oder `Color.TRANSPARENT`
  - `void LineStyle.setColor(Color color)` – Deckkraft der Farbe wird verworfen, außer bei `Color.TRANSPARENT`; `null` → `IllegalArgumentException`. Ersetzt auch `setColorFromHexColor` (entfällt)
  - `static Color LineStyle.defaultColor(GPXLineItemType)`, `static boolean isDifferentFromDefault(LineStyle, Color)`, Konstruktoren mit `Color` als Voreinstellung
  - `static GarminColor GarminColor.getGarminColorForJavaFXColor(Color)` – genau diese, sonst die nächstliegende (bisher: sonst Schwarz)
  - `Color LineStyleWriter.writeColor(Color color, double opacity)` – gibt die Farbe zurück, die jetzt in der Datei steht (L3); `writeOpacity(double, Color)`; `writeHexColor` entfällt
- Karte: `ColorConverter.JavaFXtoCSS(color)` statt `getJSColor()`. Diagramm: `ColorConverter.JavaFXtoRGBHex(color)` wie bisher ohne `#`.

- [ ] **Step 1: Tests schreiben**

In `TestLineStyle` (Hilfsmethoden `load`, `reload`, `value` gibt es):

```java
@Test
public void exactColorIsShown() throws IOException {
    final GPXFile file = load(LINE + "<color>483D8B</color></line>");
    Assertions.assertEquals(Color.web("#483D8B"), file.getGPXTracks().get(0).getLineStyle().getColor());
    // only shown: nothing is added
    Assertions.assertNull(value(file.getGPXTracks().get(0), KnownAttribute.DisplayColor_Track));
    Assertions.assertFalse(file.hasUnsavedChanges());
}

@Test
public void garminColorOfTheSameColorKeepsTheExactOne() throws IOException {
    // <line> 483D8B + DisplayColor DarkMagenta -> #483D8B
}

@Test
public void contradictingGarminColorWins() throws IOException {
    // <line> 0000FF + DisplayColor Magenta -> Color.MAGENTA; <line> 000000 + DisplayColor Transparent -> Color.TRANSPARENT
}

@Test
public void anyColorIsWritten() throws IOException {
    // setColor(Color.web("#FF8000")) on a track without extensions, reload:
    // color "FF8000", lsColorBase "#FFFF8000", getColor() Color.web("#FF8000"), DisplayColor = name of the nearest garmin color
}
```

`TestTrackActivity`: `locus:activity` `hiking` → `Activity.NONE` statt `IllegalArgumentException`.
`TestKMLTracksRoutes`: die Route mit `7FFF00` liefert `7FFF00` statt `FFFF00`.
`TestGarminColor`: `getGarminColorForJavaFXColor(Color.web("#483D8B"))` → `DarkMagenta`, `Color.TRANSPARENT` → `Transparent`, `Color.BLACK` → `Black`.
Vorhandene Tests auf `Color` umstellen (`GarminColor.X.getJavaFXColor()`), Erwartungen sonst unverändert. Ausnahmen, bewusst anders: `testFileWithLineColor` erwartet `#483D8B` und kein `DisplayColor`; `garminColorIsBeforeLine` prüft im Fall „shown“, dass keine Garmin-Farbe entsteht; `exactColorPerTrack` setzt `DarkMagenta` ausdrücklich, so wie der Dialog es tut.

- [ ] **Step 2: Tests laufen lassen**

Run: `gradlew test --tests '*TestLineStyle' --tests '*TestTrackActivity' --tests '*TestKMLTracksRoutes' --tests '*TestGarminColor' -PofflineCheck`
Expected: zuerst Compiler-Fehler (Typ `Color`); nach dem Umstellen nur der Signaturen schlagen die vier neuen Tests, `hiking` und `7FFF00` fehl.

- [ ] **Step 3: Umsetzen**

- `getColor()` nach der Regel „Welche Farbe gilt beim Lesen“; es schreibt nichts und ruft `lineStyleHasChanged()` nicht mehr auf.
- `writeColor`: Ist `color` selbst eine Garmin-Farbe und die nächstliegende zur lesbaren Farbe der Datei, bleibt diese (L3), sonst wird `color` geschrieben. `setColor` merkt sich den Rückgabewert.
- `KMLParser.populateLineStyle`: deckende Farbe übergeben (die ersten sechs Stellen von `JavaFXtoRGBHex`), Deckkraft wie bisher getrennt – ein KML-Schwarz mit Deckkraft 0 darf nicht zu `Transparent` werden.
- `EditLineStyle` wählt in dieser Stufe weiter aus den 17 Farben und zeigt die nächstliegende an.
- `Activity.fromString`: unbekannte Werte → `NONE`.
- `GarminColor`: Methoden ohne Aufrufer in main entfernen, samt ihren Tests (`getJSColor`, `getJavaFXColorForJSColor`, `getJSColorForJavaFXColor`, `getGarminColorForJSColor`).

- [ ] **Step 4: Tests laufen lassen**

Run: `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.LineStyleUndoUiTest,tf.gpx.edit.main.TrackMapMarkerUiTest' -PofflineCheck`
Expected: BUILD SUCCESSFUL, keine Warnungen.

- [ ] **Step 5: Commit** – `Line style: exact colors everywhere, nothing written while reading`

---

### Task 2: Einstellungen, Schreiben und Kopf

**Files:**
- Modify: `helper/GPXEditorPreferences.java`, `extension/LineStyleWriter.java`, `extension/KnownExtensionAttributes.java`, `extension/DefaultExtensionHolder.java`, `items/GPXFile.java`
- Test: `items/TestLineStyle.java`, `extension/TestLocusExtensions.java`, `extension/TestGPXExtensions.java`, neu `items/TestExtensionSettings.java`

**Interfaces:**
- Consumes: `LineStyleWriter.writeColor/writeOpacity/writeWidth`, `LineStyle.setColor(Color)` aus Task 1
- Produces:
  - `GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS("writeGarminExtensions", false, Boolean)` und `WRITE_LOCUS_EXTENSIONS("writeLocusExtensions", true, Boolean)`
  - `static void KnownExtensionAttributes.removeAttribute(Extension extension, KnownAttribute attr)` – fehlt das Attribut, passiert nichts
  - `static Set<ExtensionClass> KnownExtensionAttributes.usedClasses(Extension extension)` – welche der vier deklarierten Formate (`GarminGPX`, `GarminTrkpt`, `GarminTrksts`, `Locus`) als Präfix vorkommen, auch in verschachtelten Extensions

- [ ] **Step 1: Tests schreiben**

`TestExtensionSettings`, neue Klasse; jede Kombination an Track und Route:

```java
@Test public void defaults()                    // garmin false, locus true
@Test public void onlyLocus()                   // style on "": line + lsColorBase/lsWidth/lsUnits, no "gpxx:" in the file
@Test public void onlyGarmin()                  // DisplayColor before line, no "locus:" elements
@Test public void bothOff()                     // only line; reload shows the same color, width and opacity
@Test public void oldGarminColorIsRemoved()     // DisplayColor of track AND route gone; <gpxx:TrackExtension> with another child stays, with that child
@Test public void oldLocusValuesAreRemoved()    // locus off: the three values gone, locus:activity stays, no empty <extensions/> in line
@Test public void settingChangedBetweenSaves()  // garmin on -> Red, off -> Blue, on -> Green: file has Green in color, lsColorBase and DisplayColor
@Test public void undoBringsGarminColorBack()   // UpdateLineStyleAction with garmin off, undo: DisplayColor as before
```

Kopf, ebenfalls dort. „Wohlgeformt“ heißt: Ein `DocumentBuilder` mit `setNamespaceAware(true)` liest die gespeicherte Datei ohne Exception.

```java
@Test public void headerOfNewFile()             // default: xmlns:locus, no xmlns:gpxx/gpxtpx/gpxtrkx, no garmin in xsi:schemaLocation
@Test public void headerDeclaresWhatIsUsed()    // garmin off, track with gpxx extension and point with gpxtpx:hr moved into a new GPXFile WITHOUT extendHeader: well-formed
@Test public void headerFollowsSetting()        // loaded with garmin off, switched on, style saved: well-formed, DisplayColor there
@Test public void existingHeaderStays()         // garmin off, file declares gpxx without using it: declaration still there after saving
```

- [ ] **Step 2: Tests laufen lassen**

Run: `gradlew test --tests '*TestExtensionSettings' -PofflineCheck`
Expected: Compiler-Fehler wegen der fehlenden Einstellungen; nach deren Anlage FAIL in `onlyLocus`, `onlyGarmin`, `bothOff`, `oldGarminColorIsRemoved`, `oldLocusValuesAreRemoved` und `headerOfNewFile`. Die übrigen sind schon grün, weil heute immer alles geschrieben und deklariert wird; sie sichern die Fehler ab, die erst durch Entfernen und Weglassen möglich werden. Damit sie das wirklich tun, `settingChangedBetweenSaves` einmal ohne das Leeren des Zwischenspeichers und `headerDeclaresWhatIsUsed` sowie `headerFollowsSetting` einmal ohne die Prüfung auf benutzte Formate bzw. ohne `setHeader()` beim Speichern laufen lassen – sie müssen dann fehlschlagen.

- [ ] **Step 3: Umsetzen**

- `LineStyleWriter` nach der Tabelle „Was beim Speichern …“: `writeColor` schreibt oder entfernt `DisplayColor` und `lsColorBase`, `writeOpacity` `lsColorBase`, `writeWidth` `lsWidth` und `lsUnits`. Ohne Garmin schreibt `writeColor` immer die gewählte Farbe (L3 gilt nur mit Garmin). Die Einstellungen werden bei jedem Aufruf gelesen.
- `removeAttribute` leert danach den Zwischenspeicher `extensionNodes` von `DefaultExtensionHolder` (über `setNodeList` oder eine eigene Methode) – sonst gehen spätere Werte in den entfernten Knoten.
- `GPXFile.setHeader()`: `xmlns` und `xsi` immer; je Format die Angabe, wenn es eingeschaltet ist oder in einer Extension von Datei, Metadaten, Tracks, Segmenten, Routen oder Wegpunkten vorkommt. Eingeschaltetes Garmin gleicht die Adresse an wie heute, sonst wird nur ergänzt, was fehlt. `xsi:schemaLocation` bekommt die Paare derselben Garmin-Formate. Vorhandene Angaben werden nie entfernt.
- `GPXFile.writeToFile` ruft `setHeader()` vor dem Schreiben auf.
- Vorhandene Tests, die Garmin-Werte erwarten (`TestGPXExtensions`, `TestLocusExtensions`, Teile von `TestLineStyle` und `TestUpdateLineStyle`), schalten Garmin in `@BeforeEach` ein.

- [ ] **Step 4: Tests laufen lassen**

Run: `gradlew build -PofflineCheck`
Expected: BUILD SUCCESSFUL, keine Warnungen.

- [ ] **Step 5: Commit** – `Garmin and locus map extensions can be switched on and off`

---

### Task 3: Preferences und Farbwahl im Dialog

**Files:**
- Modify: `main/PreferenceEditor.java`, `values/EditLineStyle.java`
- Test: `main/PreferenceEditorUiTest.java`, `main/LineStyleUndoUiTest.java`

**Interfaces:**
- Consumes: die beiden Einstellungen aus Task 2, `LineStyle.getColor()/setColor(Color)` aus Task 1

- [ ] **Step 1: Tests schreiben**

`PreferenceEditorUiTest.extensionSettings`: beide Einstellungen auf das Gegenteil der Voreinstellung, `initPreferences()` + `savePreferences()` → unverändert; Häkchen umgesetzt und gespeichert → Einstellung umgekehrt.

`LineStyleUndoUiTest` (Dialog öffnen und speichern wie in `dialogKeepsWideLines`; dessen Ablauf dafür in eine Hilfsmethode ziehen, die vor dem Speichern einen Schritt im Dialog ausführt):

```java
@Test public void dialogOffersAnyColor(...)          // garmin off: ColorPicker visible, list not; value #FF8000 -> track color #FF8000, map shows "#FF8000"
@Test public void dialogKeepsExactColor(...)         // garmin off, track #483D8B, only the width changed -> still #483D8B
@Test public void dialogTakesOpacityOfColor(...)     // ColorPicker value Color.web("#FF8000", 0.5) -> opacity slider 0.5, color #FF8000
@Test public void dialogOfTransparentTrack(...)      // garmin off, DisplayColor Transparent: picker black, opacity 0; saved: opacity 0.0
@Test public void dialogIsRestrictedWithGarmin(...)  // garmin on: list visible with 17 colors, ColorPicker not
```

- [ ] **Step 2: Tests laufen lassen**

Run: `gradlew build uiTest '-PuiTests=tf.gpx.edit.main.LineStyleUndoUiTest,tf.gpx.edit.main.PreferenceEditorUiTest' -PofflineCheck`
Expected: die sechs neuen Tests FAIL.

- [ ] **Step 3: Umsetzen**

- `PreferenceEditor`: neuer Abschnitt `Extensions in GPX files` vor `Misc`, zwei Häkchen nebeneinander:
  - `Write Garmin extensions:` – Tooltip `Color of tracks and routes for Garmin devices and programs - restricts the line color to the 17 colors Garmin knows`
  - `Write LocusMap extensions:` – Tooltip `Color, opacity and width of tracks and routes for LocusMap`
- `EditLineStyle`: Liste und `ColorPicker` in derselben Zelle des Grids, je nach Einstellung ist genau eines `visible` und `managed`; entschieden wird bei jedem Öffnen (`initProperties`). Die 16 Garmin-Farben ohne `Transparent` kommen einmalig in `ColorPicker.getCustomColors()`. Der Dialog bleibt ohne CSS-Änderungen.
- Beispiellinie und Speichern nehmen die Farbe von dem sichtbaren der beiden.

- [ ] **Step 4: Tests laufen lassen** – Aufruf aus Step 2, Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit** – `Line style dialog: any color unless garmin extensions are written`

---

## Abschluss

1. Voller Lauf `gradlew build uiTest -PofflineCheck`, parallel dazu das unabhängige Review; danach eine Runde Korrekturen mit Test zuerst.
2. Zweiter voller Lauf, `uiTestScreen` einmal, `installDist`.
3. Probe an Kopien der Beispieldateien des Nutzers: öffnen und speichern ändert `extensions` nicht; Stil speichern in allen vier Kombinationen ergibt wohlgeformtes XML.
4. Spec, Zeile 6b: Commits, Funde, offene Minors.

## Manuelle Prüfung durch den Nutzer

1. **Preferences:** Der Abschnitt „Extensions in GPX files“ ist da, LocusMap an, Garmin aus.
2. **Farbe:** Locus-Track öffnen, „Line style…“, eine beliebige Farbe wählen (z. B. Orange) und speichern. Liste und Karte zeigen genau diese Farbe, das Höhendiagramm erst, wenn der Track neu ausgewählt wird (das war schon immer so).
3. **LocusMap:** Datei speichern und importieren – Farbe, Breite und Deckkraft wie in GPXEditor.
4. **Alte Datei:** Einen Track mit Garmin-Farbe öffnen und nur den Stil speichern: In der Datei steht kein `gpxx:DisplayColor` mehr. Undo bringt es zurück.
5. **Garmin an:** Der Dialog bietet nur noch die 17 Farben an; nach dem Speichern steht `gpxx:DisplayColor` vor `line`.
6. **Nur öffnen:** Eine Datei direkt aus LocusMap gilt nach dem Öffnen nicht als geändert.
