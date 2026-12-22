# GPXEditor – Umstellung auf die GeoTagger-Bibliotheken, Backlog, Wiki

Lebende Spec dieser Runde (begonnen 29.11.2026). Jeder Plan ergänzt hier seine Entscheidungen mit Datum.
Arbeitsbranch `NoRestForTheWicked`, keine Feature-Branches; Pushes, Releases und Versionen macht der Nutzer.

## Ziel

1. Gemeinsamen Code von GPXEditor und GeoTagger zentralisieren: Karte und Geodienste in GeoHelper, ExifTool-Zugriff in
   ExifToolHelper, Einstellungen über JavaHelpers `NodePreferencesStore` + `ITypedPreference`.
2. Backlog aus der Obsidian-Liste des Nutzers abarbeiten.
3. Hilfe-Wiki auf den heutigen Stand bringen, mit Screenshots der neuen Karte.

## Regeln

- **Abgrenzung (Entscheidung 29.11.2026, R1):** zentral ist, was beide Apps nutzen. Was nur GPXEditor braucht, bleibt in
  GPXEditor – Map-Matching, Mapbox-Vorwärtssuche, `TimeZoneProvider` (GeoTagger ermittelt bewusst keine Zeitzone aus
  Koordinaten), Routing, Playback, Charts, Heatmap, 3D-Viewer, Panorama.
- **Versionen (29.11.2026, R2):** GeoHelper wird als 1.1 weiterentwickelt (vom Nutzer angelegt), GeoTagger ebenfalls 1.1.
  ExifToolHelper bleibt 1.0, solange dort nichts geändert werden muss – seit Plan 2b (30.11.2026) ebenfalls 1.1.
- Qualität: Lizenzkopf in jeder .java-Datei, vollständiges Javadoc, keine Compiler-Warnungen (auch in Tests), TDD mit RED
  zuerst, Tests ohne Netz, ohne echte Fremdprogramme und ohne die echten Einstellungen des Nutzers.
- UI-Sprache bleibt Englisch.

## Entscheidungen

| Nr | Datum | Entscheidung |
|----|-------|--------------|
| F1 | 29.11.2026 | Karte: GeoHelpers `LeafletMapView` wird die gemeinsame Basis (Leaflet-Aufbau, Layer mit Overlays und Layer-Typ, Marker inkl. eigener Icons, Tracklinien, Ctrl-Rechteckauswahl, JS↔Java-Rückrufe) mit Erweiterungspunkten (Skripte/Styles nachladen, zusammensetzbares Callback-Objekt). `TrackMap` erbt davon und behält das GPXEditor-Eigene. Vorher Charakterisierungstests für `TrackMap`. |
| F2 | 29.11.2026 | Höhe/SRTM: GPXEditors SRTM-Lesecode entfällt zugunsten von GeoHelpers `SrtmTile`/`SrtmElevationProvider` (einstellbarer Cache, lesender Rasterzugriff für den 3D-Viewer). Die Kombination „SRTM zuerst, dann openrouteservice“ inkl. 1000er-Blöcken und Pause wandert als eigener Provider nach GeoHelper und ersetzt auch GeoTaggers `AltitudeServiceFactory`-Logik. GPXEditor interpoliert danach bilinear statt mit seinem Abstandsmittel. |
| F3 | 29.11.2026, angepasst 30.11.2026 | Mapbox Reverse: Adresse, Postleitzahl und District stehen in GeoHelpers `PlaceDetails` **neben** `Place` (nicht in `Place`, weil GeoTagger Orte mit `equals` vergleicht – sonst böte die Ortswahl Doppelte an); `ReverseGeocoder.details(...)`, Mapbox füllt sie. `LatLonInfoViewer` nutzt GeoHelpers Reverse-Geocoder (damit auch GeoNames). Vorwärtssuche und Matching bleiben in GPXEditor. |
| F4 | 29.11.2026 | ExifTool-Pfad als neue Einstellung, beim ersten Start über PATH bzw. den winget-Ordner gesucht (wie GeoTagger). |
| F5 | 29.11.2026 | Netztests: in Plan 1 mit Tag `Online` aus `build` ausgeschlossen; in Plan 2 durch Offline-Tests mit Fakes ersetzt bzw. entfernt, wo GeoHelper den Code übernimmt. |
| F6 | 29.11.2026 | UI-Test-Infrastruktur (TestFX, Monocle, `uiTest`/`uiTestScreen`, test-retry) in Plan 1, nach dem Vorbild von GeoTagger. |
| H1 | 29.11.2026 | Höhe (Plan 2a): GPXEditors `IElevationProvider` bleibt als Fassade über GeoHelpers `ElevationLookup`; SRTM-Lesen, Download und openrouteservice kommen aus GeoHelper. Interpolation `srtmInterpolation` (Nearest/Bilinear) ersetzt „SRTM data average“ – alter Wert wird übernommen (NEAREST_ONLY → Nearest, AVERAGE_NEIGHBOURS → Bilinear), sonst Bilinear. Download-Format-Default bleibt SRTM3. Reine SRTM-Abfragen (Panorama, 3D-Viewer, Zuordnen) merken sich fehlende Kacheln je Abfrage-Objekt; die Karte baut ihren Provider pro Klick mit den aktuellen Einstellungen. Bild-JSONs und `ImageStore` nutzen GeoHelpers Kachelnamen. Download-Ergebnis steht im Dialog. |
| T1 | 29.11.2026 | Test-Einstellungen (Plan 1): `test`, `uiTest`, `uiTestScreen` nutzen den Knoten `tf/gpx/edit/test` (uiTest je Worker darunter), `onlineTest` den Knoten `tf/gpx/edit/online`, den kein Test löscht – dort trägt man API-Keys und SRTM-Pfad für die Online-Tests ein. Tests löschen Einstellungen nur, wenn der Store wirklich an `tf/gpx/edit/test` gebunden ist. |
| F7 | 29.11.2026 | Track invertieren: Zeiten spiegeln, t' = Start + Ende − t je invertiertem Element; Dauer bleibt positiv und gleich lang. |
| M1 | 30.11.2026 | Dienstauswahl zentral (Plan 2b): `PlaceService` (GeoNames/Mapbox, `toString()` = Label) und `ReverseGeocoders.create(...)` liegen in GeoHelper; GeoTagger liest nur noch seine Einstellungen und bildet den Cache-Schlüssel. `ExifToolLocator` liegt in ExifToolHelper 1.1 (vom Nutzer angelegt) – damit gilt R2 „ExifToolHelper bleibt 1.0“ nicht mehr. |
| M2 | 30.11.2026 | GPXEditor-Einstellungen für „What is here?“: `placeService` (Default Mapbox), `geoNamesUsername`, `placeLanguage` (leer = Sprache des Dienstes); kein zweites Mapbox-Feld – der „MapBox API key“ (`matchingApiKey`) gilt für Matching und Ortsinfo. In den Preferences unter „MapBox API key:“. |
| M3 | 30.11.2026 | Info-Fenster: Zeilen Address, Postcode, Locality, City (neu), District, Region, Country, leere entfallen; Locality = GeoHelpers `sublocation`; Address nur, wenn Mapbox eine Adresse oder Straße findet. Mapbox wird ohne Typ-Filter gefragt (abseits von Adressen Ort/Region/Land). Nichts gefunden ⇒ „No place known at this position“; Fehler (Key fehlt, Netz, HTTP, ungültige Koordinate) ⇒ Zeile „Error:“. Die Abfrage läuft weiter im FX-Thread, mit den Timeouts von `JdkHttpTransport`. |
| M4 | 30.11.2026 | Mapbox-Vorwärtssuche bleibt in GPXEditor (R1) mit Offline-Test ihres Parsers; Rückwärts-Teil und `ReverseGeocodingResult` gelöscht. |
| M5 | 30.11.2026 | ExifTool in GPXEditor (F4): Einstellung `exifToolPath`, beim Start still im PATH gesucht, solange leer; Preferences-Feld „ExifTool:“ mit „Check“ (Version). Der feste GeoSetter-Pfad entfällt. |
| M6 | 30.11.2026 | MakeImageJSON über ExifToolHelper statt im4java: gleiche Aufrufparameter und gleiches JSON-Format, aber Dateinamen UTF-8 statt cp1252, JSON-Strings maskiert, Dateien UTF-8, Pfad als letztes Feld der ExifTool-Ausgabe (`;` im Pfad), Exit-Code 1 bei Fehlern, ExifTool-Timeout 4 h. Einzelne kaputte Bilder (Fehlerzeilen von ExifTool) brechen nicht ab, sie stehen im Log. |
| K1 | 30.11.2026 | Karte in drei Plänen: 3a Charakterisierungstests + `TrackMap` auf GeoHelpers Basis (Seite, Layer inkl. Overlays, Callback, Ctrl-Auswahl, Koordinaten, NPE), 3b Marker und Tracklinien von `TrackMap` auf GeoHelpers ID-API, 3c Layer-Gruppen. 3b/3c werden erst nach der Umsetzung des Vorgängers geschrieben. |
| K2 | 30.11.2026 | Startzeit: Der Nutzer soll so schnell wie möglich arbeiten können. TrackMap lädt seine Skripte im Hook `onMapCreated()` weiter teils zurückgestellt (`Platform.runLater`); Startzeit (Hauptfenster bedienbar, Karte fertig) wird vor und nach dem Umbau gemessen (Median aus 5 Starts): Fenster nicht später, Karte höchstens 10 % langsamer. |
| K3 | 30.11.2026 | `MapCallback` erweiterbar, `TrackMapCallback extends MapCallback` – die `jscallback.*`-Aufrufe in GPXEditors JS bleiben; GeoHelper setzt `console` = Callback. |
| K4 | 30.11.2026 | GeoHelpers `MapLayer` bekommt Typ (Basis/Overlay) und zIndex, `MapConfig` Overlays, Zoom-Control-Position und `MapFeature`s; alte Konstruktoren bleiben (GeoTagger unverändert). GPXEditors veränderbares `MapLayer` mit Einstellungen bleibt und liefert `toGeoLayer()`. Soll GeoTagger später weitere Karten anbieten, fehlt nur dessen Auswahl/Speichern; GPXEditors `MapLayerUsage` könnte dann nach GeoHelper, braucht dort aber JavaHelper oder eine Speicher-Schnittstelle. |
| K5 | 30.11.2026 | Layer-Katalog zentral: alle Standard-Layer (16 Basis, 7 Overlays) als Konstanten in GeoHelper, GPXEditors Konstanten daraus gebaut (Keys gleich). In GeoTagger verfügbar, angezeigt wird dort weiter `withoutApiKey()`. |
| K6 | 30.11.2026 | Doppeltes entfällt in GPXEditor: Leaflet (inkl. Altversionen), color-markers, markercluster, QuadKey, `getLatLngForPoint`/`getPointForLatLng`, Ctrl-Drag-JS, MousePosition/MapCenterCoord. Koordinatenanzeige über GeoHelpers `MapFeature.COORDINATES` (gleiches Format); der Kasten sitzt wie bisher in GPXEditor ganz oben links über allen anderen Controls der Ecke – in GeoHelper, also auch in GeoTagger (dort bisher unter dem Zoom-Control; Nutzerwunsch 02.12.2026). `MapFeature` ist der Weg, weitere Erweiterungen später zentral anzubieten (z. B. Ruler, Gitternetz, Sonnenauf/-untergang, Zeitzonen – in sich geschlossen); an GPXEditors Datenmodell gebundene (Routen bearbeiten, Bilder, Playback, Charts/Heatmap, Routing) bleiben in GPXEditor. |
| K7 | 30.11.2026 | Ctrl-Rechteckauswahl nur noch in GeoHelper; `TrackMap` nutzt `MapListener.areaSelected`, Rechtecke unter 3 px gelten als Klick. |
| K8 | 30.11.2026 | Schließen vor dem Laden der Karte: die geladenen Layer-Einstellungen bleiben gespeichert (Fehler ist beim Nutzer bisher nie aufgetreten, nur in Tests). |
| K9 | 30.11.2026 | GeoHelper: ein zweites `displayMap` setzt `ready` zurück, Aufrufe warten auf die neue Seite. |
| K10 | 30.11.2026 | Charakterisierungstests für `TrackMap` vor dem Umbau (Layer, Overlays je Basis-Layer, Controls, Track/Route/Wegpunkte, Ausdünnung, Auswahl, Ctrl-Rechteck, Marker ziehen, Kartenausschnitt, geladene Skripte, Kontextmenü); Bilder, Heatmap, Playback, Routing und Suche nur „Skript geladen“. |
| K11 | 30.11.2026 | Tests ohne Netz auch für Kacheln: Systemproperty `tf.geo.map.offlineTiles` (GeoHelper) ersetzt die Kachel-URL durch eine leere Kachel; gesetzt in den Testtasks aller drei Repos, nicht in `onlineTest` (GPXEditor) und `wikiScreenshots` (GeoTagger). |
| K12 (F10) | 30.11.2026 | Layer-Gruppen (Plan 3c): Leaflet.Control.Layers.Tree als Ressource in GeoHelper (Teil des Quellcodes wie alle Erweiterungen, kein Nachladen), aktiv sobald ein Layer eine Gruppe hat; Gruppenfeld in GeoHelpers `MapLayer` und GPXEditors `MapLayer` (Präferenz-String, Spalte „Group“); die Gruppen stehen im Katalog – damit bekommt auch GeoTagger den Baum. `setCurrentBaselayer` in `LayerControl.js` wählt nach Namen statt nach Index. Erweiterungen, die beide Apps nutzen, liegen in GeoHelper, nur von GPXEditor genutzte in GPXEditor. |
| K13 | 02.12.2026 | Zoom-Control kommt in GeoHelper nach Layer-Control und Maßstab: in derselben Ecke liegen die Zoom-Knöpfe unter der Layer-Auswahl wie bisher in GPXEditor; in GeoTagger (Zoom oben links, Layer oben rechts) ändert sich nichts. |
| K14 | 02.12.2026 | `zIndex` steht im Layer-Code, wirkt aber nicht: Leaflets Layer-Control nummeriert alle Layer selbst (`autoZIndex`) in der Reihenfolge der Auswahl – Overlays liegen über den Basis-Layern in Listenreihenfolge, wie bisher (Bahnlinien als letzter Eintrag oben). Kein `autoZIndex: false`, weil eigene Overlays ohne zIndex dann mit dem Basis-Layer gleichauf lägen. |
| K15 | 02.12.2026 | GPXEditor übernimmt GeoHelpers „in der Welt bleiben“ (`worldCopyJump`, Rücksprung nach −180…180 beim weiten Herauszoomen/Schieben) – wie GeoTagger. Folge: über den 180. Längengrad hinaus schieben springt zurück. Vom Nutzer bestätigt 02.12.2026: bleibt so, nicht abschaltbar. |
| K16 | 02.12.2026 | Ctrl + linke Maustaste gehört auf der ganzen Karte der Rechteckauswahl (GeoHelper) – auch über Leaflet-Controls; kein GPXEditor-Skript nutzt Ctrl-Klicks. |
| K17 | 02.12.2026 | Startzeit-Messung ohne IP-Standortabfrage (`-mapCenter`): die Abfrage läuft synchron vor dem Fenster und misst sonst Netz und Rate-Limit mit; Vergleich alt/neu auf demselben Rechnerstand, warm gegen warm. |
| K18 | 02.12.2026 | Neue Datei/neuer Eintrag räumt nur ab, was `TrackMap` selbst gezeigt hat (Marker, Kreise, Namensschilder, Linien, Routen-Bearbeitung); Ruler-Messung, Sonnenauf/-untergang-Linien und Bild-Icons bleiben stehen (Plan 3b, Punkt 8). Vom Nutzer so gewünscht, wenn Ruler- und Bilder-Knopf zu ihrem Zustand passen – Prüfpunkt der manuellen Prüfung. |
| K19 | 02.12.2026 | `MapHelper.js`, `EditRoutes.js`, `Routing.js` werden unminifiziert geladen, ihre `.min.js` sind gelöscht; `build.gradle` packt diese drei als Ausnahme von „nur `.min.*`“ ein. Bedingung des Nutzers „nur, wenn es die Ladezeit nicht beeinflusst“ gemessen: Lesen + Ausführen aller drei 8,7 ms (`.js`) gegen 9,7 ms (`.min.js`), Startzeit unverändert. Wird die Ladezeit doch spürbar: neu minifizieren, Ausnahme zurücknehmen. |
| K20 | 02.12.2026 | GeoHelper zeigt Namensschilder und Linien-Tooltips als Text, nicht als HTML (Review Plan 3b): „Hütte <Nord>“ erscheint wörtlich, Markup in GPX-Namen wird nicht ausgeführt. Vorher setzte GPXEditor sie als HTML. |
| K21 | 02.12.2026 | Eine erneut gezeigte Linie mit gleicher Linienzahl wird an Ort und Stelle geändert (bleibt unter den Auswahl-Kreisen, die sonst nach Klick/Ziehen nicht mehr greifbar wären); ein Klick auf einen Kreis ohne Bewegung meldet nichts – die Datei gilt danach nicht mehr als geändert (älter als 3b). |
| K22 | 02.12.2026 | `MapMarker.selected()` bleibt (GeoTagger nutzt es – Plan 3b, Punkt 4 lag hier falsch); `ColorMarker` und mit ihm `IMarker` entfallen, `MarkerManager.getSpecialMarker` liefert `MarkerIcon`. |
| K23 | 04.12.2026 | openrouteservice über `api.heigit.org`: `api.openrouteservice.org` ist seit 24.11.2026 abgeschaltet (410 ohne CORS-Kopf – im WebView „Request has been terminated … Origin is not allowed“, Routing blieb bei „Routing...“; Fund der manuellen Prüfung 3b, nicht durch 3b verursacht). Routing: `defaultHost` in GPXEditors `ors-js-client(.min).js` → `https://api.heigit.org/openrouteservice`; Höhe: GeoHelpers `OpenRouteServiceElevationProvider` → `api.heigit.org/openelevationservice/v0/point|line` (gilt auch für GeoTagger). Der API-Key bleibt gültig. |
| K24 | 05.12.2026 | Layer-Gruppen (Plan 3c): Katalog-Gruppen Streets/Topo/Satellite/Sport (Basis-Layer), Terrain/Trails (Overlays), Railways ohne Gruppe; Baum nur, wenn ein Layer eine Gruppe hat und mehr als ein Layer da ist; Gruppen zugeklappt, die des aktiven Basis-Layers offen; vom Nutzer geöffnete oder geschlossene Gruppen bleiben so bei Layer-Wechseln (GeoHelper `LayersTreeState.js`, nach der manuellen Prüfung 05.12.2026). Gruppen editierbar nur in GPXEditor (Spalte „Group“, wirkt wie alle Map-Layer-Änderungen nach Neustart); GeoTagger nutzt die Katalog-Gruppen fest. Kein „namedToggle“ (Layer-Symbol bleibt). |
| K25 | 05.12.2026 | Der Baum meldet in `baselayerchange`/`overlayadd` den Index als `name` – `LayerControl.js` ordnet über `e.layer` zu; Namen erscheinen als Text (GeoHelper maskiert, `Js.html`). GeoHelpers `Js` ist öffentlich (JS-/HTML-Literale für die Skripte der Apps). |
| K26 | 05.12.2026 | `LayerControl.js` unminifiziert, `LayerControl.min.js` gelöscht (Ausnahme in `build.gradle` wie K19) – Bedingung des Nutzers „nur ohne längere Ladezeit“ gemessen: Lesen + Ausführen 2,3 ms (`.js`) wie `.min.js`, Startzeit unverändert. Damit gilt der Fund aus 3a als erledigt: Overlays wechseln mit dem Basis-Layer. Review-Fix: beim Klick auf einen Basis-Layer aktualisiert die Auswahl danach ihre Overlay-Häkchen (sonst speicherte der nächste Klick Overlays beim falschen Basis-Layer). |
| K27 | 05.12.2026 | Gruppe der Map-Layer in einem eigenen Präferenz-Schlüssel `maplayer-<key>-group`; der Präferenz-String des Layers bleibt bei 9 Feldern. Korrigiert nach der manuellen Prüfung 05.12.2026: zuerst war die Gruppe das 10. Feld – die alte Version (parallel gestartet) liest nur genau 9 Felder und hat die eigenen Layer des Nutzers leer als „New baselayer“ zurückgeschrieben (aus einem alten Export wiederhergestellt). Strings mit 10 Feldern liest GPXEditor weiter (`split(…, -1)`, ohne `strip()`); fehlt der Schlüssel, bleibt die Gruppe aus String oder Katalog. Regel: das Format bestehender Präferenzen nie ändern, neue Werte in eigene Schlüssel. |
| K28 | 05.12.2026 | `TrackMap.setCurrentBaselayer`/`getCurrentBaselayer` nach Namen; ist der Layer schon auf der Karte (z. B. der erste beim Start), schaltet `LayerControl.js` dessen gespeicherte Overlays selbst. |
| K29 | 10.12.2026 | Katalog (GeoHelper, beide Apps): „Hill Shading“ von Waymarked Trails (`hillshading.waymarkedtrails.org/srtm/{z}/{x}/{-y}.png`, transparente PNGs, TMS, bis Zoom 16) statt Deckkraft-Feld in `MapLayer`; „Hike & Bike Map“, „MTB Map“ und „Contour Lines“ entfallen (Dienste tot, keine freie transparente Höhenlinien-Quelle – Höhenlinien zeigen OpenTopoMap und TopPlusOpen); CyclOSM neu in GeoHelpers Katalog („Sport“, ohne Key; GPXEditor nimmt es nicht in die Vorgabe, der Nutzer hat es als eigenen Layer). `MapLayer.replacementUrl()` kennt abgelöste URLs (wmflabs-Hillshading, ArcGIS `World_Shaded_Relief`); GPXEditor ersetzt sie beim Lesen der Katalog-Layer, eigene Layer bleiben unberührt. Weitere ArcGIS-Karten aus der alten GPS-Visualizer-Liste prüft der Nutzer selbst. |
| K30 | 10.12.2026 | Layer-Baum merkt sich offene Gruppen: `LeafletMapView.getExpandedGroups()` liest sie aus der Seite, `MapConfig.withExpandedGroups()` öffnet genau diese beim Start (unbekannte Namen ignoriert; leere Menge = alle zu); ohne gespeicherten Wert wie bisher die Gruppe des gezeigten Basis-Layers. Gespeichert als `[ a ::: b ]` (`ExpandedGroups`) im neuen Schlüssel `mapExpandedGroups` (Regel K27) – GPXEditor beim Speichern der Präferenzen (nur wenn die Karte geladen ist), GeoTagger in `MapPane.dispose()` beim Beenden. GPXEditors `LayerControl.js` ruft `expandSelected()` nur ohne gespeicherten Wert. |
| K31 | 10.12.2026 | Overpass-Suche (GPXEditor, Kontextmenü „Search…“): Instanz als Präferenz `overpassUrl`, Vorgabe `https://overpass.openstreetmap.fr/api/interpreter` – am 10.12.2026 antworteten `overpass-api.de` (Zeitüberschreitung, Java-User-Agent gesperrt), `overpass.private.coffee` und `overpass.kumi.systems` (HTML „runtime error: open64“) nicht brauchbar, `maps.mail.ru` nach 13 s. `OverpassSearch`: Formular-Kodierung, User-Agent `GPXEditor (+https://github.com/ThomasDaheim/GPXEditor)` (keine Laufzeit-Version vorhanden), 30 s Timeout, Abfrage im Hintergrund; HTTP-Fehler, `remark`-Fehler und HTML-Fehlerseiten zeigt GPXEditor als Meldung mit der URL. Leeres Feld in den Präferenzen = Vorgabe. |
| K32 | 10.12.2026 | Online-Prüfung der Dienste: GeoHelper `gradlew onlineTest` (Tag `online`, nicht Teil von `build`) lädt je Katalog-Layer eine Kachel (Key-Layer müssen 401/403 antworten) und prüft die SRTM-Quellen per HEAD; GPXEditors bestehender `onlineTest` prüft die Overpass-Vorgabe. Bei Bedarf von Hand starten, z. B. vor einem Release. |
| K33 | 14.12.2026 | Aus der manuellen Prüfung von 3d: Hill Shading deckte zu stark – GeoHelpers `MapLayer` hat eine Deckkraft (`opacity`, Vorgabe 1, Katalog-Hill-Shading fest 0,5; Entscheidung des Nutzers: fest im Katalog, keine Spalte); GPXEditor übernimmt sie für Katalog-Layer, ohne sie zu speichern (Layer-Strings bleiben bei 9 Feldern, K27). Overpass-Meldung statt „null“: „server … can't be reached“, „didn't answer within 30 s“, „… is not a valid URL“, mit Hinweis auf die Einstellung; erwartbare Netzfehler ohne Stacktrace im Log. Labels in den Präferenzen nach dem Menüpunkt: „'Search...' radius (m)“, „'Search...' server (Overpass)“, „'Show coordinate' web search“ (bisher „Search URL“ – die Websuche von „Show coordinate“, nicht Overpass); Schlüssel unverändert. GeoTagger merkt sich den gezeigten Basis-Layer im neuen Schlüssel `mapBaseLayer` (GeoHelper `getBaseLayer()`/`showBaseLayer()`; unbekannter Name ändert nichts). |
| K34 | 22.12.2026 | Aus der zweiten manuellen Prüfung von 3d: (1) Hill Shading war mit K33 lückenhaft und verschoben. Ursache: Leaflets Option `opacity` macht den ganzen Layer durchscheinend, und die JavaFX-WebView zeichnet ihn dann nur teilweise und versetzt (nachgestellt: Deckkraft 1 richtig, 0,5 am Layer falsch, 0,5 je Kachel richtig). GeoHelper gibt die Deckkraft deshalb jeder Kachel (Klasse `geoOpacity50` und CSS-Regel). (2) Overpass: `overpass.openstreetmap.fr` antwortete nicht mehr; kein öffentlicher Server ist verlässlich. Leere Präferenz `overpassUrl` (neue Vorgabe) = GPXEditor fragt nacheinander: für Punkte in Europa zuerst `ovp.dresel.systems` (nur Europa-Daten, laut OSM-Wiki frei nutzbar), dann `lz4.overpass-api.de`, `overpass-api.de`, `overpass.private.coffee`; je 10 s, Verbindungsaufbau 5 s. Ein eigener Server wird allein gefragt; die gespeicherte alte Vorgabe (.fr) zählt als leer. Offen: Java nimmt IPv4, `lz4` ist dort überlastet und antwortet über IPv6 sofort – `java.net.preferIPv6Addresses=system` würde helfen, gilt aber für alle Verbindungen der App. |

Noch offen (bis zu den jeweiligen Plänen): F8 Gegenprobe openelevation-Bug (Neustart, Download-Format), F9 Undo-Umfang
(Vorschlag: alle Aktionen ohne Undo inkl. Merge Files, ohne Schließen; ein Schritt je betroffener Datei), F11 LocusMap (Beispieldateien, Attributliste),
F12 Wiki (Bilder im Wiki-Repo, Backslash-Seite → „File-tree“, Sidebar, Seite „Installation“, Online-Hilfe über
`java.awt.Desktop`).

## Pläne

| Plan | Inhalt | Status |
|------|--------|--------|
| [1 Fundament](../plans/2026-11-29-plan-1-fundament.md) | Einstellungen auf `NodePreferencesStore`/`ITypedPreference` mit eigenem Test-Knoten, Netztests getaggt, kein doppelter Testlauf, UI-Test-Gerüst | erledigt 29.11.2026 (6c44e68..c754fbb, inkl. Fix Preferences-Import), manuell geprüft |
| [2a Höhe zentral](../plans/2026-11-29-plan-2a-hoehe-zentral.md) | SRTM, openrouteservice und ihre Kombination aus GeoHelper 1.1 (auch für GeoTagger), Download/Rescan, openelevation-Bug, „nur fehlende Höhen“ | erledigt 29.11.2026 (GeoHelper ..8372c66, GeoTagger ..a264870, GPXEditor ..e5d0dd7), manuell geprüft; dabei behoben: abgeleitete Werte (Slope, ±dH, Min/Max-Höhe) nach Höhen-/Positionsänderung, „Show SRTM data“ ohne Fenster, Höhenprofil nach dem Zuweisen (alle älter als Plan 2a) |
| [2b Mapbox & ExifTool](../plans/2026-11-29-plan-2b-mapbox-exiftool.md) | „What is here?“ über GeoHelpers Reverse-Geocoder (Mapbox/GeoNames, `PlaceDetails` mit Adresse/Postleitzahl/District), Dienstauswahl nach GeoHelper, `ExifToolLocator` nach ExifToolHelper 1.1, MakeImageJSON auf ExifToolHelper | erledigt 30.11.2026 (GeoHelper ..ccdba9d, ExifToolHelper ..7461f4a, GeoTagger ..4ce1520, GPXEditor ..ed970c8 + Review-Fix ExifTool-Pfad mit Anführungszeichen), Entscheidungen M1–M6; manuell geprüft – MakeImageJSON prüft der Nutzer einmal am Ende der Runde |
| [3a Karte: Basis](../plans/2026-11-30-plan-3a-karte-basis.md) | Charakterisierungstests, Startzeit-Messung, GeoHelper erweiterbar (Hook, Callback, Overlays, `MapFeature`, Katalog, Kacheln ohne Netz), `TrackMap` erbt von GeoHelpers `LeafletMapView`, NPE beim Schließen | geschrieben 30.11.2026, geprüft 02.12.2026 (Koordinatenkasten zuoberst links, K6), umgesetzt 02.12.2026 (K13–K17), manuell geprüft 02.12.2026 |
| [3b Karte: Marker & Tracks](../plans/2026-12-02-plan-3b-karte-marker-tracks.md) | Fund des Nutzers 02.12.2026 (älter als 3a): ein verschobener Trackpunkt-Marker zeichnet die Tracklinie nicht neu – erst nach Speichern oder erneuter Auswahl (`TrackMap.moveGPXWaypoint` setzt nur den Tooltip; vermutete Ursache: `addTrack` rundet auf 6 Nachkommastellen, `startDragMarker` vergleicht Koordinaten exakt). Skizze: GeoHelper zeigt Marker mit eigenen PNG-Icons und Tooltip, Tracklinien mit Linienstil (Farbe, Breite, Deckkraft, Linecap), klickbar/editierbar über IDs; `TrackMap` stellt von globalen JS-Variablen (`marker17`, `track3`) auf IDs um; `addPNGIcon` & Co. aus `TrackMap` entfallen | geschrieben 02.12.2026, geprüft 02.12.2026 (Punkte 8–10, K18/K19), umgesetzt 02.12.2026 (K18–K22), manuell geprüft 04.12.2026 (dabei K23, Routing gegengeprüft) |
| [3c Karte: Layer-Gruppen](../plans/2026-12-04-plan-3c-karte-layer-gruppen.md) | Gruppenfeld in GeoHelpers `MapLayer` mit Katalog-Gruppen, Baum (Leaflet.Control.Layers.Tree 1.2.0) in GeoHelper für beide Apps, GPXEditor: Gruppe in eigenem Präferenz-Schlüssel (K27) und Spalte „Group“, `LayerControl.js` nach Namen/Layer-Objekt und unminifiziert (K12) | geschrieben 04.12.2026, geprüft 05.12.2026 (Punkt 2 editierbar nur in GPXEditor, Punkt 7 nur ohne längere Ladezeit), umgesetzt 05.12.2026 (GeoHelper ..a273d19, GPXEditor ..3d42326 + Review-Fix, GeoTagger unverändert; K24–K28); Startzeit unverändert (Fenster 4837 ms neu gegen 4974/4937 ms alt, Karte 5631 gegen 5788/5726 ms); manuelle Prüfung 05.12.2026 abgebrochen: Präferenz-Inkompatibilität mit der alten Version und zugeklappte Gruppen behoben (K27, K24); manuelle Prüfung 10.12.2026 bestanden (alle 8 Punkte), drei Wünsche s. Befunde |
| [3d Karte: Dienste & Baum-Zustand](../plans/2026-12-10-plan-3d-karte-dienste-baumzustand.md) | Tote Kachel-Dienste ersetzen oder entfernen, abgelöste URLs in gespeicherten Layern ersetzen, Online-Prüfung aller Katalog-URLs, Overpass-Suche mit erreichbarer Instanz und Fehlermeldung, Layer-Baum merkt sich offene Gruppen (beide Apps) | geschrieben 10.12.2026, umgesetzt 10.12.2026 (GeoHelper ..8697336, GPXEditor ..c64848d, GeoTagger ..c390e46; K29–K32); Startzeit unverändert (Fenster 5562 ms neu gegen 5579 ms alt, Karte 6501 gegen 6508 ms); Review-Fixes: ersetzte URL bringt Zoomstufen und Attribution des Katalog-Layers mit (`MapLayer.replacement()`, sonst Hill Shading ab Zoom 17 leer), Overpass-Antwort ohne JSON (200 mit Wartungsseite) als Meldung, `remark` nur der Antwort selbst; offene Minors: ein `HttpClient` je Suche ohne Redirects (http→https zeigt „HTTP 301“), Gruppennamen mit `:::` öffnen falsch, gleichnamige Gruppen in beiden Bäumen teilen den Zustand, Test für K27 ohne eigenen Layer; manuelle Prüfung 14.12.2026: 1, 2, 3 (nur Neustart), 5 bestanden; daraus geändert (K33): Hill Shading halb deckend, Overpass-Meldung lesbar, Labels der Suche, GeoTagger merkt sich den Basis-Layer – zweite Prüfung 22.12.2026: 2, 3 (nur Neustart), 5, 6 bestanden, 1 (Relief lückenhaft) und 4 (Overpass-Server tot) geändert (K34) – erneute Prüfung von 1 und 4 offen |
| 4 Bugs & Invertieren | Zufallsfunde (Cluster-Werte vertauscht, „nur fehlende Höhen“ verdreht, doppelte Breite), Zeiten beim Invertieren | offen |
| 5 Undo vervollständigen | | offen |
| 6 LocusMap-Attribute | | offen |
| 7 Wiki | wikiScreenshots, Seiten abgleichen, Backslash-Seite umbenennen | offen |

Ergebnis Plan 3a (02.12.2026, GeoHelper ..e0013a3, GeoTagger ..8bb5be2, GPXEditor ..e5ec4ec): Startzeit gemessen mit
`tools/measure-startup.ps1` (je 5 Starts, Kacheln aus dem Netz, fester Kartenmittelpunkt) – warm verglichen „window“
4628 ms statt 4781 ms (−3 %), „map“ 5402 ms statt 5747 ms (−6 %); Ziel K2 erfüllt.

Ergebnis Plan 3b (02.12.2026, GeoHelper ..d5619ea, GeoTagger unverändert ..8bb5be2, GPXEditor ..a331da2): Marker und
Linien von `TrackMap` über GeoHelpers IDs (`showMarkers` mit eigenen PNG-/Kreis-Icons, `showTrack` mit Linienstil und
Tooltip), `ColorMarker`, `TrackMarker.js` und die globalen JS-Variablen entfallen. **Fund „verschobener Trackpunkt
zeichnet Linie nicht neu“ behoben**, Ursache bestätigt: `addTrack` schrieb die Linienpunkte mit `%f` (6 Nachkommastellen),
`startDragMarker` suchte den Punkt per exaktem Koordinatenvergleich – bei Geräten mit 7+ Stellen fand es ihn nicht.
Jetzt findet GeoHelper den Linienpunkt über seinen Index, und nach dem Loslassen zeichnet `TrackMap` Linie und
Start/End-Marker aus den GPX-Daten neu. Startzeit (K17, Ausgangsstand da84a7a direkt davor gemessen): „window“ 4673 ms
statt 5017 ms, „map“ 5522 ms statt 5916 ms – nicht langsamer, Ziel K2 erfüllt. 5000 Trackpunkte + 500 Wegpunkte bis
„alles auf der Karte“: 1933 ms statt rund 5800 ms (ein `showMarkers` statt 1–3 Skriptaufrufen je Marker).

Manuelle Prüfung Plan 3b (04.12.2026): 1, 3, 4, 6, 10 passen; 9 deckt `MapReinitializeUiTest.iconsAfterNewPage` ab.
Keine Fehler aus 3b: 2 „Edit Waypoint“ gibt es nur über Datei-Wegpunkten, nicht über Trackpunkten (war schon so);
5 der Zoom-Sprung tritt laut Nutzer nur auf, wenn er in der Farbliste mit dem Mausrad rollt und gleich „Save“
klickt – das Rollen landet dann bei der Karte; 8 die Suche verwirft
Antworten der Overpass-Abfrage außer 200/201 stillschweigend (vermutlich vorübergehende Absage); „locationReal is null“
stammt aus Drag & Drop Datei-auf-Datei im Baum; 429 von ipapi.co ist die Standortabfrage beim Start
(`LocationHelper.getLocationFromPublicIP`). Behoben: 7 Routing (K23), vom Nutzer am 04.12.2026 gegengeprüft. Für das
Backlog: Undo für das Ziehen eines Wegpunkts, für „Save LineStyle“ und für das Speichern einer gerouteten Route;
Fehlercode der Overpass-Suche anzeigen (Nutzer: später; erledigt in Plan 3d, K31).
Minors aus dem Review von 3b (Entscheidung des Nutzers 04.12.2026): behoben – Start/End-Marker-Liste wird bei jeder
neuen Anzeige geleert (hielt Wegpunkte geschlossener Dateien), Icons in anderer als der Standardgröße heißen
`<name>@BxH` (GeoHelper kennt Icons nur über den Namen), ausgewählte Kreise bleiben nach einer Stiländerung über der
Linie (GeoHelper `geoSetTrackStyle`); verworfen – Zuordnung Wegpunkt → Linienpunkt statt linearer Suche
(`linePoint()` hat nur zwei Aufrufer, vorzeitige Optimierung).

Offen aus der Prüfung von Plan 2b (30.11.2026, „für später“): Der Goto-Dialog nimmt z. B. „48° 8′ N, 11° 34′ O“ nicht –
`LatLonHelper` kennt für die Länge nur E/W (kein deutsches O). Vorschlag: Koordinaten-Parser generischer machen (O/Ost,
Paar in einem Feld) und nach R1 prüfen, ob er mit GeoTaggers Einfügen von Koordinaten zusammen nach GeoHelper gehört.
MakeImageJSON prüft der Nutzer nur einmal ganz am Ende der Runde.

Nicht umsetzen (nur damit das Backlog vollständig ist): Bilder mit Geokoordinaten per Drag & Drop anzeigen, Android-UI (Gluon).

## Befunde der Bestandsaufnahme (29.11.2026)

- GPXEditors Karte: `TrackMap` (2290 Zeilen, Singleton, erbt von `tf.gpx.edit.leafletmap.LeafletMapView`), 18 JS→Java-Rückrufe
  in `TrackMapCallback`, über 20 JS-Dateien/Plugins, Leaflet 1.8.0 aktiv (1.5.1/1.7.1/1.9.4 liegen als Altlast in den
  Ressourcen). Keine Tests.
- GeoHelpers `LeafletMapView`: `execScript`/`addStyle` privat, `jscallback` fest auf `MapCallback`; gleichnamige
  JS-Funktionen `getLatLngForPoint`/`getPointForLatLng` in `GeoMap.js` und GPXEditors `MapHelper.js`; beide haben eine
  eigene Ctrl-Rechteckauswahl.
- SRTM: `SRTMDataStore` merkt fehlende Kacheln als `EMPTY` und liest sie nie wieder (wahrscheinliche Ursache des
  openelevation-Bugs); `SRTMDownloader` bricht nach der ersten fehlgeschlagenen Kachel ab; „openelevation“ ist
  `OpenElevationService` und ruft openrouteservice auf.
- Zufallsfunde: `PreferenceEditor` speichert Cluster-Anzahl und -Dauer vertauscht (Zeile 1003 f.);
  `GPXAssignElevationWorker` setzt bei „nur fehlende Höhen“ genau die vorhandenen (Zeile 180); `LineStyle.setWidth`
  schreibt die Breite zweimal (Zeile 352 ff.); die Version im About-Dialog steht fest im Code (`GPXEditor.java`,
  `lateInitialize`) neben der in `build.gradle` – seit 29.11.2026 beide 6.0.
- Messung zu F2 (29.11.2026): GPXEditors „Average neighbours“ gegen GeoHelpers „Bilinear“ – auf Alpen-Kacheln im
  Mittel 1,3–2,0 m Unterschied (95 % unter 6,3 m); gegen SRTM1 als Referenz ist Bilinear überall genauer, deutlich auf
  West-Kacheln (N34W085: 3,1 m alt, 1,3 m neu), wo das alte Verfahren schlechter als „Nearest“ ist. Details in
  [Plan 2a](../plans/2026-11-29-plan-2a-hoehe-zentral.md), Entscheidung 3.
- Fund aus Plan 1 (29.11.2026): Wird GPXEditor geschlossen, bevor die Karte geladen ist, wirft `GPXEditor.stop()` eine
  NPE in `TrackMap.getOverlaysForBaselayer` – die Map-Layer-Einstellungen werden dann nicht gespeichert (offen, Plan 3).
  Außerdem lud `TrackMap` (Singleton) bei einer zweiten Initialisierung die Seite neu, übersprang aber wegen
  `isInitialized` das Nachladen der Skripte. Das traf auch Preferences → Import (seit 11.04.2023): leere Karte und NPE
  beim Schließen (Fund des Nutzers 29.11.2026). Behoben 29.11.2026: eine neue Kartenseite bekommt ihre Skripte wieder,
  die JavaFX-Teile (Panes, Maus-Handler, Kontextmenü, Laden der Kommandozeilen-Dateien) laufen nur einmal, Charts- und
  Heatmap-Pane werden wieder eingehängt (`MapReinitializeUiTest`). Die UI-Tests starten GPXEditor weiterhin einmal pro
  Test-JVM. Die NPE beim Schließen vor dem Laden der Karte ist seit Plan 3a behoben (K8, `MapLayerState`).
- Fund aus Plan 3a (02.12.2026): GPXEditor lädt `LayerControl.min.js`, das älter ist als `LayerControl.js` – sein
  `baselayerchange` merkt sich nur den Basis-Layer. Overlays bleiben beim Wechsel des Basis-Layers auf der Karte und
  werden nur je Basis-Layer gespeichert, nicht umgeschaltet (seit wann, ist offen). Die Charakterisierung hält das
  heutige Verhalten fest (`TrackMapUiTest.overlaysPerBaselayerRoundTrip`); ob `.min.js` neu erzeugt wird, entscheidet
  der Nutzer. Erledigt in Plan 3c (05.12.2026, K26): `LayerControl.js` wird geladen, Overlays wechseln mit dem Basis-Layer.
- Offene Minors aus dem Review von Plan 3a: Fehler beim Aufbau der Seite (fehlende Ressource) lassen die Karte still
  „nicht bereit“; ein zweites `displayMap` während des ersten Ladens meldet SEVERE, obwohl die neue Seite lädt;
  `TrackMap.isLoaded` wird bei einer neuen Seite nicht zurückgesetzt (älter als 3a).
- Offene Minors aus dem Review von Plan 3c (05.12.2026): `getOverlayValues`/`setOverlayValues` in `TrackMap` setzen Layer-Namen ohne Maskierung ins Skript (`"` oder `\` im Namen brechen den Start, älter als 3c); Umbenennen des aktiven Basis-Layers in den Preferences speichert beim OK den ersten Layer als aktiven (vorher per Index); `baselayerchange` setzt den Index vor der Prüfung auf -1 (heute nicht auslösbar); `Js.html(null)` wirft NPE; Stilfragen in `TrackMapUiTest`; `treeAfterNewPage` prüft Karte und Radioknopf beim Start nicht.
- Tote Kachel-Dienste (gefunden bei der manuellen Prüfung von 3c, 05.12.2026, älter als 3c): „Hike & Bike Map“ und „Hill Shading“ (`tiles.wmflabs.org` existiert nicht mehr), „Contour Lines“ (`maps.heigit.org/openmapsurfer` antwortet 410 Gone). Erledigt in Plan 3d (10.12.2026, K29, K32); dabei auch die gesperrte Overpass-Instanz der Umgebungssuche ersetzt (K31).
- Wünsche aus der manuellen Prüfung von 3c (10.12.2026): „Hill Shading“ mit der ArcGIS-URL des Nutzers (`World_Shaded_Relief`, deckende JPG-Kacheln) verdeckt den Basis-Layer – braucht Deckkraft/Überblendung, die `MapLayer` heute nicht kennt; Höhenlinien fehlen (Dienst tot, s. o.); der Layer-Baum soll sich geöffnete/geschlossene Gruppen über einen Neustart hinweg merken (beide Apps). Erledigt in Plan 3d (10.12.2026): transparentes Hill Shading ersetzt die ArcGIS-URL (K29), Höhenlinien ohne freie Quelle entfallen (K29), Baum-Zustand K30.
- Tests: 44 Testklassen ohne UI-Tests; jede Klasse läuft in `gradlew test` doppelt (einzeln und über die Suite
  `NonUITests`); sieben Klassen gehen ins Netz; mehrere schreiben in die echten Einstellungen.
