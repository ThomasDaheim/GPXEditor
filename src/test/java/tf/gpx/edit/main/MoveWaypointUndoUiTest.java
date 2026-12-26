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
import java.util.concurrent.TimeoutException;
import javafx.stage.Stage;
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
import static tf.gpx.edit.main.MapTestSupport.js;
import static tf.gpx.edit.main.MapTestSupport.jsInt;
import static tf.gpx.edit.main.MapTestSupport.jsString;
import static tf.gpx.edit.main.MapTestSupport.loadGpx;
import static tf.gpx.edit.main.MapTestSupport.polylines;
import static tf.gpx.edit.main.MapTestSupport.show;
import static tf.gpx.edit.main.MapTestSupport.waitFor;
import tf.gpx.edit.helper.LatLonElev;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.viewer.TrackMap;

/**
 * Dragging a waypoint on the map can be undone, the map follows undo and redo of moved points (plan 5, task 3).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class MoveWaypointUndoUiTest {
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <wpt lat="47.005" lon="10.995"><ele>815.0</ele><name>W1</name></wpt>
              <trk><name>T</name><trkseg>
                <trkpt lat="47.000" lon="11.000"><ele>801.0</ele></trkpt>
                <trkpt lat="47.001" lon="11.000"><ele>802.0</ele></trkpt>
                <trkpt lat="47.002" lon="11.000"><ele>803.0</ele></trkpt>
                <trkpt lat="47.003" lon="11.000"><ele>804.0</ele></trkpt>
              </trkseg></trk>
            </gpx>
            """;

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

    private GPXFile showFile(final FxRobot robot, final GPXEditor controller) throws IOException {
        final GPXFile file = loadGpx(robot, controller, folder, "move.gpx", GPX);
        show(robot, controller, file);
        waitFor("line on the map", () -> polylines() == 1);
        return file;
    }

    // "lat/lon" of the first point of the line
    private static String lineStart() {
        return jsString("(function() { var r; myMap.eachLayer(function(l) { if (l instanceof L.Polyline && !(l instanceof L.Polygon)) { r = l; } });"
                + " var p = r.getLatLngs(); p = Array.isArray(p[0]) ? p[0][0] : p[0]; return p.lat + '/' + p.lng; })()");
    }

    // ids of the shown markers of this class
    private static String ids(final String type) {
        return "Object.keys(geoMarkers).filter(function(k) { return geoMarkers[k] instanceof " + type + " && myMap.hasLayer(geoMarkers[k]); })";
    }

    private static String position(final String id) {
        return jsString("(function() { var p = geoMarkers['" + id + "'].getLatLng(); return p.lat + '/' + p.lng; })()");
    }

    // id of the only marker of this class at this position
    private static String idAt(final String type, final String position) {
        final String found = ids(type) + ".filter(function(k) { var p = geoMarkers[k].getLatLng(); return p.lat + '/' + p.lng === '" + position + "'; })";
        Assertions.assertEquals(1, jsInt(found + ".length"), "markers at " + position);
        return jsString(found + "[0]");
    }

    private static void drag(final String id, final double latitude, final double longitude) {
        js("jscallback.markerMoved('" + id + "', " + latitude + ", " + longitude + ");");
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void assertPoint(final GPXWaypoint waypoint, final double latitude, final double longitude, final double elevation) {
        Assertions.assertEquals(latitude, waypoint.getLatitude(), 1e-9);
        Assertions.assertEquals(longitude, waypoint.getLongitude(), 1e-9);
        Assertions.assertEquals(elevation, waypoint.getElevation(), 1e-9);
    }

    @Test
    public void undoMovesFileWaypointBack(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXWaypoint waypoint = showFile(robot, controller).getGPXWaypoints().get(0);
        final String marker = idAt("L.Marker", "47.005/10.995");

        drag(marker, 47.5, 11.5);
        assertPoint(waypoint, 47.5, 11.5, 815.0);

        UndoTestSupport.undo(robot, controller);
        assertPoint(waypoint, 47.005, 10.995, 815.0);
        Assertions.assertEquals("47.005/10.995", position(marker));

        UndoTestSupport.redo(robot, controller);
        assertPoint(waypoint, 47.5, 11.5, 815.0);
        Assertions.assertEquals("47.5/11.5", position(marker));
    }

    @Test
    public void undoMovesTrackPointBack(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXWaypoint first = showFile(robot, controller).getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints().get(0);
        robot.interact(() -> TrackMap.getInstance().setSelectedGPXWaypoints(List.of(first), false, false, false));
        final String circle = idAt("L.CircleMarker", "47/11");
        final String start = idAt("L.Marker", "47/11");

        drag(circle, 47.01, 11.01);
        for (String place : List.of(position(circle), position(start), lineStart())) {
            Assertions.assertEquals("47.01/11.01", place);
        }

        UndoTestSupport.undo(robot, controller);
        assertPoint(first, 47.0, 11.0, 801.0);
        for (String place : List.of(position(circle), position(start), lineStart())) {
            Assertions.assertEquals("47/11", place);
        }

        UndoTestSupport.redo(robot, controller);
        assertPoint(first, 47.01, 11.01, 801.0);
        for (String place : List.of(position(circle), position(start), lineStart())) {
            Assertions.assertEquals("47.01/11.01", place);
        }
    }

    @Test
    public void undoSmoothRedrawsLine(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final List<GPXWaypoint> points = showFile(robot, controller).getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints();
        final List<LatLonElev> moved = points.stream()
                .map((point) -> new LatLonElev(point.getLatitude() + 1, point.getLongitude() + 1, point.getElevation())).toList();

        robot.interact(() -> controller.updateWaypointLatLonElev(points, moved));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals("48/12", lineStart());

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals("47/11", lineStart());
    }
}