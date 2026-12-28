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
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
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
import tf.gpx.edit.elevation.AssignElevation;
import tf.gpx.edit.elevation.ElevationProviderOptions;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.helper.LatLonElev;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXRoute;
import tf.gpx.edit.items.GPXWaypoint;
import static tf.gpx.edit.main.MapTestSupport.countLayers;
import static tf.gpx.edit.main.MapTestSupport.fx;
import static tf.gpx.edit.main.MapTestSupport.js;
import static tf.gpx.edit.main.MapTestSupport.jsInt;
import static tf.gpx.edit.main.MapTestSupport.jsString;
import static tf.gpx.edit.main.MapTestSupport.loadGpx;
import static tf.gpx.edit.main.MapTestSupport.polylines;
import static tf.gpx.edit.main.MapTestSupport.waitFor;
import static tf.gpx.edit.main.UndoTestSupport.redo;
import static tf.gpx.edit.main.UndoTestSupport.select;
import static tf.gpx.edit.main.UndoTestSupport.undo;
import tf.helper.doundo.DoUndoManager;

/**
 * Drawing, editing and routing a route on the map can be undone (plan 5, task 7). The tests do in the page what
 * Leaflet.Editable does: change the line, then fire its event.
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class RouteUndoUiTest {
    // in the area of the SRTM tile N46W122
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <rte><name>R</name>
                <rtept lat="46.50" lon="-121.90"><name>P0</name></rtept>
                <rtept lat="46.50" lon="-121.89"><name>P1</name></rtept>
                <rtept lat="46.50" lon="-121.88"><name>P2</name></rtept>
                <rtept lat="46.50" lon="-121.87"><name>P3</name></rtept>
              </rte>
              <trk><name>T</name><trkseg>
                <trkpt lat="46.51" lon="-121.90"/><trkpt lat="46.51" lon="-121.89"/><trkpt lat="46.51" lon="-121.88"/>
              </trkseg></trk>
            </gpx>
            """;
    // number of lines that can be edited
    private static final String EDITABLE = "Object.keys(geoTracks).filter(function(id) { return geoTrackLines(id).some("
            + "function(l) { return l.editEnabled && l.editEnabled(); }); }).length";

    private static final String MARKERS = "Object.keys(geoMarkers).length";

    private static int contextMenuClicks = 0;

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

    // file with route R and track T, selected and on the map
    private GPXFile load(final FxRobot robot, final GPXEditor controller) throws IOException {
        return load(robot, controller, GPX);
    }
    private GPXFile load(final FxRobot robot, final GPXEditor controller, final String gpx) throws IOException {
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", gpx);
        select(robot, file);
        waitFor("route and track on the map", () -> polylines() == 2 && jsInt(EDITABLE) == 1);
        return file;
    }

    // JavaScript: id of the line with this name as tooltip
    private static String lineId(final String name) {
        return jsString("Object.keys(geoTracks).filter(function(id) { var l = geoTrackLines(id); return l.length > 0 && l[0].getTooltip()"
                + " && l[0].getTooltip().getContent().textContent === '" + name + "'; })[0]");
    }

    // does something with the line "p" of the page and its points "c", then fires the event
    private static void edit(final FxRobot robot, final String id, final String change, final String event) {
        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript("(function() { var p = geoTrackLines('" + id + "')[0]; var c = p.getLatLngs(); "
                + change + " p.fire('" + event + "', {}); })()"));
        WaitForAsyncUtils.waitForFxEvents();
    }

    // "Add Route" of the context menu - each time at another point: the menu updates its items only if its anchor changes
    private static String addRoute(final FxRobot robot) {
        final List<String> before = lineIds();
        fireMapMenu(robot, "Add Route");
        return lineIds().stream().filter((id) -> !before.contains(id)).findFirst().orElseThrow(() -> new AssertionError("no new line"));
    }

    private static void fireMapMenu(final FxRobot robot, final String text) {
        final double offset = 7 + 10 * (contextMenuClicks++ % 20);
        final Point2D point = new Point2D(MapTestSupport.webView().getWidth() / 2 + offset, MapTestSupport.webView().getHeight() / 2 + 20);
        robot.interact(() -> {
            final Point2D scene = MapTestSupport.webView().localToScene(point);
            final Point2D screen = MapTestSupport.webView().localToScreen(point);
            Event.fireEvent(MapTestSupport.webView(), new MouseEvent(MouseEvent.MOUSE_PRESSED, scene.getX(), scene.getY(), screen.getX(),
                    screen.getY(), MouseButton.SECONDARY, 1, false, false, false, false, false, false, true, false, false, false, null));
        });
        WaitForAsyncUtils.waitForFxEvents();
        final ContextMenu menu = Window.getWindows().stream().filter(ContextMenu.class::isInstance).map(ContextMenu.class::cast)
                .filter(ContextMenu::isShowing).findFirst().orElseThrow(() -> new AssertionError("no context menu"));
        try {
            final MenuItem entry = menu.getItems().stream().filter(item -> text.equals(item.getText())).findFirst()
                    .orElseThrow(() -> new AssertionError("no " + text));
            robot.interact(entry::fire);
        } finally {
            robot.interact(menu::hide);
        }
    }

    private static List<String> lineIds() {
        return List.of(jsString("Object.keys(geoTracks).join(' ')").split(" "));
    }

    // a click on the map while a route is drawn
    private static void draw(final FxRobot robot, final String id, final double lat, final double lon) {
        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript("(function() { var e = geoTrackLines('" + id + "')[0].editor;"
                + " if (!e.isConnected()) { e.connect({}); } e.push(L.latLng(" + lat + ", " + lon + ")); })()"));
        WaitForAsyncUtils.waitForFxEvents();
    }

    // a click on the last point
    private static void endDrawing(final FxRobot robot, final String id) {
        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript("geoTrackLines('" + id + "')[0].editor.commitDrawing({});"));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static int steps(final GPXFile file) {
        return DoUndoManager.getInstance().getUndoStackSize(file.getUndoKey());
    }

    private static String positions(final GPXRoute route) {
        return route.getGPXWaypoints().stream().map((t) -> t.getLatitude() + "," + t.getLongitude()).collect(Collectors.joining(" "));
    }

    // points of a line on the map, as positions()
    private static String line(final String name) {
        return jsString("geoTrackLines('" + lineId(name) + "')[0].getLatLngs().map(function(l) { return l.lat + ',' + l.lng; }).join(' ')");
    }

    private static List<String> tree(final FxRobot robot) {
        return fx(() -> UndoTestSupport.fileList(robot).getRoot().getChildren().get(0).getChildren().stream()
                .filter((item) -> item.getValue().isGPXRoute()).map((item) -> item.getValue().getName()).toList());
    }

    private static int pins() {
        return countLayers("l instanceof L.Marker && l.options.icon && (l.options.icon === geoIcon('greenIcon') || l.options.icon === geoIcon('redIcon'))");
    }

    private static void assertSamePoints(final List<GPXWaypoint> expected, final GPXRoute route) {
        Assertions.assertEquals(expected.size(), route.getGPXWaypoints().size());
        for (int i = 0; i < expected.size(); i++) {
            Assertions.assertSame(expected.get(i), route.getGPXWaypoints().get(i), "point " + i);
        }
    }

    @Test
    public void drawnRouteIsOneStep(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final int pins = pins();
        final String id = addRoute(robot);
        draw(robot, id, 46.52, -121.90);
        draw(robot, id, 46.53, -121.89);
        draw(robot, id, 46.54, -121.88);
        endDrawing(robot, id);
        final GPXRoute route = file.getGPXRoutes().get(1);
        Assertions.assertEquals("46.52,-121.9 46.53,-121.89 46.54,-121.88", positions(route));
        Assertions.assertEquals(1, steps(file));
        Assertions.assertEquals(pins + 2, pins());

        undo(robot, controller);
        Assertions.assertEquals(1, file.getGPXRoutes().size());
        Assertions.assertEquals(List.of("R"), tree(robot));
        Assertions.assertEquals(2, polylines());
        Assertions.assertEquals(1, jsInt(EDITABLE));
        Assertions.assertEquals(pins, pins());

        redo(robot, controller);
        Assertions.assertSame(route, file.getGPXRoutes().get(1));
        Assertions.assertEquals("46.52,-121.9 46.53,-121.89 46.54,-121.88", positions(route));
        Assertions.assertEquals(positions(route), line(route.getName()));
        Assertions.assertEquals(2, tree(robot).size());
        Assertions.assertEquals(2, jsInt(EDITABLE));
        Assertions.assertEquals(pins + 2, pins());

        // and it can be edited again
        edit(robot, lineId(route.getName()), "c[1].lat = 46.6;", "editable:vertex:dragend");
        Assertions.assertEquals(46.6, route.getGPXWaypoints().get(1).getLatitude());
        Assertions.assertEquals(2, steps(file));
    }

    @Test
    public void editAfterDrawingIsItsOwnStep(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final String id = addRoute(robot);
        draw(robot, id, 46.52, -121.90);
        draw(robot, id, 46.53, -121.89);
        endDrawing(robot, id);
        edit(robot, id, "c[1].lat = 46.6;", "editable:vertex:dragend");
        Assertions.assertEquals(2, steps(file));

        undo(robot, controller);
        Assertions.assertEquals("46.52,-121.9 46.53,-121.89", positions(file.getGPXRoutes().get(1)));
    }

    @Test
    public void editsAreSingleSteps(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final GPXRoute route = file.getGPXRoutes().get(0);
        final List<GPXWaypoint> before = List.copyOf(route.getGPXWaypoints());
        final String original = positions(route);
        final int pins = pins();

        edit(robot, lineId("R"), "c[0].lat = 46.55;", "editable:vertex:dragend");
        Assertions.assertEquals(46.55, route.getGPXWaypoints().get(0).getLatitude());
        edit(robot, lineId("R"), "c.splice(1, 1);", "editable:vertex:deleted");
        Assertions.assertEquals(3, route.getGPXWaypoints().size());
        Assertions.assertEquals(2, steps(file));

        undo(robot, controller);
        Assertions.assertEquals(4, route.getGPXWaypoints().size());
        Assertions.assertEquals(46.55, route.getGPXWaypoints().get(0).getLatitude());
        Assertions.assertEquals(positions(route), line("R"));
        undo(robot, controller);
        assertSamePoints(before, route);
        Assertions.assertEquals("P0", route.getGPXWaypoints().get(0).getName());
        Assertions.assertEquals(original, positions(route));
        Assertions.assertEquals(original, line("R"));
        Assertions.assertEquals(1, jsInt(EDITABLE));
        Assertions.assertEquals(pins, pins());

        redo(robot, controller);
        redo(robot, controller);
        Assertions.assertEquals(3, route.getGPXWaypoints().size());
        Assertions.assertEquals(positions(route), line("R"));
    }

    @Test
    public void insertedPointIsOneStep(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final GPXRoute route = file.getGPXRoutes().get(0);
        final List<GPXWaypoint> before = List.copyOf(route.getGPXWaypoints());

        // middle of a line grabbed, moved and dropped
        edit(robot, lineId("R"), "c.splice(1, 0, L.latLng(46.5, -121.895));", "editable:vertex:new");
        edit(robot, lineId("R"), "c[1].lat = 46.56;", "editable:vertex:dragend");
        Assertions.assertEquals(5, route.getGPXWaypoints().size());
        Assertions.assertEquals(46.56, route.getGPXWaypoints().get(1).getLatitude());
        Assertions.assertEquals(1, steps(file));
        // the next one is a new step
        edit(robot, lineId("R"), "c[1].lat = 46.57;", "editable:vertex:dragend");
        Assertions.assertEquals(2, steps(file));
        // nothing changed
        edit(robot, lineId("R"), "", "editable:vertex:dragend");
        Assertions.assertEquals(2, steps(file));

        undo(robot, controller);
        Assertions.assertEquals(46.56, route.getGPXWaypoints().get(1).getLatitude());
        undo(robot, controller);
        assertSamePoints(before, route);
    }

    @Test
    public void routingIsOneStep(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final GPXRoute route = file.getGPXRoutes().get(0);
        final List<GPXWaypoint> before = List.copyOf(route.getGPXWaypoints());

        // as stopRouting(true) reports it
        final String id = lineId("R");
        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript("(function() { var c = [];"
                + " for (var i = 0; i < 20; i++) { c.push(L.latLng(46.5 + i * 0.001, -121.9 + i * 0.001)); }"
                + " geoTrackLines('" + id + "')[0].setLatLngs(c); jscallback.updateRoute('routing:routingend', '" + id + "', coordsToString(c)); })()"));
        Assertions.assertEquals(20, route.getGPXWaypoints().size());
        Assertions.assertEquals(1, steps(file));

        undo(robot, controller);
        assertSamePoints(before, route);
        Assertions.assertEquals(positions(route), line("R"));
    }

    @Test
    public void undoWhileRoutingEndsIt(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final GPXRoute route = file.getGPXRoutes().get(0);
        final String original = positions(route);
        edit(robot, lineId("R"), "c[0].lat = 46.55;", "editable:vertex:dragend");

        // no request leaves the test
        js("window.testSend = XMLHttpRequest.prototype.send; XMLHttpRequest.prototype.send = function() {};");
        try {
            js("startRouting('" + lineId("R") + "', 'foot-walking');");
            undo(robot, controller);
            Assertions.assertEquals("true", jsString("typeof routingControl === 'undefined'"));
        } finally {
            js("stopRouting(false); XMLHttpRequest.prototype.send = window.testSend;");
        }
        Assertions.assertEquals(original, positions(route));
        Assertions.assertEquals(original, line("R"));
        Assertions.assertEquals(2, polylines());
        Assertions.assertEquals(1, jsInt(EDITABLE));
    }

    private interface TestWithHeights {
        void run() throws TimeoutException, IOException;
    }

    // automatic heights from the tile N46W122
    private static void withHeights(final TestWithHeights test) throws TimeoutException, IOException, ReflectiveOperationException {
        GPXEditorPreferences.AUTO_ASSIGN_HEIGHT.put(true);
        GPXEditorPreferences.HEIGHT_LOOKUP_MODE.put(ElevationProviderOptions.LookUpMode.SRTM_ONLY.name());
        // read from the preferences only once per JVM
        final Field path = AssignElevation.class.getDeclaredField("mySRTMDataPath");
        path.setAccessible(true);
        final AssignElevation assignElevation = fx(AssignElevation::getInstance);
        final Object oldPath = path.get(assignElevation);
        path.set(assignElevation, Path.of("src/test/resources").toAbsolutePath().toString());
        try {
            test.run();
        } finally {
            path.set(assignElevation, oldPath);
        }
    }

    @Test
    public void heightIsPartOfTheStep(final FxRobot robot) throws TimeoutException, IOException, ReflectiveOperationException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        withHeights(() -> {
            final GPXFile file = load(robot, controller);
            final String id = addRoute(robot);
            draw(robot, id, 46.52, -121.90);
            draw(robot, id, 46.53, -121.89);
            draw(robot, id, 46.54, -121.88);
            endDrawing(robot, id);
            final GPXRoute route = file.getGPXRoutes().get(1);
            Assertions.assertEquals(3, route.getGPXWaypoints().size(), "still drawn after the first height");
            final List<Double> heights = route.getGPXWaypoints().stream().map(GPXWaypoint::getElevation).toList();
            heights.forEach((height) -> Assertions.assertTrue(height > 100, "height " + height));
            Assertions.assertEquals(1, steps(file));

            undo(robot, controller);
            Assertions.assertEquals(1, file.getGPXRoutes().size());
            redo(robot, controller);
            Assertions.assertEquals(heights, file.getGPXRoutes().get(1).getGPXWaypoints().stream().map(GPXWaypoint::getElevation).toList());
        });
    }

    @Test
    public void addWaypointWithHeightIsOneStep(final FxRobot robot) throws TimeoutException, IOException, ReflectiveOperationException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        withHeights(() -> {
            final GPXFile file = load(robot, controller);
            final int markers = jsInt(MARKERS);

            fireMapMenu(robot, "Add Waypoint");
            waitFor("new waypoint on the map", () -> jsInt(MARKERS) == markers + 1);
            Assertions.assertEquals(1, file.getGPXWaypoints().size());
            final double height = file.getGPXWaypoints().get(0).getElevation();
            Assertions.assertTrue(height > 100, "height " + height);
            Assertions.assertEquals(1, steps(file));

            undo(robot, controller);
            Assertions.assertEquals(0, file.getGPXWaypoints().size());
            waitFor("waypoint gone from the map", () -> jsInt(MARKERS) == markers);
            redo(robot, controller);
            Assertions.assertEquals(height, file.getGPXWaypoints().get(0).getElevation());
            waitFor("waypoint on the map again", () -> jsInt(MARKERS) == markers + 1);
        });
    }

    @Test
    public void undoWhileDrawing(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final String id = addRoute(robot);
        draw(robot, id, 46.52, -121.90);
        draw(robot, id, 46.53, -121.89);
        undo(robot, controller);
        Assertions.assertEquals(1, file.getGPXRoutes().size());
        Assertions.assertEquals("false", jsString("!!myMap.editTools.drawing()"));
        Assertions.assertEquals(2, polylines());

        // a late message of the line that is gone
        js("jscallback.updateRoute('editable:vertex:new', '" + id + "', 'lat:46.52, lon:-121.9 - lat:46.53, lon:-121.89');");
        Assertions.assertEquals(1, file.getGPXRoutes().size());
        Assertions.assertEquals(0, steps(file));
    }

    @Test
    public void secondRouteWhileDrawingIsOneStep(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final String first = addRoute(robot);
        draw(robot, first, 46.52, -121.90);
        draw(robot, first, 46.53, -121.89);
        // without finishing the first one
        final String second = addRoute(robot);
        draw(robot, second, 46.55, -121.90);
        draw(robot, second, 46.56, -121.89);
        draw(robot, second, 46.57, -121.88);
        endDrawing(robot, second);
        Assertions.assertEquals(3, file.getGPXRoutes().size());
        Assertions.assertEquals(2, steps(file));

        undo(robot, controller);
        Assertions.assertEquals(2, file.getGPXRoutes().size());
        Assertions.assertEquals(2, file.getGPXRoutes().get(1).getGPXWaypoints().size());
        undo(robot, controller);
        Assertions.assertEquals(1, file.getGPXRoutes().size());
    }

    @Test
    public void longRouteIsThinnedOutAfterUndo(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        GPXEditorPreferences.MAX_WAYPOINTS_TO_SHOW.put(100);
        final StringBuilder gpx = new StringBuilder(GPX.substring(0, GPX.indexOf("  <rte>"))).append("<rte><name>L</name>");
        for (int i = 0; i < 1000; i++) {
            gpx.append("<rtept lat=\"").append(46.5 + i * 0.0001).append("\" lon=\"-121.9\"/>");
        }
        final GPXFile file = loadGpx(robot, controller, folder, "long.gpx", gpx.append("</rte></gpx>").toString());
        select(robot, file);
        waitFor("route on the map", () -> polylines() == 1 && jsInt(EDITABLE) == 1);
        final GPXRoute route = file.getGPXRoutes().get(0);

        edit(robot, lineId("L"), "c[0].lat = 46.4;", "editable:vertex:dragend");
        undo(robot, controller);
        Assertions.assertEquals(1000, route.getGPXWaypoints().size());
        final String[] line = line("L").split(" ");
        Assertions.assertTrue(line.length <= 100, "points on the map: " + line.length);
        Assertions.assertEquals("46.5,-121.9", line[0]);
        final GPXWaypoint last = route.getGPXWaypoints().get(999);
        Assertions.assertEquals(last.getLatitude() + "," + last.getLongitude(), line[line.length - 1]);
    }

    @Test
    public void otherChangeEndsTheStep(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final GPXWaypoint point = file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints().get(0);
        final String id = addRoute(robot);
        draw(robot, id, 46.52, -121.90);
        draw(robot, id, 46.53, -121.89);
        robot.interact(() -> controller.updateWaypointLatLonElev(List.of(point), List.of(new LatLonElev(46.6, -121.9))));
        draw(robot, id, 46.54, -121.88);
        Assertions.assertEquals(3, steps(file));
        Assertions.assertEquals(3, file.getGPXRoutes().get(1).getGPXWaypoints().size());

        undo(robot, controller);
        Assertions.assertEquals(2, file.getGPXRoutes().get(1).getGPXWaypoints().size());
        Assertions.assertEquals(46.6, point.getLatitude());
        undo(robot, controller);
        Assertions.assertEquals(46.51, point.getLatitude());
        undo(robot, controller);
        Assertions.assertEquals(1, file.getGPXRoutes().size());
    }

    @Test
    public void routeStaysOnMapWhenOnlyTrackIsShown(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        select(robot, file.getGPXTracks().get(0));
        waitFor("only the track", () -> polylines() == 1);
        final String id = addRoute(robot);
        draw(robot, id, 46.52, -121.90);
        draw(robot, id, 46.53, -121.89);
        endDrawing(robot, id);
        final GPXRoute route = file.getGPXRoutes().get(1);
        edit(robot, id, "c[1].lat = 46.6;", "editable:vertex:dragend");

        undo(robot, controller);
        Assertions.assertEquals("46.52,-121.9 46.53,-121.89", positions(route));
        Assertions.assertEquals(positions(route), line(route.getName()));
        Assertions.assertEquals(2, polylines());
        Assertions.assertEquals(1, jsInt(EDITABLE));
    }

    @Test
    public void undoOfSelectedNewRouteShowsFile(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final String id = addRoute(robot);
        draw(robot, id, 46.52, -121.90);
        draw(robot, id, 46.53, -121.89);
        endDrawing(robot, id);
        select(robot, file.getGPXRoutes().get(1));
        waitFor("only the new route", () -> polylines() == 1);

        undo(robot, controller);
        waitFor("the file", () -> polylines() == 2);
        Assertions.assertEquals(1, jsInt(EDITABLE));
        redo(robot, controller);
        waitFor("the file with the new route", () -> polylines() == 3);
    }

    @Test
    public void movedRoutePointRedrawsLine(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final GPXRoute route = file.getGPXRoutes().get(0);
        final String original = positions(route);

        // e.g. smoothing - not by dragging the line
        robot.interact(() -> controller.updateWaypointLatLonElev(List.of(route.getGPXWaypoints().get(1)), List.of(new LatLonElev(46.55, -121.89))));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertNotEquals(original, positions(route));
        Assertions.assertEquals(positions(route), line("R"));
        Assertions.assertEquals(1, jsInt(EDITABLE));

        undo(robot, controller);
        Assertions.assertEquals(original, line("R"));
        // the line has the current points
        edit(robot, lineId("R"), "c[3].lat = 46.56;", "editable:vertex:dragend");
        Assertions.assertEquals(46.5, route.getGPXWaypoints().get(1).getLatitude());
    }

    // the points of the route have a time and a height as well
    private static final String FULL_GPX = GPX.replace("<name>P", "<ele>700</ele><time>2026-06-01T10:00:00Z</time><name>P");

    @Test
    public void draggedPointKeepsItsValues(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, FULL_GPX);
        final GPXRoute route = file.getGPXRoutes().get(0);
        final List<GPXWaypoint> before = List.copyOf(route.getGPXWaypoints());

        edit(robot, lineId("R"), "c[1].lat = 46.55;", "editable:vertex:dragend");
        final GPXWaypoint moved = route.getGPXWaypoints().get(1);
        Assertions.assertEquals(46.55, moved.getLatitude());
        Assertions.assertEquals("P1", moved.getName());
        Assertions.assertEquals(before.get(1).getDate(), moved.getDate());
        Assertions.assertEquals(700.0, moved.getElevation());
        Assertions.assertEquals(4, route.getGPXWaypoints().size());
        for (int i : new int[] {0, 2, 3}) {
            Assertions.assertSame(before.get(i), route.getGPXWaypoints().get(i), "point " + i);
        }

        undo(robot, controller);
        assertSamePoints(before, route);
        Assertions.assertEquals(46.5, before.get(1).getLatitude());
        redo(robot, controller);
        Assertions.assertSame(moved, route.getGPXWaypoints().get(1));
        // again after redo
        edit(robot, lineId("R"), "c[3].lat = 46.56;", "editable:vertex:dragend");
        Assertions.assertEquals("P3", route.getGPXWaypoints().get(3).getName());
        Assertions.assertSame(moved, route.getGPXWaypoints().get(1));
    }

    @Test
    public void insertedAndDeletedPoint(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, FULL_GPX);
        final GPXRoute route = file.getGPXRoutes().get(0);
        final List<GPXWaypoint> before = List.copyOf(route.getGPXWaypoints());

        edit(robot, lineId("R"), "c.splice(1, 0, L.latLng(46.5, -121.895));", "editable:vertex:new");
        edit(robot, lineId("R"), "c[1].lat = 46.56;", "editable:vertex:dragend");
        Assertions.assertEquals(5, route.getGPXWaypoints().size());
        Assertions.assertNull(route.getGPXWaypoints().get(1).getName());
        Assertions.assertEquals(before, Stream.concat(route.getGPXWaypoints().stream().limit(1), route.getGPXWaypoints().stream().skip(2)).toList());

        edit(robot, lineId("R"), "c.splice(3, 1);", "editable:vertex:deleted");
        Assertions.assertEquals(4, route.getGPXWaypoints().size());
        Assertions.assertEquals(List.of(before.get(0), before.get(1), before.get(3)), 
                List.of(route.getGPXWaypoints().get(0), route.getGPXWaypoints().get(2), route.getGPXWaypoints().get(3)));
        Assertions.assertEquals(2, steps(file));
    }

    @Test
    public void hiddenPointsStay(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        GPXEditorPreferences.MAX_WAYPOINTS_TO_SHOW.put(10);
        final StringBuilder gpx = new StringBuilder(GPX.substring(0, GPX.indexOf("  <rte>"))).append("<rte><name>L</name>");
        for (int i = 0; i < 100; i++) {
            gpx.append("<rtept lat=\"").append(46.5 + i * 0.0001).append("\" lon=\"-121.9\"/>");
        }
        final GPXFile file = loadGpx(robot, controller, folder, "long.gpx", gpx.append("</rte></gpx>").toString());
        select(robot, file);
        waitFor("route on the map", () -> polylines() == 1 && jsInt(EDITABLE) == 1);
        final GPXRoute route = file.getGPXRoutes().get(0);
        final List<GPXWaypoint> before = List.copyOf(route.getGPXWaypoints());
        final List<String> all = List.of(positions(route).split(" "));
        final List<Integer> shown = Stream.of(line("L").split(" ")).map(all::indexOf).toList();
        Assertions.assertTrue(shown.size() <= 12 && !shown.contains(-1), "points on the map " + shown);

        edit(robot, lineId("L"), "c[4].lng = -121.8;", "editable:vertex:dragend");
        final int previous = shown.get(3);
        final int next = shown.get(5);
        final List<GPXWaypoint> after = List.copyOf(route.getGPXWaypoints());
        Assertions.assertEquals(before.subList(0, previous + 1), after.subList(0, previous + 1));
        Assertions.assertEquals(-121.8, after.get(previous + 1).getLongitude());
        Assertions.assertEquals(before.subList(next, 100), after.subList(previous + 2, after.size()));

        // the hidden points are still known when the next one is dragged
        edit(robot, lineId("L"), "c[0].lng = -121.7;", "editable:vertex:dragend");
        Assertions.assertEquals(after.subList(shown.get(1), after.size()), route.getGPXWaypoints().subList(1, route.getGPXWaypoints().size()));
        undo(robot, controller);
        undo(robot, controller);
        assertSamePoints(before, route);
    }

    @Test
    public void onlyMovedPointGetsHeight(final FxRobot robot) throws TimeoutException, IOException, ReflectiveOperationException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        withHeights(() -> {
            final GPXFile file = load(robot, controller, FULL_GPX.replace("700", "7777"));
            edit(robot, lineId("R"), "c[1].lat = 46.55;", "editable:vertex:dragend");
            final List<Double> heights = file.getGPXRoutes().get(0).getGPXWaypoints().stream().map(GPXWaypoint::getElevation).toList();
            Assertions.assertTrue(heights.get(1) > 100 && heights.get(1) < 5000, "height " + heights.get(1));
            Assertions.assertEquals(List.of(7777.0, 7777.0, 7777.0), List.of(heights.get(0), heights.get(2), heights.get(3)));
        });
    }

    private static void assertNoNewRoute(final FxRobot robot, final GPXFile file, final int lines) {
        Assertions.assertEquals(List.of("R"), file.getGPXRoutes().stream().map(GPXRoute::getName).toList());
        Assertions.assertEquals(List.of("R"), tree(robot));
        Assertions.assertEquals(0, steps(file));
        waitFor("lines on the map", () -> polylines() == lines);
    }

    @Test
    public void cancelledDrawingLeavesNothing(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        final int pins = pins();
        for (int clicks = 0; clicks < 2; clicks++) {
            final String id = addRoute(robot);
            if (clicks > 0) {
                draw(robot, id, 46.52, -121.90);
            }
            js("myMap.editTools.stopDrawing();");
            WaitForAsyncUtils.waitForFxEvents();
            assertNoNewRoute(robot, file, 2);
            Assertions.assertEquals(pins, pins());
            Assertions.assertEquals(1, jsInt(EDITABLE));
        }

        // the next one is started without a click for the first one
        addRoute(robot);
        final String id = addRoute(robot);
        draw(robot, id, 46.52, -121.90);
        draw(robot, id, 46.53, -121.89);
        endDrawing(robot, id);
        Assertions.assertEquals(2, file.getGPXRoutes().size());
        Assertions.assertEquals(1, steps(file));
    }

    @Test
    public void selectionWhileDrawing(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller);
        draw(robot, addRoute(robot), 46.52, -121.90);
        select(robot, file.getGPXTracks().get(0));
        assertNoNewRoute(robot, file, 1);
        Assertions.assertSame(file.getGPXTracks().get(0), fx(() -> UndoTestSupport.fileList(robot).getSelectionModel().getSelectedItem().getValue()));

        // the new route itself is selected
        select(robot, file);
        waitFor("the file", () -> polylines() == 2);
        draw(robot, addRoute(robot), 46.52, -121.90);
        select(robot, file.getGPXRoutes().get(1));
        assertNoNewRoute(robot, file, 2);

        // two points are a route
        final String id = addRoute(robot);
        draw(robot, id, 46.52, -121.90);
        draw(robot, id, 46.53, -121.89);
        select(robot, file.getGPXTracks().get(0));
        Assertions.assertEquals(2, file.getGPXRoutes().get(1).getGPXWaypoints().size());
        Assertions.assertEquals(1, steps(file));
        undo(robot, controller);
        assertNoNewRoute(robot, file, 1);
    }
}
