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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TreeTableView;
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
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXMeasurable;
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

    private static WebView webView() {
        return TrackMap.getInstance().getWebView();
    }

    // runs on the JavaFX thread and waits for the result - not to be called on the JavaFX thread
    private static <T> T fx(final java.util.concurrent.Callable<T> call) {
        try {
            return WaitForAsyncUtils.asyncFx(call).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException ex) {
            throw new AssertionError(ex);
        }
    }

    // runs a script in the page of the map on the JavaFX thread
    private static Object js(final String script) {
        return fx(() -> webView().getEngine().executeScript(script));
    }

    private static int jsInt(final String script) {
        return ((Number) js(script)).intValue();
    }

    private static String jsString(final String script) {
        return String.valueOf(js(script));
    }

    private static int countLayers(final String condition) {
        return jsInt("(function() { var n = 0; myMap.eachLayer(function(l) { if (" + condition + ") { n++; } }); return n; })()");
    }

    private static int polylines() {
        return countLayers("l instanceof L.Polyline && !(l instanceof L.Polygon)");
    }

    private GPXFile loadTestFile(final FxRobot robot, final GPXEditor controller) throws IOException {
        final Path gpx = folder.resolve("trackmap-test.gpx");
        Files.writeString(gpx, testGpx());
        robot.interact(() -> controller.parseAndAddFiles(List.of(gpx.toFile())));
        WaitForAsyncUtils.waitForFxEvents();
        final TreeTableView<GPXMeasurable> fileList = robot.lookup("#gpxFileListXML").query();
        return (GPXFile) fileList.getRoot().getChildren().get(0).getValue();
    }

    private static void show(final FxRobot robot, final GPXEditor controller, final GPXMeasurable item) {
        robot.interact(() -> controller.showGPXWaypoints(new ArrayList<>(List.of(item)), true, true));
        // TrackMap draws in a runLater
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void waitFor(final String what, final java.util.concurrent.Callable<Boolean> condition) {
        try {
            WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, condition);
        } catch (TimeoutException ex) {
            Assertions.fail("timeout waiting for " + what);
        }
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

        js("setCurrentBaselayer(0);");
        // as the user does it: the checkbox of the overlay in the layer control
        js("myMap.removeLayer(overlayMaps['" + overlay + "']);");
        js("Array.from(document.querySelectorAll('.leaflet-control-layers label')).filter(function(l) { return l.textContent.trim() === '"
                + overlay + "'; })[0].querySelector('input').click();");
        Assertions.assertEquals(Boolean.TRUE, js("myMap.hasLayer(overlayMaps['" + overlay + "'])"), "overlay switched on");
        Assertions.assertEquals(Boolean.TRUE, fx(() -> TrackMap.getInstance().getOverlaysForBaselayer(base).get(overlay)));

        // today the loaded LayerControl.min.js doesn't switch the overlays with the base layer (unlike LayerControl.js) -
        // the overlay stays on the map, it is stored for the base layer it was switched on for only
        js("setCurrentBaselayer(1);");
        Assertions.assertEquals(1, jsInt("getCurrentBaselayer()"), "base layer switched");
        Assertions.assertEquals(Boolean.TRUE, js("myMap.hasLayer(overlayMaps['" + overlay + "'])"));
        Assertions.assertEquals(Boolean.FALSE, fx(() -> TrackMap.getInstance().getOverlaysForBaselayer(other).get(overlay)));
        Assertions.assertEquals(Boolean.TRUE, fx(() -> TrackMap.getInstance().getOverlaysForBaselayer(base).get(overlay)));

        js("setCurrentBaselayer(0);");
        Assertions.assertEquals(0, jsInt("getCurrentBaselayer()"));
        Assertions.assertEquals(Boolean.TRUE, js("myMap.hasLayer(overlayMaps['" + overlay + "'])"));

        // leave the map as the other tests expect it
        js("myMap.removeLayer(overlayMaps['" + overlay + "']);");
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

        // some properties of window can't be read (e.g. localStorage of a page in a jar)
        final String marker = jsString("Object.keys(window).filter(function(k) { try { var m = window[k];"
                + " return m instanceof L.Marker && myMap.hasLayer(m) && m.getLatLng().lat === 47.005 && m.getLatLng().lng === 10.995;"
                + " } catch (e) { return false; } })[0]");
        js("jscallback.moveMarker('" + marker + "', 47.005, 10.995, 47.5, 11.5);");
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
                "getLatLngForRect", "getKnownOverlayNames", "CustomIcon24")) {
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
