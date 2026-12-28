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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;
import javafx.scene.control.TableView;
import javafx.scene.control.TreeItem;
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
import tf.gpx.edit.helper.LatLonElev;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem.GPXLineItemType;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXRoute;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXTrackSegment;
import tf.gpx.edit.items.GPXWaypoint;
import tf.helper.doundo.DoUndoManager;

/**
 * Undo and redo of new tracks, routes and segments, of "Split below" and of routes made of waypoints (plan 5b).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class NewItemsUndoUiTest {
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <rte><name>R</name>
                <rtept lat="46.60" lon="11.5"/>
                <rtept lat="46.61" lon="11.5"/>
                <rtept lat="46.62" lon="11.5"/>
                <rtept lat="46.63" lon="11.5"/>
              </rte>
              <trk><name>T</name><trkseg>
                <trkpt lat="46.50" lon="11.5"/>
                <trkpt lat="46.51" lon="11.5"/>
                <trkpt lat="46.52" lon="11.5"/>
                <trkpt lat="46.53" lon="11.5"/>
              </trkseg><trkseg>
                <trkpt lat="46.54" lon="11.5"/>
                <trkpt lat="46.55" lon="11.5"/>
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

    private static int steps(final GPXFile file) {
        return DoUndoManager.getInstance().getUndoStackSize(file.getUndoKey());
    }

    private static List<GPXMeasurable> selected(final FxRobot robot) {
        return UndoTestSupport.fileList(robot).getSelectionModel().getSelectedItems().stream().map(TreeItem::getValue).toList();
    }

    private static List<GPXMeasurable> rows(final FxRobot robot, final GPXFile file) {
        return UndoTestSupport.fileList(robot).getRoot().getChildren().stream().filter((item) -> item.getValue() == file).
                flatMap((item) -> item.getChildren().stream()).map(TreeItem::getValue).toList();
    }

    private static TableView<GPXWaypoint> waypointList(final FxRobot robot) {
        return robot.lookup("#gpxTrackList").query();
    }

    private static void run(final FxRobot robot, final Runnable change) {
        robot.interact(change);
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    public void newTrackRouteAndSegment(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "new.gpx", GPX);
        final GPXTrack track = file.getGPXTracks().get(0);
        final GPXRoute route = file.getGPXRoutes().get(0);
        UndoTestSupport.select(robot, file);

        UndoTestSupport.fireMenu(robot, file, "New...", "Track");
        Assertions.assertEquals(1, steps(file));
        final GPXTrack newTrack = file.getGPXTracks().get(1);
        Assertions.assertEquals("New Track", newTrack.getName());
        Assertions.assertEquals(List.of(track, newTrack, route), rows(robot, file), "tracks above routes");
        Assertions.assertEquals(List.of(file), selected(robot));
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of(track, route), rows(robot, file));
        UndoTestSupport.redo(robot, controller);
        Assertions.assertSame(newTrack, file.getGPXTracks().get(1));

        UndoTestSupport.fireMenu(robot, file, "New...", "Route");
        Assertions.assertEquals(2, steps(file));
        Assertions.assertEquals("New Route", file.getGPXRoutes().get(1).getName());
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of(route), file.getGPXRoutes());

        UndoTestSupport.select(robot, track);
        UndoTestSupport.fireMenu(robot, track, "New Tracksegment");
        Assertions.assertEquals(3, track.getGPXTrackSegments().size());
        final GPXTrackSegment newSegment = track.getGPXTrackSegments().get(2);
        Assertions.assertEquals(List.of(track), selected(robot));
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(2, track.getGPXTrackSegments().size());
        UndoTestSupport.redo(robot, controller);
        Assertions.assertSame(newSegment, track.getGPXTrackSegments().get(2));
    }

    @Test
    public void newItemInOtherFile(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile first = MapTestSupport.loadGpx(robot, controller, folder, "a.gpx", GPX);
        final GPXFile second = MapTestSupport.loadGpx(robot, controller, folder, "b.gpx", GPX);
        UndoTestSupport.select(robot, first, second);

        run(robot, () -> controller.addNewItem(first, GPXLineItemType.GPXTrack));
        Assertions.assertEquals(2, first.getGPXTracks().size());
        Assertions.assertEquals(2, selected(robot).size());

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(1, first.getGPXTracks().size());
    }

    @Test
    public void splitSegmentAndRoute(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "split.gpx", GPX);
        UndoTestSupport.select(robot, file);
        WaitForAsyncUtils.waitForFxEvents();
        final int lines = MapTestSupport.polylines();
        final GPXTrack track = file.getGPXTracks().get(0);
        final GPXTrackSegment segment = track.getGPXTrackSegments().get(0);
        final GPXRoute route = file.getGPXRoutes().get(0);
        final List<GPXWaypoint> points = new ArrayList<>(segment.getGPXWaypoints());
        final List<GPXWaypoint> routePoints = new ArrayList<>(route.getGPXWaypoints());

        run(robot, () -> controller.splitBelow(points.get(1)));
        Assertions.assertEquals(1, steps(file));
        Assertions.assertEquals(3, track.getGPXTrackSegments().size());
        Assertions.assertEquals(points.subList(0, 2), segment.getGPXWaypoints());
        Assertions.assertEquals(points.subList(2, 4), track.getGPXTrackSegments().get(1).getGPXWaypoints());
        Assertions.assertEquals(lines + 1, MapTestSupport.polylines());
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(points, segment.getGPXWaypoints());
        Assertions.assertEquals(2, track.getGPXTrackSegments().size());
        MapTestSupport.waitFor("one line", () -> MapTestSupport.polylines() == lines);
        UndoTestSupport.redo(robot, controller);
        Assertions.assertEquals(points.subList(2, 4), track.getGPXTrackSegments().get(1).getGPXWaypoints());
        MapTestSupport.waitFor("two lines", () -> MapTestSupport.polylines() == lines + 1);
        UndoTestSupport.undo(robot, controller);

        run(robot, () -> controller.splitBelow(routePoints.get(1)));
        Assertions.assertEquals(1, steps(file));
        Assertions.assertEquals(2, file.getGPXRoutes().size());
        Assertions.assertEquals(routePoints.subList(2, 4), file.getGPXRoutes().get(1).getGPXWaypoints());
        MapTestSupport.waitFor("two routes", () -> MapTestSupport.polylines() == lines + 1);
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of(route), file.getGPXRoutes());
        Assertions.assertEquals(routePoints, route.getGPXWaypoints());
    }

    @Test
    public void splitShownSegment(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "split.gpx", GPX);
        final GPXTrack track = file.getGPXTracks().get(0);
        final GPXTrackSegment segment = track.getGPXTrackSegments().get(0);
        final List<GPXWaypoint> points = new ArrayList<>(segment.getGPXWaypoints());
        UndoTestSupport.select(robot, segment);

        run(robot, () -> controller.splitBelow(points.get(1)));
        Assertions.assertEquals(List.of(segment, track.getGPXTrackSegments().get(1)), selected(robot));
        Assertions.assertEquals(points, waypointList(robot).getItems());

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of(segment), selected(robot));
        Assertions.assertEquals(points, waypointList(robot).getItems());
    }

    @Test
    public void splitBelowLastPoint(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "split.gpx", GPX);
        final GPXTrack track = file.getGPXTracks().get(0);
        UndoTestSupport.select(robot, track);

        run(robot, () -> controller.splitBelow(track.getGPXTrackSegments().get(0).getGPXWaypoints().getLast()));
        Assertions.assertEquals(2, track.getGPXTrackSegments().size());
        Assertions.assertEquals(0, steps(file));
    }

    @Test
    public void routeFromPoints(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "route.gpx", GPX);
        final GPXTrackSegment segment = file.getGPXTracks().get(0).getGPXTrackSegments().get(0);
        UndoTestSupport.select(robot, segment);
        run(robot, () -> waypointList(robot).getSelectionModel().selectIndices(0, 1, 2));

        run(robot, controller::createRouteFromSelectedWaypoints);
        Assertions.assertEquals(1, steps(file));
        Assertions.assertEquals(2, file.getGPXRoutes().size());
        final GPXRoute route = file.getGPXRoutes().get(1);
        Assertions.assertEquals(3, route.getGPXWaypoints().size());

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(1, file.getGPXRoutes().size());
        UndoTestSupport.redo(robot, controller);
        Assertions.assertSame(route, file.getGPXRoutes().get(1));

        // the track keeps its own points
        run(robot, () -> controller.updateWaypointLatLonElev(List.of(route.getGPXWaypoints().get(0)), List.of(new LatLonElev(47.0, 12.0, 1.0))));
        Assertions.assertEquals(47.0, route.getGPXWaypoints().get(0).getLatitude());
        Assertions.assertEquals(46.5, segment.getGPXWaypoints().get(0).getLatitude());
    }
}
