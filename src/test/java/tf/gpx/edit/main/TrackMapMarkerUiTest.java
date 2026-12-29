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
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.apache.commons.text.StringEscapeUtils;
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
import static tf.gpx.edit.main.MapTestSupport.countLayers;
import static tf.gpx.edit.main.MapTestSupport.js;
import static tf.gpx.edit.main.MapTestSupport.jsString;
import static tf.gpx.edit.main.MapTestSupport.loadGpx;
import static tf.gpx.edit.main.MapTestSupport.polylines;
import static tf.gpx.edit.main.MapTestSupport.show;
import static tf.gpx.edit.main.MapTestSupport.waitFor;
import tf.geo.map.LeafletMapView;
import tf.gpx.edit.extension.LineStyle;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.viewer.TrackMap;
import tf.helper.javafx.ColorConverter;

/**
 * Markers and lines of the map (plan 3b): what TrackMap shows via GeoHelper's ids.
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class TrackMapMarkerUiTest {
    // the only line on the map - the track of the test file
    private static final String LINE = "(function() { var r; myMap.eachLayer(function(l) { if (l instanceof L.Polyline && !(l instanceof L.Polygon)) { r = l; } }); return r; })()";
    // the only circle on the map - a selected track point
    private static final String CIRCLE = "(function() { var r; myMap.eachLayer(function(l) { if (l instanceof L.CircleMarker) { r = l; } }); return r; })()";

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

    // one track with one segment, coordinates with 8 digits as GPS devices write them
    private static String preciseTrackGpx(final int points) {
        final StringBuilder gpx = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
                  <trk><name>T</name>
                    <trkseg>
                """);
        for (int i = 0; i < points; i++) {
            gpx.append(String.format(Locale.US, "      <trkpt lat=\"%.8f\" lon=\"%.8f\"/>%n", 47.00123456 + i * 0.001, 11.00123456));
        }
        gpx.append("    </trkseg>\n  </trk>\n</gpx>\n");
        return gpx.toString();
    }

    // name of track 1 - with characters that break scripts if they aren't escaped
    private static final String TRACK_NAME = "T1 O'Brien \"x\" \\ </script>";

    // a file waypoint, route R with 5 points south, track 1 with two segments (lon 11.00 and 11.01)
    private static String itemsGpx() {
        final StringBuilder gpx = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
                  <wpt lat="47.005" lon="10.995"><name>W1</name></wpt>
                  <rte><name>R</name>
                """);
        for (int i = 0; i < 5; i++) {
            gpx.append(String.format(Locale.US, "      <rtept lat=\"%.6f\" lon=\"%.6f\"/>%n", 46.99, 11.0 + i * 0.005));
        }
        gpx.append("  </rte>\n  <trk><name>").append(TRACK_NAME.replace("<", "&lt;").replace(">", "&gt;")).append("</name>\n    <trkseg>\n");
        for (int s = 0; s < 2; s++) {
            for (int i = 0; i < 10; i++) {
                gpx.append(String.format(Locale.US, "      <trkpt lat=\"%.6f\" lon=\"%.6f\"/>%n", 47.0 + i * 0.001, 11.0 + s * 0.01));
            }
            gpx.append(s == 0 ? "    </trkseg>\n    <trkseg>\n" : "    </trkseg>\n  </trk>\n</gpx>\n");
        }
        return gpx.toString();
    }

    // JavaScript: ids of GeoHelper's tracks whose first line has this tooltip
    private static String trackIds(final String tooltip) {
        return "Object.keys(geoTracks).filter(function(id) { var l = geoTrackLines(id); return l.length > 0 && l[0].getTooltip()"
                + " && l[0].getTooltip().getContent().textContent === '" + StringEscapeUtils.escapeEcmaScript(tooltip) + "'; })";
    }

    // JavaScript: number of GeoHelper's tracks with an editable line
    private static final String EDITABLE_TRACKS = "Object.keys(geoTracks).filter(function(id) { return geoTrackLines(id).some("
            + "function(l) { return l.editEnabled && l.editEnabled(); }); }).length";

    private static void setStyle(final GPXTrack track, final Color color, final double width, final double opacity,
            final LineStyle.Linecap linecap) {
        track.getLineStyle().setColor(color);
        track.getLineStyle().setWidth(width);
        track.getLineStyle().setOpacity(opacity);
        track.getLineStyle().setLinecap(linecap);
    }

    // style of all lines of the tracks with this tooltip, e.g. "Red 5 0.5 square|Red 5 0.5 square"
    private static String styles(final String tooltip) {
        return jsString(trackIds(tooltip) + ".map(function(id) { var o = geoTrackLines(id)[0].options;"
                + " return o.color + ' ' + o.weight + ' ' + o.opacity + ' ' + o.lineCap; }).join('|')");
    }

    /**
     * A track's lines have its line style and its name as tooltip - one GeoHelper track per segment.
     */
    @Test
    public void trackLineStyleAndTooltip(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        robot.interact(() -> setStyle(file.getGPXTracks().get(0), Color.RED, 5, 0.5, LineStyle.Linecap.Square));
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);

        final String style = ColorConverter.JavaFXtoCSS(Color.RED) + " 5 0.5 square";
        Assertions.assertEquals(style + "|" + style, styles(TRACK_NAME));
    }

    /**
     * A changed line style is shown for all segments of the track.
     */
    @Test
    public void lineStyleUpdated(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);

        final GPXTrack track = file.getGPXTracks().get(0);
        robot.interact(() -> {
            setStyle(track, Color.BLUE, 7, 0.4, LineStyle.Linecap.Butt);
            TrackMap.getInstance().updateLineStyle(track);
        });
        final String style = ColorConverter.JavaFXtoCSS(Color.BLUE) + " 7 0.4 butt";
        Assertions.assertEquals(style + "|" + style, styles(TRACK_NAME));
    }

    /**
     * Showing another item leaves no lines and no editing handles of the route behind; the route is editable again
     * when the file is shown again.
     */
    @Test
    public void noLeftoversAfterOtherItem(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);
        final String route = jsString(trackIds("R") + "[0]");
        Assertions.assertEquals(1, Integer.parseInt(jsString(EDITABLE_TRACKS)));

        show(robot, controller, file.getGPXTracks().get(0).getGPXTrackSegments().get(0));
        waitFor("one line on the map", () -> polylines() == 1);
        Assertions.assertEquals(0, countLayers("l.editor"), "editing handles of the route");
        Assertions.assertEquals("0", jsString("geoTrackLines('" + route + "').length"));

        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);
        Assertions.assertEquals(1, Integer.parseInt(jsString(EDITABLE_TRACKS)));
    }

    /**
     * Layers that TrackMap didn't draw (e.g. a ruler measurement) stay when another item is shown.
     */
    @Test
    public void otherLayersSurviveNewItem(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);
        js("window.foreignLine = L.polyline([[47.0, 11.0], [47.01, 11.01]]).addTo(myMap);");
        try {
            show(robot, controller, file.getGPXTracks().get(0).getGPXTrackSegments().get(0));
            waitFor("track line on the map", () -> Boolean.parseBoolean(jsString(trackIds(TRACK_NAME) + ".length === 1")));
            Assertions.assertEquals("true", jsString("myMap.hasLayer(window.foreignLine)"));
        } finally {
            // the map page is the same for the following tests - they count lines
            js("myMap.removeLayer(window.foreignLine);");
        }
    }

    /**
     * "Add Route" of the context menu starts a new editable line and adds a route to the file.
     */
    @Test
    public void addRouteDrawsEditableLine(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);

        final Point2D center = new Point2D(MapTestSupport.webView().getWidth() / 2, MapTestSupport.webView().getHeight() / 2);
        robot.interact(() -> {
            final Point2D scene = MapTestSupport.webView().localToScene(center);
            final Point2D screen = MapTestSupport.webView().localToScreen(center);
            Event.fireEvent(MapTestSupport.webView(), new MouseEvent(MouseEvent.MOUSE_PRESSED, scene.getX(), scene.getY(), screen.getX(),
                    screen.getY(), MouseButton.SECONDARY, 1, false, false, false, false, false, false, true, false, false, false, null));
        });
        WaitForAsyncUtils.waitForFxEvents();
        final ContextMenu menu = Window.getWindows().stream().filter(ContextMenu.class::isInstance).map(ContextMenu.class::cast)
                .filter(ContextMenu::isShowing).findFirst().orElseThrow(() -> new AssertionError("no context menu"));
        try {
            final MenuItem addRoute = menu.getItems().stream().filter(item -> "Add Route".equals(item.getText())).findFirst()
                    .orElseThrow(() -> new AssertionError("no Add Route"));
            robot.interact(addRoute::fire);
        } finally {
            robot.interact(menu::hide);
        }

        Assertions.assertEquals(2, file.getGPXRoutes().size());
        Assertions.assertEquals(2, Integer.parseInt(jsString(EDITABLE_TRACKS)), "route R and the new one");

        // another item while the new route is still drawn without points: drawing stops without a failing script
        final List<String> failures = new java.util.concurrent.CopyOnWriteArrayList<>();
        final Handler handler = new Handler() {
            @Override
            public void publish(final LogRecord record) {
                if (record.getLevel().intValue() >= Level.SEVERE.intValue()) {
                    failures.add(record.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        final Logger logger = Logger.getLogger(LeafletMapView.class.getName());
        logger.addHandler(handler);
        try {
            // selected in the file list: the new route without points is removed, what is selected stays (plan 5b)
            UndoTestSupport.select(robot, file.getGPXTracks().get(0).getGPXTrackSegments().get(0));
            waitFor("one line on the map", () -> polylines() == 1);
        } finally {
            logger.removeHandler(handler);
        }
        Assertions.assertEquals(List.of(), failures);
        Assertions.assertEquals(1, file.getGPXRoutes().size());
        Assertions.assertEquals("false", jsString("!!myMap.editTools.drawing()"));
        Assertions.assertEquals(0, countLayers("l.editor"), "editing handles of the new route");
    }

    // number of context menus opened by editWaypointVisible()
    private static int contextMenuClicks = 0;

    // JavaScript: id of GeoHelper's marker whose tooltip starts with this text
    private static String markerId(final String titleStart) {
        return jsString("Object.keys(geoMarkers).filter(function(id) { var t = geoMarker(id).options.title;"
                + " return t && t.indexOf('" + StringEscapeUtils.escapeEcmaScript(titleStart) + "') === 0; })[0]");
    }

    // opens the context menu of the map near its center and returns the visible state of "Edit Waypoint" - each time at
    // another point: the context menu of TrackMap updates its items only when its anchor changes (as with a real mouse) -
    // never the center itself, that's where TrackMapUiTest opens it
    private static boolean editWaypointVisible(final FxRobot robot) {
        final double offset = 5 + 10 * (contextMenuClicks++ % 20);
        final Point2D center = new Point2D(MapTestSupport.webView().getWidth() / 2 + offset, MapTestSupport.webView().getHeight() / 2);
        robot.interact(() -> {
            final Point2D scene = MapTestSupport.webView().localToScene(center);
            final Point2D screen = MapTestSupport.webView().localToScreen(center);
            Event.fireEvent(MapTestSupport.webView(), new MouseEvent(MouseEvent.MOUSE_PRESSED, scene.getX(), scene.getY(), screen.getX(),
                    screen.getY(), MouseButton.SECONDARY, 1, false, false, false, false, false, false, true, false, false, false, null));
        });
        WaitForAsyncUtils.waitForFxEvents();
        final ContextMenu menu = Window.getWindows().stream().filter(ContextMenu.class::isInstance).map(ContextMenu.class::cast)
                .filter(ContextMenu::isShowing).findFirst().orElseThrow(() -> new AssertionError("no context menu"));
        try {
            return menu.getItems().stream().filter(item -> "Edit Waypoint".equals(item.getText())).findFirst()
                    .orElseThrow(() -> new AssertionError("no Edit Waypoint")).isVisible();
        } finally {
            robot.interact(menu::hide);
        }
    }

    /**
     * A file waypoint has its PNG icon, its name as label and name, coordinate and elevation as tooltip - also with
     * characters that break scripts.
     */
    @Test
    public void fileWaypointIconAndLabel(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        GPXEditorPreferences.SHOW_WAYPOINT_NAMES.put(true);
        final String name = "O'Brien \"x\"\nsecond line";
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        robot.interact(() -> file.getGPXWaypoints().get(0).setName(name));
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);

        final String id = markerId(name);
        Assertions.assertNotEquals("undefined", id, "marker of W1");
        Assertions.assertTrue(jsString("geoMarker('" + id + "')._icon.src").startsWith("data:image/png;base64,"));
        Assertions.assertEquals(name, jsString("geoMarker('" + id + "').getTooltip().getElement().textContent"));
    }

    /**
     * Clicking a file waypoint selects it in GPXEditor.
     */
    @Test
    public void clickSelectsWaypoint(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);
        final String id = markerId("W1");
        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript("geoMarker('" + id + "').fire('click', {originalEvent: {shiftKey: false}});"));
        WaitForAsyncUtils.waitForFxEvents();
        // GPXEditor selects it and shows the selection on the map
        waitFor("W1 selected", () -> "red".equals(jsString("geoMarker('" + id + "')._icon.style.backgroundColor")));
    }

    /**
     * A selected file waypoint has a red background - not anymore after it is unselected.
     */
    @Test
    public void selectedFileWaypointHighlighted(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);
        final GPXWaypoint w1 = file.getGPXWaypoints().get(0);
        final String id = markerId("W1");

        robot.interact(() -> TrackMap.getInstance().setSelectedGPXWaypoints(List.of(w1), false, false, false));
        Assertions.assertEquals("red", jsString("geoMarker('" + id + "')._icon.style.backgroundColor"));
        robot.interact(() -> TrackMap.getInstance().setSelectedGPXWaypoints(List.of(), false, false, false));
        Assertions.assertNotEquals("red", jsString("geoMarker('" + id + "')._icon.style.backgroundColor"));
    }

    /**
     * The mouse over a file waypoint offers "Edit Waypoint" in the context menu.
     */
    @Test
    public void hoverOffersEditWaypoint(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);
        final String id = markerId("W1");

        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript("geoMarker('" + id + "').fire('mouseover');"));
        Assertions.assertTrue(editWaypointVisible(robot), "mouse over W1");
        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript("geoMarker('" + id + "').fire('mouseout');"));
        Assertions.assertFalse(editWaypointVisible(robot), "mouse not over W1");
    }

    /**
     * Autorouting asks openrouteservice at api.heigit.org - api.openrouteservice.org is gone since 24.11.2026 (answers
     * 410 without CORS header, the page saw "Request has been terminated"; finding of the user, 04.12.2026). No request
     * leaves the test: XMLHttpRequest records the address and never sends.
     */
    @Test
    public void routingAsksHeiGIT(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);
        final String route = jsString(trackIds("R") + "[0]");

        js("window.testOpen = XMLHttpRequest.prototype.open; window.testSend = XMLHttpRequest.prototype.send; window.testUrls = [];"
                + " XMLHttpRequest.prototype.open = function(method, url) { window.testUrls.push(String(url));"
                + " return window.testOpen.apply(this, arguments); };"
                + " XMLHttpRequest.prototype.send = function() {};");
        try {
            js("startRouting('" + route + "', 'foot-walking');");
            final String directions = "window.testUrls.filter(function(u) { return u.indexOf('/directions/') > -1; })";
            waitFor("routing request", () -> Integer.parseInt(jsString(directions + ".length")) > 0);
            Assertions.assertTrue(jsString(directions + "[0]").startsWith("https://api.heigit.org/openrouteservice/v2/directions/foot-walking"),
                    jsString(directions + "[0]"));
        } finally {
            js("stopRouting(false); XMLHttpRequest.prototype.open = window.testOpen; XMLHttpRequest.prototype.send = window.testSend;");
        }
    }

    /**
     * The green start marker follows the first point of a segment when it is dragged.
     */
    @Test
    public void movedTrackPointUpdatesStartMarker(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "precise.gpx", preciseTrackGpx(10));
        show(robot, controller, file);
        waitFor("line on the map", () -> polylines() == 1);
        final GPXWaypoint first = file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints().get(0);

        robot.interact(() -> TrackMap.getInstance().setSelectedGPXWaypoints(List.of(first), false, false, false));
        dragCircleTo(robot, 47.01, 11.01);

        Assertions.assertEquals(47.01, lineCoordinate(0, "lat"), 1e-9, "moved line point");
        final String start = "Object.keys(geoMarkers).map(function(id) { return geoMarker(id); }).filter(function(m) {"
                + " return m.options.icon && m.options.icon === geoIcon('greenIcon'); })[0].getLatLng()";
        Assertions.assertEquals(47.01, Double.parseDouble(jsString(start + ".lat")), 1e-9, "start marker");
        Assertions.assertEquals(11.01, Double.parseDouble(jsString(start + ".lng")), 1e-9, "start marker");
    }

    /**
     * A search result is shown with the icon of search results - known to the page by its name.
     */
    @Test
    public void searchIconRegistered(final FxRobot robot) throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript(
                "showSearchResults('SearchResult', '{\"elements\": [{\"type\": \"node\", \"lat\": 47.1, \"lon\": 11.1, \"tags\": {\"name\": \"found\"}}]}', searchResultIcon);"));
        try {
            Assertions.assertTrue(jsString("searchResults[searchResults.length - 1].options.icon.options.iconUrl").startsWith("data:image/png;base64,"));
        } finally {
            robot.interact(() -> MapTestSupport.webView().getEngine().executeScript("clearSearchResults();"));
        }
    }

    // drags the circle of a selected track point as the user does: down on it, move the mouse, up
    private static void dragCircleTo(final FxRobot robot, final double lat, final double lon) {
        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript(
                "var c = " + CIRCLE + "; c.fire('mousedown'); myMap.fire('mousemove', {latlng: L.latLng(" + lat + ", " + lon + ")});"
                + " c.fire('mouseup');"));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static double lineCoordinate(final int point, final String what) {
        return Double.parseDouble(jsString(LINE + ".getLatLngs()[" + point + "]." + what));
    }

    /**
     * The line follows a selected track point that is dragged - also with more than 6 digits (finding of the user,
     * 02.12.2026).
     */
    @Test
    public void movedTrackPointRedrawsLine(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "precise.gpx", preciseTrackGpx(10));
        show(robot, controller, file);
        waitFor("line on the map", () -> polylines() == 1);
        final List<GPXWaypoint> points = file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints();
        final GPXWaypoint moved = points.get(3);

        robot.interact(() -> TrackMap.getInstance().setSelectedGPXWaypoints(List.of(moved), false, false, false));
        Assertions.assertEquals(1, countLayers("l instanceof L.CircleMarker"));
        dragCircleTo(robot, 47.01, 11.01);

        Assertions.assertEquals(47.01, moved.getLatitude(), 1e-9);
        Assertions.assertEquals(11.01, moved.getLongitude(), 1e-9);
        Assertions.assertEquals(47.01, lineCoordinate(3, "lat"), 1e-9, "moved line point");
        Assertions.assertEquals(11.01, lineCoordinate(3, "lng"), 1e-9, "moved line point");
        for (int i : List.of(0, 1, 2, 4, 5, 6, 7, 8, 9)) {
            Assertions.assertEquals(points.get(i).getLatitude(), lineCoordinate(i, "lat"), 1e-9, "line point " + i);
            Assertions.assertEquals(points.get(i).getLongitude(), lineCoordinate(i, "lng"), 1e-9, "line point " + i);
        }
    }

    /**
     * Selected track points stay above their line - after a click without moving (file unchanged) and after one of them
     * was dragged, all of them can be grabbed again (review finding, 02.12.2026).
     */
    @Test
    public void selectedPointsStayAboveLine(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "precise.gpx", preciseTrackGpx(10));
        show(robot, controller, file);
        waitFor("line on the map", () -> polylines() == 1);
        final List<GPXWaypoint> points = file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints();
        final GPXWaypoint third = points.get(3);
        final GPXWaypoint fifth = points.get(5);
        Assertions.assertFalse(file.hasUnsavedChanges());

        robot.interact(() -> TrackMap.getInstance().setSelectedGPXWaypoints(List.of(third, fifth), false, false, false));
        Assertions.assertEquals(2, countLayers("l instanceof L.CircleMarker"));

        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript(
                "var c = " + circleAt(fifth.getLatitude()) + "; c.fire('mousedown'); c.fire('mouseup');"));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertFalse(file.hasUnsavedChanges(), "click without moving");
        Assertions.assertEquals("true", jsString(circleOnTop(fifth.getLatitude())), "clicked point");

        robot.interact(() -> MapTestSupport.webView().getEngine().executeScript(
                "var c = " + circleAt(third.getLatitude()) + "; c.fire('mousedown'); myMap.fire('mousemove', {latlng: L.latLng(47.01, 11.01)});"
                + " c.fire('mouseup');"));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(47.01, third.getLatitude(), 1e-9);
        Assertions.assertEquals("true", jsString(circleOnTop(47.01)), "dragged point");
        Assertions.assertEquals("true", jsString(circleOnTop(fifth.getLatitude())), "other selected point");
    }

    /**
     * Selected track points stay above their line after its style changed - the canvas repaint of GeoHelper's
     * geoSetTrackStyle draws the line anew (review plan 3b, minor 4).
     */
    @Test
    public void selectedPointsStayAboveLineAfterStyleChange(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "precise.gpx", preciseTrackGpx(10));
        show(robot, controller, file);
        waitFor("line on the map", () -> polylines() == 1);
        final GPXTrack track = file.getGPXTracks().get(0);
        final List<GPXWaypoint> points = track.getGPXTrackSegments().get(0).getGPXWaypoints();
        robot.interact(() -> TrackMap.getInstance().setSelectedGPXWaypoints(List.of(points.get(3), points.get(5)), false, false, false));

        robot.interact(() -> {
            setStyle(track, Color.BLUE, 12, 0.4, LineStyle.Linecap.Butt);
            TrackMap.getInstance().updateLineStyle(track);
        });

        Assertions.assertEquals("true", jsString(circleOnTop(points.get(3).getLatitude())), "selected point 3");
        Assertions.assertEquals("true", jsString(circleOnTop(points.get(5).getLatitude())), "selected point 5");
    }

    /**
     * TrackMap forgets the start and end markers of what it showed before - it kept the waypoints of all items ever
     * shown, also of closed files (review plan 3b, minor 2).
     */
    @Test
    public void startEndMarkersForgottenOnNewItem(final FxRobot robot) throws TimeoutException, IOException, ReflectiveOperationException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "items.gpx", itemsGpx());
        final java.lang.reflect.Field field = TrackMap.class.getDeclaredField("markers");
        field.setAccessible(true);
        final java.util.Map<?, ?> markers = (java.util.Map<?, ?>) field.get(TrackMap.getInstance());

        show(robot, controller, file);
        waitFor("lines on the map", () -> polylines() == 3);
        final int shown = MapTestSupport.fx(markers::size);
        // route and two segments: start and end each
        Assertions.assertEquals(6, shown);

        show(robot, controller, file.getGPXTracks().get(0).getGPXTrackSegments().get(0));
        waitFor("one line on the map", () -> polylines() == 1);
        Assertions.assertEquals(2, (int) MapTestSupport.fx(markers::size));
    }

    // JavaScript: the circle at this latitude
    private static String circleAt(final double latitude) {
        return "(function() { var r; myMap.eachLayer(function(l) { if (l instanceof L.CircleMarker && Math.abs(l.getLatLng().lat - "
                + latitude + ") < 1e-9) { r = l; } }); return r; })()";
    }

    // JavaScript: whether the canvas gives a mouse event at the circle's center to the circle - Leaflet's canvas hands it
    // to the last layer drawn that contains the point (Canvas._onClick)
    private static String circleOnTop(final double latitude) {
        return "(function() { var c = " + circleAt(latitude) + "; var r = myMap.options.renderer; var p = myMap.latLngToLayerPoint(c.getLatLng());"
                + " var top = null; for (var o = r._drawFirst; o; o = o.next) { if (o.layer.options.interactive && o.layer._containsPoint(p)) { top = o.layer; } }"
                + " return String(top === c); })()";
    }

    /**
     * How long a large file takes until it is on the map - only printed, measured before and after plan 3b.
     */
    @Test
    public void largeFileTiming(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final StringBuilder gpx = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
                """);
        for (int i = 0; i < 500; i++) {
            gpx.append(String.format(Locale.US, "  <wpt lat=\"%.6f\" lon=\"%.6f\"><name>W%d</name></wpt>%n", 47.0 + (i % 25) * 0.002, 11.0 + (i / 25) * 0.002, i));
        }
        gpx.append("  <trk><name>T</name>\n    <trkseg>\n");
        for (int i = 0; i < 5000; i++) {
            gpx.append(String.format(Locale.US, "      <trkpt lat=\"%.6f\" lon=\"%.6f\"/>%n", 47.0 + i * 0.00001, 11.0 + i * 0.00001));
        }
        gpx.append("    </trkseg>\n  </trk>\n</gpx>\n");
        final GPXFile file = loadGpx(robot, controller, folder, "large.gpx", gpx.toString());

        final long start = System.nanoTime();
        show(robot, controller, file);
        // 500 file waypoints + start and end marker of the track
        waitFor("everything on the map", () -> polylines() == 1 && countLayers("l instanceof L.Marker") == 502);
        System.out.println("TIMING setGPXWaypoints " + (System.nanoTime() - start) / 1_000_000);
        Assertions.assertNotNull(js("myMap"));
    }
}
