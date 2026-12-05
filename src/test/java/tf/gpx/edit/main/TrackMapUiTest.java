/*
 * Copyright (c) 2014ff Thomas Feuster
 * All rights reserved.
 * 
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * 1. Redistributions of source code must retain the above copyright
 *    notice, this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright
 *    notice, this list of conditions and the following disclaimer in the
 *    documentation and/or other materials provided with the distribution.
 * 3. The name of the author may not be used to endorse or promote products
 *    derived from this software without specific prior written permission.
 * 
 * THIS SOFTWARE IS PROVIDED BY THE AUTHOR ``AS IS'' AND ANY EXPRESS OR
 * IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES
 * OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY DIRECT, INDIRECT,
 * INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 * NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
 * DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
 * THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF
 * THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package tf.gpx.edit.main;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.web.WebView;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.framework.junit5.Stop;
import org.testfx.util.WaitForAsyncUtils;
import tf.geo.map.Js;
import static tf.gpx.edit.main.MapTestSupport.countLayers;
import static tf.gpx.edit.main.MapTestSupport.fx;
import static tf.gpx.edit.main.MapTestSupport.js;
import static tf.gpx.edit.main.MapTestSupport.jsInt;
import static tf.gpx.edit.main.MapTestSupport.jsString;
import static tf.gpx.edit.main.MapTestSupport.groupOpen;
import static tf.gpx.edit.main.MapTestSupport.layerInput;
import static tf.gpx.edit.main.MapTestSupport.treeNames;
import static tf.gpx.edit.main.MapTestSupport.loadGpx;
import static tf.gpx.edit.main.MapTestSupport.polylines;
import static tf.gpx.edit.main.MapTestSupport.show;
import static tf.gpx.edit.main.MapTestSupport.waitFor;
import static tf.gpx.edit.main.MapTestSupport.webView;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.leafletmap.MapLayer;
import tf.gpx.edit.leafletmap.MapLayerUsage;
import tf.gpx.edit.viewer.TrackMap;

/**
 * Characterization of the map of GPXEditor (plan 3a, task 2, K10): what moving TrackMap onto GeoHelper's LeafletMapView
 * must not change. All tests were green with the map base of GPXEditor before the move.
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class TrackMapUiTest {
    // lines of the test file
    private static final int SEGMENT_POINTS = 30;
    private static final int LONG_SEGMENT_POINTS = 200;
    private static final int ROUTE_POINTS = 5;

    private GPXEditorManager manager;

    @TempDir
    Path folder;

    @Start
    public void start(final Stage stage) {
        UiTestSupport.preparePreferences();
        manager = UiTestSupport.start(stage);
    }

    @Stop
    public void stop() {
        UiTestSupport.reset(manager);
    }

    // generated test data around 47.0 / 11.0: track 1 with two segments (lon 11.00 and 11.01), track 2 with one long
    // segment, a route south of them and two file waypoints
    private static String testGpx() {
        final StringBuilder gpx = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
                  <wpt lat="47.005" lon="10.995"><name>W1</name></wpt>
                  <wpt lat="47.015" lon="11.03"><name>W2</name></wpt>
                  <rte><name>R</name>
                """);
        for (int i = 0; i < ROUTE_POINTS; i++) {
            gpx.append(point("rtept", 46.99, 11.0 + i * 0.005));
        }
        gpx.append("  </rte>\n  <trk><name>T1</name>\n    <trkseg>\n");
        for (int i = 0; i < SEGMENT_POINTS; i++) {
            gpx.append(point("trkpt", 47.0 + i * 0.001, 11.0));
        }
        gpx.append("    </trkseg>\n    <trkseg>\n");
        for (int i = 0; i < SEGMENT_POINTS; i++) {
            gpx.append(point("trkpt", 47.0 + i * 0.001, 11.01));
        }
        gpx.append("    </trkseg>\n  </trk>\n  <trk><name>T2</name>\n    <trkseg>\n");
        for (int i = 0; i < LONG_SEGMENT_POINTS; i++) {
            gpx.append(point("trkpt", 47.02, 11.02 + i * 0.0005));
        }
        gpx.append("    </trkseg>\n  </trk>\n</gpx>\n");
        return gpx.toString();
    }

    private static String point(final String tag, final double lat, final double lon) {
        return String.format(Locale.US, "      <%s lat=\"%.6f\" lon=\"%.6f\"/>%n", tag, lat, lon);
    }

    private GPXFile loadTestFile(final FxRobot robot, final GPXEditor controller) throws IOException {
        return loadGpx(robot, controller, folder, "trackmap-test.gpx", testGpx());
    }

    /**
     * Base layers and overlays of the map come from the preferences; the current base layer is the one on the map.
     */
    @Test
    public void layersFromPreferences() throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);

        final String baseNames = MapLayerUsage.getInstance().getEnabledSortedBaselayer().stream()
                .map(MapLayer::getName).collect(Collectors.joining("|"));
        final String overlayNames = MapLayerUsage.getInstance().getEnabledSortedOverlays().stream()
                .map(MapLayer::getName).collect(Collectors.joining("|"));
        Assertions.assertEquals(baseNames, jsString("Object.keys(baseMaps).join('|')"));
        Assertions.assertEquals(overlayNames, jsString("Object.keys(overlayMaps).join('|')"));

        final String current = fx(() -> TrackMap.getInstance().getCurrentBaselayer());
        final MapLayer currentLayer = MapLayerUsage.getInstance().getEnabledSortedBaselayer().stream()
                .filter(layer -> layer.getKey().equals(current)).findFirst().orElseThrow();
        Assertions.assertEquals(Boolean.TRUE, js("myMap.hasLayer(baseMaps['" + currentLayer.getName() + "'])"));
    }

    /**
     * An overlay switched on for a base layer is stored for it.
     */
    @Test
    public void overlaysPerBaselayerRoundTrip() throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        final List<MapLayer> bases = MapLayerUsage.getInstance().getEnabledSortedBaselayer();
        final List<MapLayer> overlays = MapLayerUsage.getInstance().getEnabledSortedOverlays();
        Assertions.assertTrue(bases.size() > 1, "needs two base layers");
        Assertions.assertFalse(overlays.isEmpty(), "needs an overlay");
        final MapLayer base = bases.get(0);
        final MapLayer other = bases.get(1);
        final String overlay = overlays.get(overlays.size() - 1).getName();

        js("setCurrentBaselayer(" + Js.string(base.getName()) + ");");
        // as the user does it: the checkbox of the overlay in the layer control
        js("myMap.removeLayer(overlayMaps[" + Js.string(overlay) + "]);");
        js(layerInput("overlayMaps", overlay) + ".click();");
        Assertions.assertEquals(Boolean.TRUE, js("myMap.hasLayer(overlayMaps[" + Js.string(overlay) + "])"), "overlay switched on");
        Assertions.assertEquals(Boolean.TRUE, fx(() -> TrackMap.getInstance().getOverlaysForBaselayer(base).get(overlay)));

        // TFE, 20261205: LayerControl.js (no longer the older .min.js) switches the overlays with the base layer (plan 3c, point 7)
        js("setCurrentBaselayer(" + Js.string(other.getName()) + ");");
        Assertions.assertEquals(other.getName(), jsString("getCurrentBaselayer()"), "base layer switched");
        Assertions.assertEquals(Boolean.FALSE, js("myMap.hasLayer(overlayMaps[" + Js.string(overlay) + "])"), "overlay of the other base layer");
        Assertions.assertEquals(Boolean.FALSE, fx(() -> TrackMap.getInstance().getOverlaysForBaselayer(other).get(overlay)));
        Assertions.assertEquals(Boolean.TRUE, fx(() -> TrackMap.getInstance().getOverlaysForBaselayer(base).get(overlay)));

        js("setCurrentBaselayer(" + Js.string(base.getName()) + ");");
        Assertions.assertEquals(base.getName(), jsString("getCurrentBaselayer()"));
        Assertions.assertEquals(Boolean.TRUE, js("myMap.hasLayer(overlayMaps[" + Js.string(overlay) + "])"), "overlay back with its base layer");

        // leave the map as the other tests expect it
        js(layerInput("overlayMaps", overlay) + ".click();");
        Assertions.assertEquals(Boolean.FALSE, js("myMap.hasLayer(overlayMaps[" + Js.string(overlay) + "])"));
    }

    // true if every overlay checkbox of the layer control shows whether its overlay is on the map
    private static boolean overlayCheckboxesMatchMap() {
        return Boolean.TRUE.equals(js("Object.keys(overlayMaps).every(function(name) {"
                + " var input = Array.from(document.querySelectorAll('.leaflet-control-layers input')).filter(function(i) {"
                + " return i.layerId === L.Util.stamp(overlayMaps[name]); })[0];"
                + " return input.checked === myMap.hasLayer(overlayMaps[name]); })"));
    }

    /**
     * Switching the base layer by clicking its radio button (final review of plan 3c): the overlay checkboxes follow the
     * overlays of the new base layer, and the next click doesn't store overlays for the wrong base layer.
     */
    @Test
    public void clickedBaselayerSwitchKeepsOverlaysPerBaselayer() throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        final List<MapLayer> bases = MapLayerUsage.getInstance().getEnabledSortedBaselayer();
        final MapLayer base = bases.get(0);
        final MapLayer other = bases.get(1);
        final String overlay = MapLayerUsage.getInstance().getEnabledSortedOverlays().get(0).getName();
        final String overlayOnMap = "myMap.hasLayer(overlayMaps[" + Js.string(overlay) + "])";

        js("setCurrentBaselayer(" + Js.string(base.getName()) + ");");
        js(layerInput("overlayMaps", overlay) + ".click();");
        Assertions.assertEquals(Boolean.TRUE, js(overlayOnMap), "overlay switched on");

        js(layerInput("baseMaps", other.getName()) + ".click();");
        waitFor("checkboxes after switching to " + other.getName(), TrackMapUiTest::overlayCheckboxesMatchMap);
        Assertions.assertEquals(Boolean.FALSE, js(overlayOnMap));

        js(layerInput("baseMaps", base.getName()) + ".click();");
        waitFor("checkboxes after switching back", TrackMapUiTest::overlayCheckboxesMatchMap);
        Assertions.assertEquals(Boolean.TRUE, js(overlayOnMap), "back with its base layer");
        Assertions.assertEquals(Boolean.FALSE, fx(() -> TrackMap.getInstance().getOverlaysForBaselayer(other).get(overlay)),
                "not stored for the other base layer");

        // leave the map as the other tests expect it
        js(layerInput("overlayMaps", overlay) + ".click();");
        Assertions.assertEquals(Boolean.FALSE, js(overlayOnMap));
    }

    /**
     * TrackMap switches the base layer by its key - the map shows it and gives the key back (plan 3c).
     */
    @Test
    public void currentBaselayerByKey() throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        final List<MapLayer> bases = MapLayerUsage.getInstance().getEnabledSortedBaselayer();
        Assertions.assertTrue(bases.size() > 1, "needs two base layers");
        for (MapLayer layer : List.of(bases.get(1), bases.get(0))) {
            fx(() -> {
                TrackMap.getInstance().setCurrentBaselayer(layer.getKey());
                return null;
            });
            Assertions.assertEquals(Boolean.TRUE, js("myMap.hasLayer(baseMaps[" + Js.string(layer.getName()) + "])"), layer.getName());
            Assertions.assertEquals(Boolean.TRUE, js(layerInput("baseMaps", layer.getName()) + ".checked"), layer.getName());
            Assertions.assertEquals(layer.getKey(), fx(() -> TrackMap.getInstance().getCurrentBaselayer()));
        }
    }

    /**
     * The stale minified LayerControl is gone, the map loads LayerControl.js (plan 3c, point 7).
     */
    @Test
    public void minifiedLayerControlGone() {
        Assertions.assertNull(TrackMap.class.getResource("/leaflet/LayerControl.min.js"));
        Assertions.assertNotNull(TrackMap.class.getResource("/leaflet/LayerControl.js"));
    }

    /**
     * The layer control has a radio button per base layer and a checkbox per overlay.
     */
    @Test
    public void layerControlEntries() throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        Assertions.assertEquals(MapLayerUsage.getInstance().getEnabledSortedBaselayer().size(),
                jsInt("document.querySelectorAll('.leaflet-control-layers input[type=radio]').length"));
        Assertions.assertEquals(MapLayerUsage.getInstance().getEnabledSortedOverlays().size(),
                jsInt("document.querySelectorAll('.leaflet-control-layers input[type=checkbox]').length"));

        // TFE, 20261205: the groups of the layers are in the tree (plan 3c)
        final List<String> names = treeNames();
        final List<MapLayer> all = new java.util.ArrayList<>(MapLayerUsage.getInstance().getEnabledSortedBaselayer());
        all.addAll(MapLayerUsage.getInstance().getEnabledSortedOverlays());
        Assertions.assertTrue(all.stream().anyMatch(layer -> !layer.getGroup().isEmpty()), "catalog layers have groups");
        for (MapLayer layer : all) {
            Assertions.assertTrue(names.contains(layer.getName()), layer.getName() + " in " + names);
            if (!layer.getGroup().isEmpty()) {
                Assertions.assertTrue(names.contains(layer.getGroup()), layer.getGroup() + " in " + names);
            }
        }
    }

    /**
     * A base layer in another group than the first one: the map shows it, its radio button is set and its group is open
     * (plan 3c).
     */
    @Test
    public void storedBaselayerInGroupIsShown() throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        final List<MapLayer> bases = MapLayerUsage.getInstance().getEnabledSortedBaselayer();
        final MapLayer first = bases.get(0);
        final MapLayer other = bases.stream()
                .filter(layer -> !layer.getGroup().isEmpty() && !layer.getGroup().equals(first.getGroup()))
                .findFirst().orElseThrow();

        fx(() -> {
            TrackMap.getInstance().setCurrentBaselayer(other.getKey());
            return null;
        });
        Assertions.assertEquals(Boolean.TRUE, js("myMap.hasLayer(baseMaps[" + Js.string(other.getName()) + "])"));
        Assertions.assertEquals(Boolean.TRUE, js(layerInput("baseMaps", other.getName()) + ".checked"));
        Assertions.assertTrue(groupOpen(other.getGroup()), other.getGroup() + " open");

        // leave the map as the other tests expect it
        fx(() -> {
            TrackMap.getInstance().setCurrentBaselayer(first.getKey());
            return null;
        });
    }

    /**
     * Zoom below the layer control top right, scale bottom left, coordinates of mouse and center first top left.
     */
    @Test
    public void controlsInPlace() throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        Assertions.assertEquals(1, jsInt("document.querySelectorAll('.leaflet-top.leaflet-right .leaflet-control-zoom').length"));
        Assertions.assertEquals(Boolean.TRUE, js("(function() { var c = Array.from(document.querySelector('.leaflet-top.leaflet-right').children);"
                + " return c.indexOf(document.querySelector('.leaflet-control-layers')) < c.indexOf(document.querySelector('.leaflet-control-zoom')); })()"),
                "layer control above the zoom");
        Assertions.assertEquals(1, jsInt("document.querySelectorAll('.leaflet-bottom.leaflet-left .leaflet-control-scale').length"));

        js("myMap.fire('mousemove', {latlng: L.latLng(47.123456, 11.654321)});");
        js("myMap.setView([46.5, 10.5], 12, {animate: false});");
        final String first = jsString("document.querySelector('.leaflet-top.leaflet-left').children[0].textContent");
        final String firstTwo = first + "\n" + jsString("document.querySelector('.leaflet-top.leaflet-left').children[1].textContent");
        Assertions.assertTrue(first.contains("Mouse: 47.12346 | 11.65432"), first);
        Assertions.assertTrue(firstTwo.matches("(?s).*Center: 46\\.50000 \\| 10\\.50000.*"), firstTwo);
    }

    /**
     * Tracks, route and file waypoints of a file are on the map - start and end marker per line, the route editable.
     */
    @Test
    public void trackRouteAndWaypointsShown(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadTestFile(robot, controller);
        show(robot, controller, file);

        waitFor("lines on the map", () -> polylines() == 4);
        // start + end per line + the two file waypoints - without the markers of the editable route (Leaflet.Editable)
        Assertions.assertEquals(4 * 2 + 2, countLayers("l instanceof L.Marker && !l.editor"));
        Assertions.assertEquals(ROUTE_POINTS + ROUTE_POINTS - 1, countLayers("l instanceof L.Marker && l.editor"));
        Assertions.assertEquals(1, countLayers("l instanceof L.Polyline && l.editEnabled && l.editEnabled()"));
        Assertions.assertEquals(0, countLayers("(l instanceof L.Polyline && !l.getLatLngs().every(function(p) { return myMap.getBounds().contains(p); }))"
                + " || (l instanceof L.Marker && !myMap.getBounds().contains(l.getLatLng()))"), "everything is in view");
    }

    /**
     * Not all points of a long line are drawn - first and last always.
     */
    @Test
    public void trackIsThinned(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadTestFile(robot, controller);
        // the preferences are cleared before each test
        GPXEditorPreferences.MAX_WAYPOINTS_TO_SHOW.put(50);
        show(robot, controller, file.getGPXTracks().get(1).getGPXTrackSegments().get(0));

        waitFor("line on the map", () -> polylines() == 1);
        final String line = "(function() { var r; myMap.eachLayer(function(l) { if (l instanceof L.Polyline && !(l instanceof L.Polygon)) { r = l; } }); return r; })()";
        Assertions.assertEquals(51, jsInt(line + ".getLatLngs().length"));
        Assertions.assertEquals("11.02", jsString(line + ".getLatLngs()[0].lng.toFixed(2)"));
        Assertions.assertEquals("11.1195", jsString(line + ".getLatLngs()[50].lng.toFixed(4)"));
    }

    /**
     * Selected track points get a circle each - and lose it again.
     */
    @Test
    public void selectionIsShown(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadTestFile(robot, controller);
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 4);
        final List<GPXWaypoint> points = file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints().subList(0, 2);

        robot.interact(() -> TrackMap.getInstance().setSelectedGPXWaypoints(points, false, false, false));
        Assertions.assertEquals(2, countLayers("l instanceof L.CircleMarker"));

        robot.interact(() -> TrackMap.getInstance().clearSelectedGPXWaypoints());
        Assertions.assertEquals(0, countLayers("l instanceof L.CircleMarker"));
    }

    // x / y of a new MouseEvent are scene coordinates - delivered to the WebView they become local ones; screen
    // coordinates as well, the former map base of GPXEditor used them
    private static void fireMouse(final javafx.event.EventType<MouseEvent> type, final Point2D local, final boolean ctrl) {
        final WebView view = webView();
        final Point2D scene = view.localToScene(local);
        final Point2D screen = view.localToScreen(local);
        final MouseEvent event = new MouseEvent(type, scene.getX(), scene.getY(), screen.getX(), screen.getY(), MouseButton.PRIMARY, 1,
                false, ctrl, false, false, true, false, false, false, false, false, null);
        Event.fireEvent(view, event);
    }

    private static Point2D pointOf(final double lat, final double lon) {
        final String[] point = jsString("var p = myMap.latLngToContainerPoint(L.latLng(" + lat + ", " + lon + ")); p.x + ',' + p.y").split(",");
        return new Point2D(Double.parseDouble(point[0]), Double.parseDouble(point[1]));
    }

    private static void drag(final FxRobot robot, final Point2D from, final Point2D to, final boolean ctrl) {
        robot.interact(() -> {
            fireMouse(MouseEvent.MOUSE_PRESSED, from, ctrl);
            fireMouse(MouseEvent.MOUSE_DRAGGED, from, ctrl);
            fireMouse(MouseEvent.MOUSE_DRAGGED, to, ctrl);
            fireMouse(MouseEvent.MOUSE_RELEASED, to, ctrl);
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    /**
     * Ctrl + drag selects the points in the rectangle - without ctrl nothing is selected.
     */
    @Test
    public void ctrlDragSelectsWaypoints(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadTestFile(robot, controller);
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 4);

        // around the first segment (lon 11.00) only
        final double north = 47.0005 + SEGMENT_POINTS * 0.001;
        drag(robot, pointOf(north, 10.9985), pointOf(46.9995, 11.0015), false);
        Assertions.assertEquals(0, countLayers("l instanceof L.CircleMarker"));

        // without ctrl the map has moved - the rectangle is where the segment is now
        final Point2D upperLeft = pointOf(north, 10.9985);
        final Point2D lowerRight = pointOf(46.9995, 11.0015);
        Assertions.assertTrue(lowerRight.getX() - upperLeft.getX() >= 3 && lowerRight.getY() - upperLeft.getY() >= 3,
                "rectangle " + upperLeft + " - " + lowerRight);
        drag(robot, upperLeft, lowerRight, true);
        waitFor("selected points", () -> countLayers("l instanceof L.CircleMarker") == SEGMENT_POINTS);

        robot.interact(() -> TrackMap.getInstance().clearSelectedGPXWaypoints());
    }

    /**
     * Dragging the marker of a file waypoint moves the waypoint.
     */
    @Test
    public void markerDragMovesWaypoint(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadTestFile(robot, controller);
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 4);

        // TFE, 20261202: markers are GeoHelper's - found in geoMarkers, the drag reported as GeoHelper does (plan 3b, point 9)
        final String marker = jsString("Object.keys(geoMarkers).filter(function(k) { var m = geoMarkers[k];"
                + " return m instanceof L.Marker && myMap.hasLayer(m) && m.getLatLng().lat === 47.005 && m.getLatLng().lng === 10.995; })[0]");
        js("jscallback.markerMoved('" + marker + "', 47.5, 11.5);");
        WaitForAsyncUtils.waitForFxEvents();

        final GPXWaypoint waypoint = file.getGPXWaypoints().get(0);
        Assertions.assertEquals(47.5, waypoint.getLatitude(), 1e-9);
        Assertions.assertEquals(11.5, waypoint.getLongitude(), 1e-9);
    }

    /**
     * Moving the map updates its center in TrackMap.
     */
    @Test
    public void mapViewChangedUpdatesCenter() throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        js("myMap.setView([46.5, 10.5], 12, {animate: false});");
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(46.5, TrackMap.getInstance().getMapCenter().getLatitude(), 1e-3);
        Assertions.assertEquals(10.5, TrackMap.getInstance().getMapCenter().getLongitude(), 1e-3);
    }

    /**
     * The scripts of all extensions of the map are loaded.
     */
    @Test
    public void scriptsOfAllFeaturesLoaded() throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        for (String name : List.of("initRouting", "playbackGeoJSON", "addAndShowPictureIcons", "setSunrise", "toggleTimezonesButton",
                "centerButton", "searchControl", "setChartsPaneButtonState", "setHeatMapButtonState", "makeEditable",
                "getLatLngForRect", "getKnownOverlayNames", "geoIcon")) {
            Assertions.assertNotEquals("undefined", jsString("typeof " + name), name);
        }
    }

    /**
     * The context menu of the map has the same entries.
     */
    @Test
    public void contextMenuItems(final FxRobot robot) throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        final Point2D center = new Point2D(webView().getWidth() / 2, webView().getHeight() / 2);
        robot.interact(() -> {
            final Point2D scene = webView().localToScene(center);
            final Point2D screen = webView().localToScreen(center);
            Event.fireEvent(webView(), new MouseEvent(MouseEvent.MOUSE_PRESSED, scene.getX(), scene.getY(), screen.getX(), screen.getY(),
                    MouseButton.SECONDARY, 1, false, false, false, false, false, false, true, false, false, false, null));
        });
        WaitForAsyncUtils.waitForFxEvents();

        final ContextMenu menu = Window.getWindows().stream().filter(ContextMenu.class::isInstance).map(ContextMenu.class::cast)
                .filter(ContextMenu::isShowing).findFirst().orElseThrow(() -> new AssertionError("no context menu"));
        try {
            final List<String> texts = menu.getItems().stream().skip(1)
                    .map(item -> item instanceof SeparatorMenuItem ? "---" : item.getText()).toList();
            Assertions.assertEquals(List.of("Edit Waypoint", "Add Waypoint", "Add Route", "---", "Search...", "Goto Coordinate",
                    "What is here?", "Show Horizon", "Show Sunrise/Sunset"), texts);
            // the first entry shows the coordinate (with elevation) - nothing found without SRTM data
            Assertions.assertFalse(menu.getItems().get(0).getText().isEmpty());
            Assertions.assertEquals(List.of(false, false, false), menu.getItems().subList(1, 4).stream().map(MenuItem::isVisible).toList(),
                    "nothing to edit without a file");
        } finally {
            robot.interact(menu::hide);
        }
    }
}
