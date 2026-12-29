# Plan 6 – Linienstil für LocusMap

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Wer in GPXEditor den Linienstil eines Tracks oder einer Route speichert, bekommt in der Datei alle Werte passend zueinander – auch die, die LocusMap liest, und auch in Tracks, die sie bisher nicht hatten.

**Architecture:** `KnownExtensionAttributes` kann Extensions in Extensions (`line/extensions/locus:…`) anlegen und ändern und fügt Attribute in Schema-Reihenfolge ein. Eine neue Klasse `LineStyleWriter` entscheidet als einzige Stelle, welche Attribute ein Linienstil schreibt; `LineStyle` ruft nur sie auf. Darauf setzt später das Vorhaben „Garmin/LocusMap einstellbar“ auf (Spec, Zeile 6b).

**Tech Stack:** Java 25, JUnit 5, gpx-parser 1.14 (DOM-Knoten in den Extensions).

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) – Zeile 6 der Plan-Tabelle, Entscheidungen L1–L5 (L2 am 29.12.2026 nach dem Breitentest geändert).

## Global Constraints

- Lizenzkopf in jeder neuen .java-Datei, vollständiges Javadoc (alle `@param`/`@return`/`@throws`, `{@code}` für `<…>`), keine Compiler-Warnungen in main und test. UI-Texte englisch.
- Tests ohne Netz, ohne die echten Einstellungen. Die Beispieldateien des Nutzers sind private Touren: nicht ins Repo, Tests nehmen erfundene Koordinaten.
- Commits auf `NoRestForTheWicked`, einer je Task; Push und Versionsnummern macht der Nutzer. Nur GPXEditor ist betroffen.
- Testlauf je Task: ein Aufruf `gradlew build uiTest '-PuiTests=<Klasse>' -PofflineCheck`. Voller Lauf parallel zum Review und nach den Fixes, `uiTestScreen` einmal vor der manuellen Prüfung.
- Nur öffnen und speichern ändert `line` und die Locus-Werte nicht.
- Nicht in diesem Plan: Einstellungen für Garmin/LocusMap, freie Farbwahl im Dialog (Zeile 6b), `locus:activity`.

## Bestandsaufnahme (29.12.2026)

Mit einem temporären Test an einer Datei des Nutzers nachgestellt, sofern nicht anders vermerkt:

| Fall | Heute |
|---|---|
| Stil eines Locus-Tracks ändern | `width` und `opacity` neu; `color`, `lsColorBase`, `lsWidth` bleiben alt; die neue Farbe steht nur in `gpxx:DisplayColor` |
| `lsWidth` in Track ohne `line` setzen | `NullPointerException` in `KnownExtensionAttributes.setValueForAttribute` |
| `lsWidth` in Track mit `line` ohne `extensions` | landet direkt in `line`, GPXEditor liest es selbst nicht zurück |
| `linecap` in einer Locus-Datei | steht hinter `<extensions>`, das Schema verlangt es davor |
| Datei nicht aus Locus | Kopf ohne `xmlns:locus` |
| Breite in LocusMap (Test des Nutzers mit fünf Linien, 29.12.2026) | Locus zeichnet nach `lsWidth` und beachtet `width` nur, wenn `lsWidth` fehlt – dann als Pixel. `width` in Millimetern stört Locus also nicht |
| Umrechnung Pixel/Millimeter | `UnitConverter` nimmt die Auflösung des Bildschirms, außerhalb des FX-Threads 1 dpi: dieselbe Linie bekäme je Rechner andere Millimeter |
| Farbe lesen, Breite setzen, Farbe setzen | aus dem Code gelesen, Test in Task 1: `DefaultExtensionHolder` merkt sich Knoten, `setNodeList` legt Kopien an – die zweite Farbe geht vermutlich in den alten Knoten und fehlt in der Datei |

## Was geschrieben wird

Beispiel Rot, 3 Pixel, Deckkraft 0,5 auf einem Track ohne Extensions:

```xml
<extensions>
  <gpxx:TrackExtension><gpxx:DisplayColor>Red</gpxx:DisplayColor></gpxx:TrackExtension>
  <line xmlns="http://www.topografix.com/GPX/gpx_style/0/2">
    <color>FF0000</color>
    <opacity>0.5</opacity>
    <width>0.79</width>
    <linecap>square</linecap>
    <extensions>
      <locus:lsColorBase>#80FF0000</locus:lsColorBase>
      <locus:lsWidth>3.0</locus:lsWidth>
      <locus:lsUnits>PIXELS</locus:lsUnits>
    </extensions>
  </line>
</extensions>
```

- `lsColorBase` = `#AARRGGBB`, `AA` = `Math.round(Deckkraft * 255)` (0.70 → `B3`, 0.59 → `96`, wie in echten Locus-Dateien).
- `width` steht in Millimetern, wie es `gpx_style.xsd` festlegt, `lsWidth` mit `lsUnits` = `PIXELS` in Pixeln. Umgerechnet wird fest mit 96 Pixeln je Zoll (CSS-Pixel, so zeichnet auch Leaflet), gerundet auf zwei Nachkommastellen: 3 → 0.79, 4 → 1.06, 5 → 1.32, 6 → 1.59.
- Gelesen wird `lsWidth` in der Einheit `lsUnits`; fehlt `lsWidth`, dann `width` in `lsUnits`. Ohne `lsUnits` gilt Pixel – so stehen die Breiten in vorhandenen Dateien, und so liest es auch Locus.
- `color` bleibt stehen, wenn die gewählte Garmin-Farbe schon die nächstliegende zu ihr ist – sonst würde Speichern ohne Farbwechsel eine genaue Locus-Farbe runden. `lsColorBase` folgt immer `color`.
- `Transparent` hat keine eigene RGB-Farbe: `color` = `000000`, `lsColorBase` = `#00000000`, unabhängig von der Deckkraft.

## Review Focus

1. Unlesbare Farbe in `line/color` (`red`, leer, 3-stellig): Speichern eines Stils ersetzt sie, statt mit einer Exception abzubrechen (Task 2).
2. Ältere Locus-Dateien deklarieren `xmlns:locus="http://www.locusmap.eu"`: die Angabe bleibt, wie sie ist (Task 1).
3. `line` mit leerem `<extensions/>`: Werte landen dort, es entsteht kein zweites `extensions` (Task 1).
4. Mehrere Tracks markiert, jeder mit eigener genauer Farbe, eine gemeinsame Farbe gespeichert: je Track entscheidet seine eigene Farbe, ob sie bleibt (Task 3).
5. Datei, in der `width` und `lsWidth` nicht zusammenpassen, weil GPXEditor bisher nur `width` änderte: GPXEditor zeigt die Breite, die auch Locus zeigt (`lsWidth`); der nächste gespeicherte Stil bringt beide zusammen (Task 2).
6. Datei mit `lsUnits` = `MILLIMETERS`: nach dem Speichern gleich breite Linie, `lsWidth` in Pixeln (Task 2).

---

### Task 1: Extensions in Extensions schreiben

**Files:**
- Modify: `src/main/java/tf/gpx/edit/extension/KnownExtensionAttributes.java`, `DefaultExtensionHolder.java`, `src/main/java/tf/gpx/edit/items/GPXFile.java` (`setHeader`)
- Test: `src/test/java/tf/gpx/edit/extension/TestLocusExtensions.java`, `TestGPXExtensions.java`

**Interfaces:**
- Produces: `KnownExtensionAttributes.setValueForAttribute(Extension, KnownAttribute, String)` – Signatur unverändert, legt für Attribute mit `getParentExtension() != null` fehlende Knoten (`line`, darin `extensions`) an. `getValueForAttribute` sucht solche Attribute im `extensions` des Eltern-Knotens.
- Produces: `ExtensionClass.Locus.getSchemaDefinition()` = `https://www.locusmap.app`.

- [ ] **Step 1: Failing tests** in `TestLocusExtensions`. Helfer `load(String extensions)` schreibt eine kleine GPX-Datei (ein Track, zwei Punkte) in ein `@TempDir`, `reload(GPXFile)` speichert und lädt neu, `value(GPXFile, KnownAttribute)` liest vom ersten Track:

```java
// für jede Ausgangslage: "", line ohne extensions, line mit leerem <extensions/>, nur gpxx:TrackExtension
setValueForAttribute(track.getExtension(), KnownAttribute.lsWidth, "3.0");
Assertions.assertEquals("3.0", value(file, KnownAttribute.lsWidth));
final GPXFile saved = reload(file);
Assertions.assertEquals("3.0", value(saved, KnownAttribute.lsWidth));
// genau eine line, darin genau ein extensions; vorhandene Werte (color, DisplayColor) unverändert
```

  - `attributesInSchemaOrder`: `linecap`, `width`, `color`, `lsUnits`, `lsColorBase` in dieser Folge gesetzt → in der gespeicherten Datei `color`, `width`, `linecap`, `extensions` und darin `lsColorBase`, `lsUnits`. Ebenso `linecap` in einer `line`, die schon `extensions` hat.
  - `laterChangeIsSaved`: Track mit `DisplayColor` Cyan; `DisplayColor_Track` lesen, `width` setzen, `DisplayColor_Track` auf `Blue` setzen, `reload` → `Blue`.
  - `savedFileIsNamespaceAware`: Datei ohne `xmlns:locus`, `lsWidth` setzen, speichern, mit `DocumentBuilderFactory` und `setNamespaceAware(true)` parsen → kein Fehler, Namespace von `lsWidth` ist `https://www.locusmap.app`.
  - in `TestGPXExtensions`: neue Datei hat `xmlns:locus` = `https://www.locusmap.app`; `testxmnls.gpx` behält `http://www.locusmap.eu` (Zeile 94 vergleicht künftig mit diesem Text statt mit der Konstante).
- [ ] **Step 2:** `gradlew build -PofflineCheck` → die neuen Tests schlagen fehl (NPE, `null` statt `3.0`, falsche Reihenfolge, `Cyan` statt `Blue`, ungebundenes Präfix). Ist `laterChangeIsSaved` schon grün, war die Vermutung falsch: Test behalten, Änderung am Zwischenspeicher weglassen.
- [ ] **Step 3: Umsetzen**
  - `DefaultExtensionHolder` überschreibt `setNodeList`: ruft `super`, leert `extensionNodes`, setzt `myExtension` zurück und sucht neu.
  - Attribute mit Eltern-Extension: Knoten der Eltern-Extension über `getExtensionNodeForClass(attr.getParentExtension())`, darin das Kind `extensions`, darin das Attribut. Fehlt die Eltern-Extension, wird sie mit demselben Code angelegt wie heute jede fehlende Extension (mit `xmlns`); die drei Schritte „Knoten finden oder anlegen“, „Attribut finden oder anlegen“, „neuen Knoten in die Liste“ werden dafür eigene private Methoden.
  - Einfügen: vor dem ersten Geschwister, das ein in `KnownAttribute` später stehendes Attribut derselben Extension und Eltern-Extension ist, sonst am Ende. Die Reihenfolge der Konstanten entspricht dem Schema, bei `Line` steht `extensions` zuletzt.
  - `GPXFile.setHeader`: `xmlns:locus` setzen, wenn die Datei noch keines hat – wie bei Garmin immer, damit Undo den Kopf nicht anfassen muss.
- [ ] **Step 4:** `gradlew build -PofflineCheck` → grün.
- [ ] **Step 5: Commit** „Extensions of extensions can be written, attributes in schema order“.

### Task 2: `LineStyleWriter` – alle Werte passend zueinander

**Files:**
- Create: `src/main/java/tf/gpx/edit/extension/LineStyleWriter.java`
- Modify: `src/main/java/tf/gpx/edit/extension/LineStyle.java`
- Test: `src/test/java/tf/gpx/edit/items/TestLineStyle.java`

**Interfaces:**
- Consumes: Task 1.
- Produces (paketweit, `LineStyle` ist der einzige Aufrufer von `setValueForAttribute` für Linienstile über diese Klasse):
  - `LineStyleWriter(Extension extension, KnownAttribute garminColor)`
  - `void writeColor(GarminColor color, double opacity)` – `DisplayColor`, `color` (falls nötig, s. o.), `lsColorBase`
  - `void writeHexColor(String hexColor, double opacity)` – wie `writeColor`, aber `color` bekommt genau diesen Wert (KML-Import)
  - `void writeOpacity(double opacity, GarminColor color)` – `opacity`, `lsColorBase` aus `color` der Datei, ersatzweise aus der Garmin-Farbe
  - `void writeWidth(double pixels)` – `width` in Millimetern, `lsWidth` in Pixeln, `lsUnits` = `PIXELS`
  - `static double pixelToMillimeter(double pixels)`, `static double millimeterToPixel(double millimeters)` – mit festen 96 Pixeln je Zoll, ungerundet; `LineStyle` liest damit und braucht `UnitConverter` nicht mehr
  - `void writeLinecap(LineStyle.Linecap linecap)`

- [ ] **Step 1: Failing tests** in `TestLineStyle`, jeweils nach Speichern und Laden geprüft:
  - `allValuesOfNewStyle`: Track ohne Extensions, Red / 3.0 / 0.5 / Square → genau die Werte aus „Was geschrieben wird“.
  - `styleOfLocusTrack`: Ausgang `0000FF`, `0.70`, `6.0`, `#B30000FF`, `6.0`, `PIXELS`; Red / 3.0 / 0.5 → `FF0000`, `0.5`, `0.79`, `#80FF0000`, `3.0`, `PIXELS`; `getWidth()` nach dem Laden 3.0.
  - `widthIsReadLikeLocus`: `width` 3.0 mit `lsWidth` 6.0 `PIXELS` → 6.0; nur `width` 5.0 → 5.0; `width` 1.59 mit leerem `lsWidth` → 1.59.
  - `exactColorStays`: `testxmnls.gpx` (`483D8B`, 0.59), `setColor(DarkMagenta)` und `setWidth(4.0)` → `color` `483D8B`, `lsColorBase` `#96483D8B`; danach `setColor(Red)` → `FF0000`, `#96FF0000`.
  - `differentGarminColorIsRepaired`: `DisplayColor` Magenta, `color` `0000FF` (so speicherte GPXEditor bisher); `setColor(Magenta)` → `color` `FF00FF`.
  - `unreadableColorIsReplaced`: `color` = `red`, `""`, `F00` mit vorhandenem `DisplayColor`; `setColor(Blue)` → `0000FF`, keine Exception.
  - `transparent` → `000000`, `#00000000`, Deckkraft bleibt.
  - `widthInMillimetersBecomesPixels` ersetzt den Millimeter-Teil von `widthSurvivesSaveInUnitOfFile`: `getWidth()` vor und nach `setWidth(getWidth())`, Speichern und Laden gleich (Toleranz 0,01), `lsUnits` = `PIXELS`. Im Pixel-Teil des alten Tests steht nach `setWidth(5.0)` künftig `width` = `1.32` und `lsWidth` = `5.0`.
  - `routeGetsSameValues`: dasselbe wie `allValuesOfNewStyle` mit einer Route, `DisplayColor` in `gpxx:RouteExtension`.
  - `testIsDifferentFromDefault` nimmt künftig `DisplayColor_Track` statt `color` als Garmin-Attribut (`color` war nie eines).
- [ ] **Step 2:** `gradlew build -PofflineCheck` → die neuen Tests schlagen fehl.
- [ ] **Step 3:** umsetzen. Die Setter von `LineStyle` behalten ihre Signaturen; `setWidth` setzt die gemerkte Einheit auf `PIXELS`. `getColor()` schreibt beim Lesen weiter nur `DisplayColor` (wird mit 6b entschieden).
- [ ] **Step 4:** `gradlew build -PofflineCheck` → grün, auch `TestKMLTracksRoutes` und `TestKMLValidation`.
- [ ] **Step 5: Commit** „Line style: color, width and opacity also for LocusMap, width in millimeters as in gpx_style.xsd“.

### Task 3: Undo, mehrere Tracks, Abschluss

**Files:**
- Modify (nur falls ein Test es verlangt): `src/main/java/tf/gpx/edit/actions/UpdateLineStyleAction.java`
- Test: `src/test/java/tf/gpx/edit/actions/TestUpdateLineStyle.java`, `src/test/java/tf/gpx/edit/parser/TestKMLTracksRoutes.java`
- Modify: Spec, Zeile 6

- [ ] **Step 1: Tests** in `TestUpdateLineStyle`:
  - `undoRestoresLocusValues`: Locus-Track, Stil ändern, Undo → gespeicherte Datei gleich der vorher gespeicherten; Redo → neue Werte. Zweimal hintereinander.
  - `exactColorPerTrack`: zwei Tracks `483D8B` und `0000FF`, gemeinsam `DarkMagenta` → `483D8B` bleibt, der zweite bekommt `8B008B`.
  - in `TestKMLTracksRoutes`: importierter Track mit Farbe hat `color` genau wie in der KML-Datei und dazu passendes `lsColorBase`.

  Sind sie sofort grün, je einmal gegenprüfen, dass sie bei zurückgenommener Umsetzung rot werden.
- [ ] **Step 2:** `gradlew build uiTest '-PuiTests=LineStyleUndoUiTest' -PofflineCheck` → grün.
- [ ] **Step 3: Commit** „Tests: undo and import of line styles for LocusMap“.
- [ ] **Step 4:** voller Lauf (`gradlew build uiTest -PofflineCheck`) parallel zum Review; Critical und Important in einem Durchgang beheben (Test zuerst), danach zweiter voller Lauf und `uiTestScreen`.
- [ ] **Step 5:** `installDist`, Spec-Zeile 6 mit Commits und offenen Minors, Commit.

## Manuelle Prüfung (Nutzer)

1. Eine Locus-Datei öffnen, „Line style“ auf andere Farbe, Breite und Deckkraft, speichern, in **LocusMap** importieren: Farbe, Breite und Deckkraft wie in GPXEditor.
2. Dasselbe mit einem Track, der nicht aus Locus stammt.
3. Nur die Breite eines Locus-Tracks ändern: die Farbe in LocusMap bleibt genau die alte.
4. Undo nach 1: GPXEditor zeigt den alten Stil, nach dem Speichern auch LocusMap.
5. Zwei Tracks verschiedener Dateien markieren und einen Stil speichern: beide stimmen.
