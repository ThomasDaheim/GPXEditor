# Plan 1 – Fundament: Einstellungen, Test-Hygiene, UI-Test-Gerüst

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** GPXEditors Einstellungen laufen über JavaHelpers `NodePreferencesStore`/`ITypedPreference`, Tests fassen nie die echten Einstellungen an und gehen in `gradlew build` nie ins Netz, jede Testklasse läuft einmal, und es gibt ein lauffähiges UI-Test-Gerüst (TestFX, `uiTest` ohne Bildschirm, `uiTestScreen`).

**Architecture:** `GPXEditorPreferences` wird ein `ITypedPreference`-Enum mit statischem `store()` wie `GeoTaggerPreferences`; der Knoten kommt aus der System-Property `gpxeditor.preferences` (Tests) oder bleibt `tf/gpx/edit/main` (Bestandsdaten). Die Gradle-Testtasks übernehmen 1:1 das Muster aus GeoTagger (`build.gradle`, Abschnitt „Tests“): `test` ohne Tags `UI`/`Online` und ohne Suite-Engine, `uiTest` mit Monocle, `uiTestScreen`, `onlineTest` für bewusste Netzläufe.

**Tech Stack:** Java 25, JavaFX 25.0.1, Gradle 9, JUnit 5.13, JavaHelper 1.18, TestFX 4.0.18, openjfx-monocle 21.0.2, org.gradle.test-retry 1.6.4.

**Spec:** [docs/superpowers/specs/2026-11-29-gpxeditor-umstellung-design.md](../specs/2026-11-29-gpxeditor-umstellung-design.md) (Entscheidungen F5, F6; Abgrenzung R1)

## Global Constraints

- Lizenzkopf (25 Zeilen, „Copyright (c) 2014ff Thomas Feuster“) in jeder neuen .java-Datei, auch in Tests – wörtlich aus `src/main/java/tf/gpx/edit/leafletmap/MapLayer.java`.
- Vollständiges Javadoc an neuen/geänderten öffentlichen Methoden (`@param`, `@return`, `@throws`, `{@code}` für `<...>`).
- Keine Compiler-Warnungen in main und test: `gradlew compileJava compileTestJava --rerun`.
- Bestehende Einstellungen des Nutzers bleiben erhalten: Knoten `tf/gpx/edit/main`, alle Schlüssel unverändert (auch `recentWindowHeigth`, `algorithm`, `epsilon`).
- Test-Knoten: `tf/gpx/edit/test` (System-Property `gpxeditor.preferences`), bei parallelen UI-Test-JVMs `tf/gpx/edit/test/worker<n>`.
- Testläufe: pro Task ein Aufruf `gradlew build uiTest -PuiTests=<klasse>` bzw. `gradlew build` ohne UI-Anteil; voller Lauf `gradlew build uiTest` einmal vor dem Review (parallel dazu) und einmal nach den Fixes; `uiTestScreen` einmal vor der manuellen Prüfung.
- Git: `$git = (Get-ChildItem "$env:LOCALAPPDATA\GitHubDesktop\app-*\resources\app\git\cmd\git.exe" | Select-Object -Last 1).FullName`; nur committen, nicht pushen.

## Für deine Prüfung (vom Plan selbst entschieden)

1. **Netztests werden nur getaggt, nicht ersetzt** (`@Tag("Online")`, eigener Task `onlineTest`). Ersatz durch Fakes kommt in Plan 2, weil der Code dort ohnehin nach GeoHelper wandert – Fakes für `OpenElevationService` jetzt wären Wegwerfarbeit.
2. **`NoSuiteTest` bleibt unangetastet.** Mit ausgeschlossener Suite-Engine läuft `test` jede Klasse genau einmal; die Suite bleibt nur für NetBeans. Warum TestSRTM/TestElevationProvider in der Suite scheitern (vermutlich der Singleton `SRTMDataStore`), klärt Plan 2, der diesen Code ersetzt.
3. **`PAN_TO_CURRENTLOCATION_ON_START` ist im Test-Knoten aus** – sonst ruft jeder UI-Test beim Start einen IP-Dienst auf. Die Kacheln der Karte lädt die WebView in UI-Tests weiterhin aus dem Netz (wie bei GeoTagger); kein Test hängt von ihnen ab.
4. **Test-Zugriff auf den Controller:** `GPXEditorManager` bekommt eine paketsichtbare Methode `GPXEditor getController()` statt Reflection.
5. **UI-Tests starten GPXEditor pro Test neu** wie GeoTagger. Die Singletons (`TrackMap`, `AssignElevation` …) überleben das; die zwei Gerüst-Tests in Task 3 prüfen genau das. Scheitert der Neustart im selben JVM, wird auf „einmal pro Klasse“ (`@BeforeAll`) umgestellt und als Ruling im Ledger vermerkt.
6. **Kleinere Mitnahmen:** `MapLayerUsage` nutzt künftig den übergebenen Store statt `INSTANCE` (Zeilen 411, 461–472); der Rest der Zufallsfunde (Cluster vertauscht usw.) gehört in Plan 4.

## Review Focus

1. Bestehende Einstellungen des Nutzers werden nach dem Update gelesen (Fenstergröße, Recent Files, Tabellenspalten, Map-Layer, API-Keys) – Knoten und Schlüssel unverändert.
2. Export/Import/Clear im PreferenceEditor arbeiten auf demselben Knoten wie vorher (und in Tests auf dem Test-Knoten).
3. `gradlew build` geht ohne Netz durch – kein Test ohne `Online`-Tag öffnet eine Verbindung (Ausnahme: Kacheln in UI-Tests, siehe oben).
4. Ein UI-Test, der außerhalb von Gradle (NetBeans) gestartet wird, löscht nie die echten Einstellungen (Assumption auf den Test-Knoten).
5. Enum-Einstellungen, die bisher per `toString()` gespeichert wurden, werden weiter gelesen (alle betroffenen Enums haben `toString() == name()` oder wurden schon per `name()` gespeichert – Test in Task 1).

---

### Task 1: `GPXEditorPreferences` auf `ITypedPreference` + `NodePreferencesStore`

**Files:**
- Modify: `src/main/java/tf/gpx/edit/helper/GPXEditorPreferences.java` (ganzes Enum)
- Modify: `src/main/java/tf/gpx/edit/main/GPXEditor.java:424,443-444,540-545,828`
- Modify: `src/main/java/tf/gpx/edit/main/PreferenceEditor.java:747,990,1063,1081`
- Modify: `src/main/java/tf/gpx/edit/leafletmap/MapLayerUsage.java:411,461-472`
- Modify: `src/main/java/tf/gpx/edit/viewer/TrackMap.java:688`
- Modify: `build.gradle` (Test-Tasks: `systemProperty 'gpxeditor.preferences', 'tf/gpx/edit/test'`)
- Test: `src/test/java/tf/gpx/edit/helper/TestGPXEditorPreferences.java` (neu)

**Interfaces:**
- Produces: `public enum GPXEditorPreferences implements ITypedPreference` ohne `INSTANCE`; `public static NodePreferencesStore store()`; `public static RecentFiles getRecentFiles()` (unverändert); Konstanten `MAPLAYER_PREFIX` usw. unverändert. Knotenwahl in `private static Preferences preferencesNode()`: System-Property `gpxeditor.preferences` gesetzt und nicht leer → `Preferences.userRoot().node(<wert>)`, sonst `Preferences.userNodeForPackage(GPXEditorManager.class)`.

- [ ] **Step 1: Failing test schreiben** – `TestGPXEditorPreferences`:
  - `storeUsesTestNode`: `assertEquals("/tf/gpx/edit/test", GPXEditorPreferences.store().node().absolutePath())`.
  - `enumIsStoredByName`: `GPXEditorPreferences.HEIGHT_LOOKUP_MODE.put(ElevationProviderOptions.LookUpMode.SRTM_LAST)`; danach `assertEquals("SRTM_LAST", GPXEditorPreferences.store().get("heightLookUpMode", ""))` und `assertEquals(LookUpMode.SRTM_LAST, HEIGHT_LOOKUP_MODE.getAsType())`.
  - `oldValuesStillReadable`: für jede Konstante mit Enum-Klasse den Default per `store().put(key, <enumWert>.toString())` schreiben und per `getAsType()` zurücklesen – muss den Enum-Wert liefern (pinnt Review Focus 5).
  - `invalidValueFallsBackToDefault`: `store().put("searchRadius", "abc")` → `SEARCH_RADIUS.getAsType()` == 5000.
  - `@AfterEach`: `GPXEditorPreferences.store().clear()`.
- [ ] **Step 2: RED** – `gradlew build` → Kompilierfehler (`store()` existiert nicht). Erwartet: FAIL.
- [ ] **Step 3: Umbauen** nach dem Muster `GeoTagger/src/main/java/tf/geotagger/main/GeoTaggerPreferences.java:43-167`: `STORE = new NodePreferencesStore(preferencesNode())`, `RECENT_FILES = new RecentFiles(STORE, 10)`, die vier `ITypedPreference`-Methoden; eigene `get/put/clear/remove/export/import` und `getAsString/getAsType/put/getDefaultAsType` entfallen (Default-Methoden von `ITypedPreference`). Alle `GPXEditorPreferences.INSTANCE` → `GPXEditorPreferences.store()`; `MapLayerUsage` nutzt den übergebenen `store`. `build.gradle`: `tasks.withType(Test).configureEach { systemProperty 'gpxeditor.preferences', 'tf/gpx/edit/test' }`.
- [ ] **Step 4: GREEN** – `gradlew build` → alle Tests grün, `compileJava compileTestJava --rerun` ohne Warnung. In der Registry existiert danach `HKCU\Software\JavaSoft\Prefs\tf\gpx\edit\test`.
- [ ] **Step 5: Commit** – `Preferences on JavaHelper's NodePreferencesStore and ITypedPreference, own node for tests`

### Task 2: Test-Hygiene – kein Netz, kein Doppellauf

**Files:**
- Modify: `build.gradle:313-323` (Task `test`, neuer Task `onlineTest`, Kopfkommentar „Main tasks“ und „Known warnings“)
- Modify (nur `@Tag("Online")`): Klassen `TestOpenElevationService`, `TestMapboxGeocodingService`, `TestMapboxMatchingService`, `TestPublicIPAddress`, `TestDrawPanorama`; Methoden `TestSRTM.testDownloadSRTM1`, `TestSRTM.testDownloadSRTM3`, `TestElevationProvider.testAvailable/testUnavailable/testMixedList/testPseudoLargeNumber/testLargeNumber`
- Modify: `src/test/java/tf/gpx/edit/testsuites/NonUITests.java` (zusätzlich `@ExcludeTags` `Online`, `UI`; Javadoc korrigieren)
- Modify: `README.md` (Abschnitt Tests: `test`, `onlineTest`, `uiTest`, `uiTestScreen`)

**Interfaces:**
- Produces: Tags `Online` und `UI` (für Task 3). `test`: ohne `--tests` → `excludeTags 'UI', 'Online'`, `excludeEngines 'junit-platform-suite'` (Logik `testsFiltered` aus `GeoTagger/build.gradle:234,251-258`). `onlineTest`: `includeTags 'Online'`, `mustRunAfter 'test'`, Beschreibung „needs the internet and the API keys in the test preferences node“. `-PofflineCheck` setzt für `test` die vier Proxy-Properties auf `127.0.0.1:9` (Gegenprobe „kein Netz“, bleibt dauerhaft verfügbar).

- [ ] **Step 1: Ausgangslage messen (RED als Messung)** – `gradlew test --rerun` und in `build/test-results/test` zählen: `TestLineItem` erscheint mit doppelter Testzahl, `TestPublicIPAddress` ist dabei. Zahlen ins Ledger.
- [ ] **Step 2: Tags und Gradle-Konfiguration** wie oben.
- [ ] **Step 3: GREEN** – `gradlew build`: in den Ergebnis-XMLs keine Klasse/Methode mit Tag `Online`, `TestLineItem` mit einfacher Testzahl, keine `TEST-tf.gpx.edit.testsuites.NonUITests.xml`. Gegenprobe Netz: `test` zusätzlich einmal mit `-Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=9 -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=9` (per `systemProperty` nur für diesen Lauf über `-PofflineCheck`) – jeder Netzzugriff schlägt dann fehl; der Lauf muss grün sein. Laufzeit von `test` vorher/nachher ins Ledger.
- [ ] **Step 4: Commit** – `Tests: online tests tagged and excluded from build, the suite no longer runs everything twice`

### Task 3: UI-Test-Gerüst

**Files:**
- Modify: `build.gradle` (Plugin `org.gradle.test-retry` 1.6.4; `testImplementation 'org.testfx:testfx-junit5:4.0.18'` + hamcrest wie GeoTagger; Konfiguration `monocle`; Tasks `uiTest`, `uiTestScreen` – 1:1 nach `GeoTagger/build.gradle:235-327`, Property-Namen `gpxeditor.*`, `headless.geometry` `1920x1200-32`)
- Modify: `src/main/java/tf/gpx/edit/main/GPXEditorManager.java` (paketsichtbar `GPXEditor getController()`)
- Create: `src/test/java/tf/gpx/edit/main/UiTestSupport.java`
- Create: `src/test/java/tf/gpx/edit/main/GPXEditorStartUiTest.java`
- Create: `src/test/java/tf/gpx/edit/testsuites/UITests.java` (Suite, `@IncludeTags("UI")`)

**Interfaces:**
- Consumes: `GPXEditorPreferences.store()` aus Task 1; Tags aus Task 2.
- Produces (für Plan 3 und 7): `final class UiTestSupport` mit
  - `static void preparePreferences()` – `Assumptions.assumeTrue(System.getProperty("gpxeditor.preferences","").startsWith("tf/gpx/edit/test"))`, `store().clear()`, `PAN_TO_CURRENTLOCATION_ON_START.put(false)`; Worker-Knoten per statischem Block wie `GeoTagger/.../UiTestSupport.java:56-62` (`gpxeditor.preferences.perWorker`).
  - `static GPXEditorManager start(Stage stage)` – offene Fremdfenster schließen, `new GPXEditorManager().start(stage)`, `stage.setAlwaysOnTop(true)`.
  - `static GPXEditor waitUntilStarted(GPXEditorManager manager) throws TimeoutException` – wartet bis 30 s auf `manager.getController() != null` und eine Szene, danach `WaitForAsyncUtils.waitForFxEvents()`.

- [ ] **Step 1: Failing tests** – `GPXEditorStartUiTest` (`@Tag("UI")`, `@ExtendWith(ApplicationExtension.class)`, `@Start` ruft `preparePreferences()` + `start(stage)`, `@Stop` ruft `manager.stop()`):
  - `windowShowsTitle`: nach `waitUntilStarted` → `assertEquals("GPX Editor", stage.getTitle())`.
  - `loadedFileAppearsInFileList`: `testbasicediting.gpx` aus `src/test/resources` in ein `@TempDir` kopieren, `robot.interact(() -> controller.parseAndAddFiles(List.of(copy)))`, dann `waitForFxEvents`; die Wurzel der Dateiliste (`#gpxFileListXML`, `TreeTableView`) hat genau ein Kind, dessen Name `testbasicediting.gpx` enthält.
- [ ] **Step 2: RED** – `gradlew build uiTest -PuiTests=tf.gpx.edit.main.GPXEditorStartUiTest` → FAIL (`UiTestSupport`/`getController` fehlen).
- [ ] **Step 3: Gerüst bauen** wie oben; zweiter Test im selben JVM prüft den Neustart (Ruling 5).
- [ ] **Step 4: GREEN** – derselbe Aufruf grün; zusätzlich einmal `gradlew uiTestScreen -PuiTests=tf.gpx.edit.main.GPXEditorStartUiTest` („Hände weg, ~1 min“) grün. Laufzeiten ins Ledger.
- [ ] **Step 5: Commit** – `UI test scaffold: TestFX, uiTest without screen (Monocle), uiTestScreen`

### Task 4: Abschluss

- [ ] **Step 1:** Voller Lauf `gradlew build uiTest` im Hintergrund **gleichzeitig** mit einem frischen Reviewer (opus, nur lesend) über `git diff <start>..HEAD`; Brief: Spec + dieser Plan, Review Focus 1–5.
- [ ] **Step 2:** Critical/Important nach Wirkung auf den Nutzer neu bewerten und RED→GREEN beheben; Minors sammeln.
- [ ] **Step 3:** Voller Lauf erneut; danach einmal `gradlew uiTestScreen`.
- [ ] **Step 4:** Spec-Tabelle „Pläne“: Plan 1 → erledigt (Datum, Commits); README/`build.gradle`-Kopf aktuell. Commit.
- [ ] **Step 5: Manuelle Prüfung durch den Nutzer** (Liste in der Übergabe):
  1. GPXEditor über `build\install\GPXEditor\bin\GPXEditor.bat` starten → Fenstergröße/-position wie zuletzt, File → Recent Files zeigt die bisherigen Dateien.
  2. Spaltenbreiten/-reihenfolge in Datei- und Waypoint-Liste wie vorher; Karte startet mit der zuletzt gewählten Basiskarte und deren Overlays.
  3. Preferences öffnen → Werte (z. B. SRTM-Pfad, API-Keys, Höhen-Modus) wie vorher; einen Wert ändern, speichern, neu starten → bleibt.
  4. Preferences → Export in eine Datei, Wert ändern, Import → alter Wert zurück.
  5. Regedit: `HKCU\Software\JavaSoft\Prefs\tf\gpx\edit\main` unverändert neben dem neuen `...\tf\gpx\edit\test`.
