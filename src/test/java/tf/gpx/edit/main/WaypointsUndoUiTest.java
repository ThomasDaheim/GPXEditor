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
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.scene.control.Button;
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
import tf.gpx.edit.actions.UpdateInformation;
import tf.gpx.edit.algorithms.InterpolationParameter;
import tf.gpx.edit.algorithms.WaypointInterpolation;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXTrackSegment;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.values.EditGPXWaypoints;
import tf.gpx.edit.values.SplitValue;
import tf.helper.doundo.DoUndoManager;

/**
 * Changes of waypoints and items in several files at once: one undo step per file (plan 5b).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class WaypointsUndoUiTest {
    private static final String HEADER = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
            """;
    private static final String GPX = HEADER + """
              <trk><name>T</name><trkseg>
                <trkpt lat="46.50" lon="11.5"><ele>1</ele><time>2026-06-01T10:00:00Z</time><name>P1</name></trkpt>
                <trkpt lat="46.51" lon="11.5"><ele>2</ele><time>2026-06-01T10:10:00Z</time><name>P2</name></trkpt>
                <trkpt lat="46.52" lon="11.5"><ele>3</ele><time>2026-06-01T10:30:00Z</time><name>P3</name></trkpt>
                <trkpt lat="46.53" lon="11.5"><ele>4</ele><time>2026-06-01T10:40:00Z</time><name>P4</name></trkpt>
              </trkseg></trk>
            </gpx>
            """;
    private static final String PLAIN_GPX = HEADER + """
              <trk><trkseg>
                <trkpt lat="46.50" lon="11.5"/>
                <trkpt lat="46.51" lon="11.5"/>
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

    private static List<GPXWaypoint> points(final GPXFile file) {
        return file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints();
    }

    private static List<String> names(final GPXFile file) {
        return points(file).stream().map(GPXWaypoint::getName).toList();
    }

    private static List<String> times(final List<GPXWaypoint> waypoints) {
        return waypoints.stream().map((waypoint) -> waypoint.getDate().toInstant().toString().substring(11, 16)).toList();
    }

    private static List<GPXMeasurable> selected(final FxRobot robot) {
        return UndoTestSupport.fileList(robot).getSelectionModel().getSelectedItems().stream().map(TreeItem::getValue).toList();
    }

    private static void run(final FxRobot robot, final Runnable change) {
        robot.interact(change);
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitForFxEvents();
    }

    private String saved(final GPXFile file) throws IOException {
        final Path path = folder.resolve("saved.xml");
        Assertions.assertTrue(MapTestSupport.fx(() -> file.writeToFile(path.toFile())));
        return Files.readString(path);
    }

    private List<GPXFile> loadTwo(final FxRobot robot, final GPXEditor controller, final String gpx) throws IOException {
        final List<GPXFile> files = List.of(MapTestSupport.loadGpx(robot, controller, folder, "a.gpx", gpx),
                MapTestSupport.loadGpx(robot, controller, folder, "b.gpx", gpx));
        UndoTestSupport.select(robot, files.get(0), files.get(1));
        return files;
    }

    private static void assertOneStepEach(final List<GPXFile> files) {
        Assertions.assertEquals(List.of(1, 1), files.stream().map(WaypointsUndoUiTest::steps).toList(), "one step per file");
    }

    @Test
    public void deletePointsOfTwoFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final List<GPXFile> files = loadTwo(robot, controller, GPX);
        final GPXFile first = files.get(0);
        final GPXFile second = files.get(1);
        final List<GPXWaypoint> firstPoints = new ArrayList<>(points(first));

        run(robot, () -> controller.deleteWaypoints(List.of(points(first).get(0), points(first).get(2), points(second).get(1), points(second).get(3))));
        assertOneStepEach(files);
        Assertions.assertEquals(List.of("P2", "P4"), names(first));
        Assertions.assertEquals(List.of("P1", "P3"), names(second));

        UndoTestSupport.select(robot, second);
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of("P1", "P2", "P3", "P4"), names(second));
        Assertions.assertEquals(List.of("P2", "P4"), names(first));

        UndoTestSupport.select(robot, first);
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(firstPoints, points(first));
    }

    @Test
    public void editPointsOfTwoFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final List<GPXFile> files = loadTwo(robot, controller, GPX);
        final GPXFile first = files.get(0);
        final GPXFile second = files.get(1);
        final GPXWaypoint other = points(second).get(2);
        final List<GPXWaypoint> edited = Stream.concat(points(first).subList(0, 3).stream(), Stream.of(other)).toList();
        // what the dialog returns
        final GPXWaypoint datapoint = points(first).get(0).cloneMe(false);
        datapoint.setName(EditGPXWaypoints.KEEP_MULTIPLE_VALUES);
        datapoint.setDescription("x");
        datapoint.setDate(Date.from(Instant.parse("2026-06-01T11:00:00Z")));

        run(robot, () -> controller.setWaypointInformation(edited, datapoint));
        assertOneStepEach(files);
        edited.forEach((point) -> Assertions.assertEquals("x", point.getDescription()));
        Assertions.assertEquals(List.of("11:00", "11:10", "11:30", "11:30"), times(edited));
        Assertions.assertEquals(List.of("P1", "P2", "P3", "P3"), edited.stream().map(GPXWaypoint::getName).toList());
        // more values are set for a single point only
        Assertions.assertEquals(46.52, other.getLatitude());
        Assertions.assertEquals(3.0, other.getElevation());

        UndoTestSupport.select(robot, second);
        UndoTestSupport.undo(robot, controller);
        Assertions.assertNull(other.getDescription());
        Assertions.assertEquals(List.of("11:00", "11:10", "11:30", "10:30"), times(edited));
        UndoTestSupport.select(robot, first);
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of("10:00", "10:10", "10:30", "10:30"), times(edited));
        UndoTestSupport.redo(robot, controller);
        Assertions.assertEquals(List.of("11:00", "11:10", "11:30", "10:30"), times(edited));
        Assertions.assertEquals("x", edited.get(0).getDescription());
    }

    @Test
    public void interpolateAcrossFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final List<GPXFile> files = loadTwo(robot, controller, GPX);
        final List<GPXWaypoint> all = files.stream().flatMap((file) -> points(file).stream()).toList();
        robot.interact(() -> {
            // only the first and the last one have a time
            all.subList(1, 7).forEach((point) -> point.setDate(null));
            points(files.get(1)).forEach((point) -> point.setLatitude(point.getLatitude() + 0.1));
            all.get(7).setDate(Date.from(Instant.parse("2026-06-01T12:00:00Z")));
        });
        final List<GPXWaypoint> expected = all.stream().map((point) -> point.<GPXWaypoint>cloneMe(false)).toList();
        final InterpolationParameter parameter = InterpolationParameter.fromGPXWaypoints(all, UpdateInformation.DATE);
        WaypointInterpolation.apply(expected, null, parameter);

        run(robot, () -> controller.interpolateWaypointInformation(all, parameter));
        assertOneStepEach(files);
        Assertions.assertEquals(times(expected), times(all));

        UndoTestSupport.select(robot, files.get(1));
        UndoTestSupport.undo(robot, controller);
        Assertions.assertNull(all.get(4).getDate());
        Assertions.assertEquals(times(expected.subList(0, 4)), times(all.subList(0, 4)));
        UndoTestSupport.redo(robot, controller);
        Assertions.assertEquals(times(expected), times(all));
    }

    @Test
    public void undoKeepsMissingValues(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "plain.gpx", PLAIN_GPX);
        UndoTestSupport.select(robot, file);
        final String before = saved(file);
        final GPXWaypoint datapoint = points(file).get(0).cloneMe(false);
        datapoint.setName("new");
        datapoint.setElevation(5);
        datapoint.setDate(Date.from(Instant.parse("2026-06-01T11:00:00Z")));

        run(robot, () -> controller.setWaypointInformation(List.copyOf(points(file)), datapoint));
        run(robot, () -> controller.setWaypointInformation(List.of(points(file).get(0)), datapoint));
        Assertions.assertEquals(5.0, points(file).get(0).getElevation());
        Assertions.assertNotEquals(before, saved(file));

        UndoTestSupport.undo(robot, controller);
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(before, saved(file));
    }

    @Test
    public void attributesOfTwoFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final List<GPXFile> files = loadTwo(robot, controller, GPX);

        run(robot, () -> controller.updateLineItemInformation(List.of(points(files.get(0)).get(0), points(files.get(1)).get(1)), UpdateInformation.NAME, null, true));
        assertOneStepEach(files);
        Assertions.assertNull(points(files.get(1)).get(1).getName());

        UndoTestSupport.select(robot, files.get(1));
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of("P1", "P2", "P3", "P4"), names(files.get(1)));
        Assertions.assertNull(points(files.get(0)).get(0).getName());
    }

    @Test
    public void invertConvertSplitInTwoFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final List<GPXFile> files = loadTwo(robot, controller, GPX);
        final GPXFile first = files.get(0);
        final GPXFile second = files.get(1);
        final List<String> inverted = List.of("P4", "P3", "P2", "P1");

        UndoTestSupport.select(robot, first.getGPXTracks().get(0), second.getGPXTracks().get(0));
        run(robot, () -> controller.invertItems(null));
        assertOneStepEach(files);
        Assertions.assertEquals(List.of(inverted, inverted), files.stream().map(WaypointsUndoUiTest::names).toList());
        UndoTestSupport.undo(robot, controller);
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(List.of("P1", "P2", "P3", "P4"), names(second));
        Assertions.assertEquals(inverted, names(first));
        UndoTestSupport.redo(robot, controller);

        UndoTestSupport.select(robot, first.getGPXTracks().get(0), second.getGPXTracks().get(0));
        run(robot, () -> controller.convertItems(null));
        Assertions.assertEquals(List.of(2, 2), files.stream().map(WaypointsUndoUiTest::steps).toList());
        Assertions.assertEquals(List.of(1, 1), files.stream().map((file) -> file.getGPXRoutes().size()).toList());
        UndoTestSupport.select(robot, second);
        UndoTestSupport.undo(robot, controller);
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(1, second.getGPXTracks().size());
        Assertions.assertEquals(0, first.getGPXTracks().size());
        UndoTestSupport.select(robot, first);
        UndoTestSupport.undo(robot, controller);
        WaitForAsyncUtils.waitForFxEvents();

        final GPXTrack firstTrack = first.getGPXTracks().get(0);
        final GPXTrack secondTrack = second.getGPXTracks().get(0);
        final List<GPXMeasurable> segments = List.of(firstTrack.getGPXTrackSegments().get(0), secondTrack.getGPXTrackSegments().get(0));
        UndoTestSupport.select(robot, segments.get(0), segments.get(1));
        // points are 1.1 km apart
        run(robot, () -> controller.splitMeasurables(segments, new SplitValue(SplitValue.SplitType.SplitByDistance, 2000)));
        Assertions.assertEquals(List.of(2, 2), files.stream().map(WaypointsUndoUiTest::steps).toList());
        Assertions.assertEquals(2, firstTrack.getGPXTrackSegments().size());
        Assertions.assertEquals(Stream.concat(firstTrack.getGPXTrackSegments().stream(), secondTrack.getGPXTrackSegments().stream()).toList(), selected(robot),
                "the new parts are selected");
        // without selecting anything else
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of(segments.get(1)), secondTrack.getGPXTrackSegments());
        Assertions.assertEquals(2, firstTrack.getGPXTrackSegments().size());
    }

    @Test
    public void undoSplitWithTrackSelected(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "split.gpx", GPX);
        final GPXTrack track = file.getGPXTracks().get(0);
        final GPXTrackSegment segment = track.getGPXTrackSegments().get(0);
        UndoTestSupport.select(robot, track, segment);

        run(robot, () -> controller.splitMeasurables(List.of(track, segment), new SplitValue(SplitValue.SplitType.SplitByDistance, 2000)));
        Assertions.assertEquals(2, track.getGPXTrackSegments().size());

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of(segment), track.getGPXTrackSegments());
        Assertions.assertSame(track, segment.getParent());

        // nothing to split
        run(robot, () -> controller.splitMeasurables(List.of(segment), new SplitValue(SplitValue.SplitType.SplitByDistance, 20000)));
        Assertions.assertEquals(List.of(segment), track.getGPXTrackSegments());
        Assertions.assertEquals(0, steps(file));
    }

    private static List<GPXWaypoint> allPoints(final GPXFile file) {
        return List.copyOf(file.getCombinedGPXWaypoints(null));
    }

    private static TableView<GPXWaypoint> waypointList(final FxRobot robot) {
        return robot.lookup("#gpxTrackList").query();
    }

    @Test
    public void replaceByCenterIsOneStep(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final StringBuilder gpx = new StringBuilder(HEADER).append("<trk><name>T</name>");
        for (int segment = 0; segment < 2; segment++) {
            gpx.append("<trkseg>");
            for (int i = 0; i < 5; i++) {
                gpx.append("<trkpt lat=\"").append(46.5 + segment * 0.1 + i * 0.0001).append("\" lon=\"11.5\"/>");
            }
            gpx.append("</trkseg>");
        }
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "center.gpx", gpx.append("</trk></gpx>").toString());
        UndoTestSupport.select(robot, file);
        final List<GPXWaypoint> before = allPoints(file);

        robot.interact(() -> waypointList(robot).getSelectionModel().selectAll());
        run(robot, controller::replaceByCenter);
        file.getGPXTracks().get(0).getGPXTrackSegments().forEach((segment) -> 
                Assertions.assertTrue(segment.getGPXWaypoints().size() < 5, "points left " + segment.getGPXWaypoints().size()));
        Assertions.assertEquals(1, steps(file));

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(before, allPoints(file));
        Assertions.assertEquals(before, List.copyOf(waypointList(robot).getItems()));
    }

    @Test
    public void stationariesAreOneStep(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        GPXEditorPreferences.CLUSTER_RADIUS.put(50.0);
        GPXEditorPreferences.CLUSTER_COUNT.put(30);
        GPXEditorPreferences.CLUSTER_DURATION.put(15);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "stationaries.gpx",
                Files.readString(Path.of("src/test/resources/testalgorithms.gpx")));
        UndoTestSupport.select(robot, file.getGPXTracks().get(0), file.getGPXTracks().get(1));
        final List<GPXWaypoint> before = allPoints(file);

        UndoTestSupport.runAlgorithm(robot, "Find Stationaries", false);
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertTrue(allPoints(file).size() < before.size(), "points are removed");
        Assertions.assertEquals(1, steps(file));

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(before, allPoints(file));
    }

    /**
     * While the file is removed the list reports selected rows without an item - this was a NullPointerException before.
     */
    @Test
    public void closeFileWithSelectedTracks(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "close.gpx",
                Files.readString(Path.of("src/test/resources/testalgorithms.gpx")));
        UndoTestSupport.select(robot, file.getGPXTracks().get(0), file.getGPXTracks().get(1));

        run(robot, () -> controller.closeFile(file));
        Assertions.assertEquals(0, waypointList(robot).getItems().size());
    }

    // number of points of each line on the map
    private static String pointsOnMap() {
        return MapTestSupport.jsString("Object.keys(geoTracks).map(function(id) { return geoTrackLines(id).reduce(function(sum, l) {"
                + " return sum + l.getLatLngs().length; }, 0); }).join(' ')");
    }

    @Test
    public void undoOfReduceRedrawsMap(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final StringBuilder gpx = new StringBuilder(HEADER);
        for (int track = 0; track < 2; track++) {
            gpx.append("<trk><name>T").append(track).append("</name><trkseg>");
            for (int i = 0; i < 6; i++) {
                gpx.append("<trkpt lat=\"").append(46.5 + i * 0.01).append("\" lon=\"").append(11.5 + track * 0.1).append("\"/>");
            }
            gpx.append("</trkseg></trk>");
        }
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "reduce.gpx", gpx.append("</gpx>").toString());
        UndoTestSupport.select(robot, file);
        MapTestSupport.waitFor("both tracks on the map", () -> "6 6".equals(pointsOnMap()));

        UndoTestSupport.runAlgorithm(robot, "Reduce", false);
        MapTestSupport.waitFor("reduced tracks on the map", () -> "2 2".equals(pointsOnMap()));
        Assertions.assertEquals(1, steps(file));

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(12, allPoints(file).size());
        MapTestSupport.waitFor("both tracks again", () -> "6 6".equals(pointsOnMap()));
        Assertions.assertEquals(12, waypointList(robot).getItems().size());

        UndoTestSupport.redo(robot, controller);
        MapTestSupport.waitFor("reduced again", () -> "2 2".equals(pointsOnMap()));
    }

    // edits the text of the link in the dialog and closes it with this button
    private static void editLink(final FxRobot robot, final GPXEditor controller, final GPXWaypoint waypoint, final String text, final String button) {
        Platform.runLater(() -> controller.editGPXWaypoints(new ArrayList<>(List.of(waypoint))));
        final EditGPXWaypoints dialog = EditGPXWaypoints.getInstance();
        MapTestSupport.waitFor("dialog", dialog::isShowing);
        UndoTestSupport.editLinkText(robot, UndoTestSupport.linkTable(dialog.getScene().getRoot()), text);
        run(robot, () -> dialog.getScene().getRoot().lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast).
                filter((t) -> button.equals(t.getText())).findFirst().orElseThrow().fire());
        MapTestSupport.waitFor("closed dialog", () -> !dialog.isShowing());
    }

    @Test
    public void editedLinkComesBack(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "a.gpx", 
                GPX.replace("<name>P1</name>", "<name>P1</name><link href=\"h\"><text>old</text></link>"));
        UndoTestSupport.select(robot, file);
        final GPXWaypoint waypoint = points(file).get(0);

        editLink(robot, controller, waypoint, "new", "Cancel");
        Assertions.assertEquals(List.of("old"), UndoTestSupport.texts(waypoint.getLinks()));
        Assertions.assertEquals(0, steps(file));

        editLink(robot, controller, waypoint, "new", "Save Properties");
        Assertions.assertEquals(List.of("new"), UndoTestSupport.texts(waypoint.getLinks()));
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of("old"), UndoTestSupport.texts(waypoint.getLinks()));
        UndoTestSupport.redo(robot, controller);
        Assertions.assertEquals(List.of("new"), UndoTestSupport.texts(waypoint.getLinks()));
    }

    /**
     * Shift and click also selects the tracks between two files - their points are shown with the file already.
     */
    @Test
    public void pointsOfFileAndItsTrackAreShownOnce(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final List<GPXFile> files = loadTwo(robot, controller, GPX);
        final TableView<GPXWaypoint> list = robot.lookup("#gpxTrackList").query();

        UndoTestSupport.select(robot, files.get(0), files.get(0).getGPXTracks().get(0), files.get(1));
        Assertions.assertEquals(Stream.concat(points(files.get(0)).stream(), points(files.get(1)).stream()).toList(), List.copyOf(list.getItems()));

        // different tracks are still shown both
        UndoTestSupport.select(robot, files.get(0).getGPXTracks().get(0), files.get(1).getGPXTracks().get(0));
        Assertions.assertEquals(8, list.getItems().size());
    }
}
