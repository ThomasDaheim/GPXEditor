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
import static tf.gpx.edit.main.MapTestSupport.countLayers;
import static tf.gpx.edit.main.MapTestSupport.js;
import static tf.gpx.edit.main.MapTestSupport.jsString;
import static tf.gpx.edit.main.MapTestSupport.loadGpx;
import static tf.gpx.edit.main.MapTestSupport.polylines;
import static tf.gpx.edit.main.MapTestSupport.show;
import static tf.gpx.edit.main.MapTestSupport.waitFor;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.viewer.TrackMap;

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
