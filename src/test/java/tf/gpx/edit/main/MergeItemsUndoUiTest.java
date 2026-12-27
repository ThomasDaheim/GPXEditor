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
import javafx.scene.control.TreeTableCell;
import javafx.scene.control.TreeTableRow;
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
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem.GPXLineItemData;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXRoute;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXTrackSegment;
import tf.gpx.edit.items.GPXWaypoint;
import static tf.gpx.edit.main.MapTestSupport.fx;
import static tf.gpx.edit.main.MapTestSupport.loadGpx;
import static tf.gpx.edit.main.MapTestSupport.waitFor;
import static tf.gpx.edit.main.UndoTestSupport.redo;
import static tf.gpx.edit.main.UndoTestSupport.select;
import static tf.gpx.edit.main.UndoTestSupport.undo;
import tf.helper.doundo.DoUndoManager;

/**
 * Merge Items and Delete Items show the new values at once and can be undone completely (finding at the check of plan 5).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class MergeItemsUndoUiTest {
    // two segments with 3 and 2 points, one minute from point to point
    private static final String TRACK = """
              <trk><name>%1$s</name><number>%2$d</number><trkseg>
                <trkpt lat="47.%2$d00" lon="11.000"><time>2026-12-0%2$dT10:00:00Z</time></trkpt>
                <trkpt lat="47.%2$d01" lon="11.000"><time>2026-12-0%2$dT10:01:00Z</time></trkpt>
                <trkpt lat="47.%2$d02" lon="11.000"><time>2026-12-0%2$dT10:02:00Z</time></trkpt>
              </trkseg><trkseg>
                <trkpt lat="47.%2$d10" lon="11.000"><time>2026-12-0%2$dT10:10:00Z</time></trkpt>
                <trkpt lat="47.%2$d11" lon="11.000"><time>2026-12-0%2$dT10:11:00Z</time></trkpt>
              </trkseg></trk>
            """;
    private static final String ROUTE = """
              <rte><name>%1$s</name><number>%2$d</number><rtept lat="46.%2$d90" lon="11.000"/><rtept lat="46.%2$d90" lon="11.010"/></rte>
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

    // file with meta data, two routes and four tracks, their names start with the prefix
    private GPXFile load(final FxRobot robot, final GPXEditor controller, final String prefix) throws IOException {
        final StringBuilder content = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<gpx version=\"1.1\" creator=\"test\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n<metadata><name>meta</name></metadata>\n");
        for (int i = 1; i <= 2; i++) {
            content.append(ROUTE.formatted(prefix + "R" + i, i));
        }
        for (int i = 1; i <= 4; i++) {
            content.append(TRACK.formatted(prefix + "T" + i, i));
        }
        final GPXFile file = loadGpx(robot, controller, folder, prefix + ".gpx", content.append("</gpx>\n").toString());
        robot.interact(file::resetHasUnsavedChanges);
        return file;
    }

    private static void mergeDelete(final FxRobot robot, final GPXEditor controller, final GPXEditor.MergeDeleteItems mergeOrDelete, final List<? extends GPXMeasurable> items) {
        select(robot, items.toArray(GPXMeasurable[]::new));
        robot.interact(() -> controller.mergeDeleteItems(new ArrayList<>(items), mergeOrDelete));
        WaitForAsyncUtils.waitForFxEvents();
    }
    private static void merge(final FxRobot robot, final GPXEditor controller, final List<? extends GPXMeasurable> items) {
        mergeDelete(robot, controller, GPXEditor.MergeDeleteItems.MERGE, items);
    }
    private static void delete(final FxRobot robot, final GPXEditor controller, final List<? extends GPXMeasurable> items) {
        mergeDelete(robot, controller, GPXEditor.MergeDeleteItems.DELETE, items);
    }

    // everything of the file that merge, delete and undo work on: names, points and parents, as part of the file
    private static List<String> model(final GPXFile file) {
        final List<String> result = new ArrayList<>();
        for (GPXTrack track : file.getGPXTracks()) {
            Assertions.assertSame(file, track.getParent(), track.getName());
            result.add(track.getNumber() + " " + track.getName() + " " + track.getGPXTrackSegments().stream().map((segment) -> {
                Assertions.assertSame(track, segment.getParent(), segment.getName());
                return points(segment);
            }).toList());
        }
        for (GPXRoute route : file.getGPXRoutes()) {
            Assertions.assertSame(file, route.getParent(), route.getName());
            result.add(route.getNumber() + " " + route.getName() + " " + points(route));
        }
        return result;
    }
    private static String points(final GPXMeasurable item) {
        final StringBuilder result = new StringBuilder();
        for (GPXWaypoint waypoint : item.getGPXWaypoints()) {
            Assertions.assertSame(item, waypoint.getParent(), item.getName());
            result.append(waypoint.getLatitude()).append(' ');
        }
        return result.toString().strip();
    }

    // same content in the tree: tracks and routes with the number of their segments
    private static void assertTree(final FxRobot robot, final GPXFile file) {
        final List<String> expected = new ArrayList<>();
        file.getGPXTracks().forEach((track) -> expected.add(track.getName() + " " + track.getGPXTrackSegments().size()));
        file.getGPXRoutes().forEach((route) -> expected.add(route.getName() + " 0"));
        Assertions.assertEquals(expected, fx(() -> UndoTestSupport.fileList(robot).getRoot().getChildren().stream()
                .filter((item) -> item.getValue() == file).flatMap((item) -> item.getChildren().stream())
                .filter((item) -> !item.getValue().isGPXMetadata())
                .map((item) -> item.getValue().getName() + " " + item.getChildren().size()).toList()));
    }

    // text on the screen, not the value behind it
    private static String shown(final FxRobot robot, final GPXMeasurable item, final String column) {
        return fx(() -> robot.lookup(".tree-table-cell").queryAllAs(TreeTableCell.class).stream()
                .filter((cell) -> cell.getTableRow() != null && cell.getTableRow().getItem() == item && cell.getTableRow().isVisible())
                .filter((cell) -> cell.getTableColumn() != null && column.equals(cell.getTableColumn().getId()))
                .map((cell) -> String.valueOf(cell.getText())).findFirst().orElse("not shown"));
    }
    private static boolean shownAsChanged(final FxRobot robot, final GPXMeasurable item) {
        return fx(() -> robot.lookup(".tree-table-row-cell").queryAllAs(TreeTableRow.class).stream()
                .anyMatch((row) -> row.getItem() == item && row.isVisible() && row.getStyleClass().contains("hasUnsavedChanges")));
    }
    private static void assertRow(final FxRobot robot, final GPXMeasurable item) {
        waitFor("name of " + item.getName(), () -> item.getName().equals(shown(robot, item, "nameGPXCol")));
        waitFor("length of " + item.getName(), () -> item.getDataAsString(GPXLineItemData.Length).equals(shown(robot, item, "lengthGPXCol")));
        waitFor("duration of " + item.getName(),
                () -> item.getDataAsString(GPXLineItemData.CumulativeDuration).equals(shown(robot, item, "durationGPXCol")));
        waitFor("mark of " + item.getName(), () -> item.hasUnsavedChanges() == shownAsChanged(robot, item));
    }

    private static int steps(final GPXFile file) {
        return DoUndoManager.getInstance().getUndoStackSize(file.getUndoKey());
    }

    // undo, redo and undo again - without selecting anything in between
    private static void assertUndoRedo(final FxRobot robot, final GPXEditor controller, final GPXFile file, final List<String> before) {
        final List<String> after = model(file);
        Assertions.assertNotEquals(before, after);
        assertTree(robot, file);
        Assertions.assertEquals(1, steps(file));
        for (int i = 0; i < 2; i++) {
            undo(robot, controller);
            Assertions.assertEquals(before, model(file));
            assertTree(robot, file);
            Assertions.assertEquals(0, steps(file));
            if (i == 0) {
                redo(robot, controller);
                Assertions.assertEquals(after, model(file));
                assertTree(robot, file);
            }
        }
    }

    @Test
    public void mergedTrackIsShownAtOnce(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final GPXTrack first = file.getGPXTracks().get(0);
        final GPXTrack second = file.getGPXTracks().get(1);
        final String length = first.getDataAsString(GPXLineItemData.Length);

        merge(robot, controller, List.of(second, file.getGPXTracks().get(2), file.getGPXTracks().get(3)));
        Assertions.assertEquals("Merged Track", second.getName());
        Assertions.assertEquals(6, second.getGPXTrackSegments().size());
        Assertions.assertNotEquals(length, second.getDataAsString(GPXLineItemData.Length));
        assertRow(robot, second);
        Assertions.assertTrue(second.hasUnsavedChanges());
        Assertions.assertFalse(first.hasUnsavedChanges(), "nothing changed here");
        assertRow(robot, first);

        undo(robot, controller);
        Assertions.assertEquals("AT2", second.getName());
        // the last rows are not visible
        assertRow(robot, first);
        assertRow(robot, second);
    }

    @Test
    public void mergeTracks(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        merge(robot, controller, List.copyOf(file.getGPXTracks()));
        Assertions.assertEquals(1, file.getGPXTracks().size());
        assertUndoRedo(robot, controller, file, before);
    }

    // the undo steps of plan 5 set the lists - after that the tree showed only the first track
    @Test
    public void mergeTracksAfterOtherUndo(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        robot.interact(() -> controller.insertMeasureablesAtPosition(file.getGPXTracks().get(0), List.of(file.getGPXTracks().get(2)),
                GPXEditor.RelativePosition.ABOVE, true));
        undo(robot, controller);
        Assertions.assertEquals(before, model(file));

        merge(robot, controller, List.copyOf(file.getGPXTracks()));
        assertUndoRedo(robot, controller, file, before);
    }

    // e.g. list sorted by another column
    @Test
    public void mergeTracksFromBottomToTop(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        merge(robot, controller, List.copyOf(file.getGPXTracks()).reversed());
        assertUndoRedo(robot, controller, file, before);
    }

    @Test
    public void mergeTracksTogetherWithTheirSegments(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        final List<GPXMeasurable> items = new ArrayList<>();
        file.getGPXTracks().forEach((track) -> {
            items.add(track);
            items.addAll(track.getGPXTrackSegments());
        });
        merge(robot, controller, items);
        Assertions.assertEquals(List.of(5, 5, 5, 5),
                file.getGPXTracks().get(0).getGPXTrackSegments().stream().map((segment) -> segment.getGPXWaypoints().size()).toList());
        assertUndoRedo(robot, controller, file, before);
    }

    @Test
    public void mergeSegments(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        final GPXTrackSegment segment = file.getGPXTracks().get(1).getGPXTrackSegments().get(0);
        merge(robot, controller, List.copyOf(file.getGPXTracks().get(1).getGPXTrackSegments()));
        Assertions.assertEquals(5, segment.getGPXWaypoints().size());
        assertRow(robot, segment);
        assertUndoRedo(robot, controller, file, before);
        assertRow(robot, segment);
    }

    @Test
    public void mergeRoutes(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        final GPXRoute route = file.getGPXRoutes().get(0);
        merge(robot, controller, List.copyOf(file.getGPXRoutes()));
        Assertions.assertEquals("Merged Route", route.getName());
        Assertions.assertEquals(4, route.getGPXWaypoints().size());
        assertRow(robot, route);
        assertUndoRedo(robot, controller, file, before);
        assertRow(robot, route);
    }

    @Test
    public void deleteTracksSegmentsAndRoutes(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        final GPXTrack second = file.getGPXTracks().get(1);
        delete(robot, controller, List.of(file.getGPXTracks().get(0), second.getGPXTrackSegments().get(0),
                file.getGPXTracks().get(3), file.getGPXTracks().get(3).getGPXTrackSegments().get(1), file.getGPXRoutes().get(0)));
        Assertions.assertEquals(List.of("AT2", "AT3"), file.getGPXTracks().stream().map(GPXTrack::getName).toList());
        Assertions.assertEquals(1, second.getGPXTrackSegments().size());
        Assertions.assertEquals(1, file.getGPXRoutes().size());
        assertRow(robot, second);
        assertUndoRedo(robot, controller, file, before);
        assertRow(robot, second);
    }

    @Test
    public void deleteMetadataAndTrack(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        delete(robot, controller, List.of(file.getGPXMetadata(), file.getGPXTracks().get(0)));
        Assertions.assertNull(file.getGPXMetadata());
        assertUndoRedo(robot, controller, file, before);
        Assertions.assertEquals("meta", file.getGPXMetadata().getName());
    }

    // undo works on the file of the selection - it has to be the changed one
    @Test
    public void undoInSecondFile(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile first = load(robot, controller, "A");
        final GPXFile second = load(robot, controller, "B");
        final List<String> before = model(second);
        final List<String> untouched = model(first);
        merge(robot, controller, List.copyOf(second.getGPXTracks()));
        assertUndoRedo(robot, controller, second, before);
        delete(robot, controller, List.of(second.getGPXTracks().get(0)));
        assertUndoRedo(robot, controller, second, before);
        Assertions.assertEquals(untouched, model(first));
    }

    // one selection in two files: one step in each of them
    @Test
    public void mergeInTwoFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile first = load(robot, controller, "A");
        final GPXFile second = load(robot, controller, "B");
        final List<String> beforeFirst = model(first);
        final List<String> beforeSecond = model(second);
        final List<GPXMeasurable> items = new ArrayList<>(first.getGPXTracks());
        items.addAll(second.getGPXTracks());
        merge(robot, controller, items);
        for (GPXFile file : List.of(first, second)) {
            Assertions.assertEquals(1, file.getGPXTracks().size());
            Assertions.assertEquals(1, steps(file));
            select(robot, file);
            undo(robot, controller);
        }
        Assertions.assertEquals(beforeFirst, model(first));
        Assertions.assertEquals(beforeSecond, model(second));
    }

    @Test
    public void segmentsOfTwoFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile first = load(robot, controller, "A");
        final GPXFile second = load(robot, controller, "B");
        for (GPXEditor.MergeDeleteItems mergeOrDelete : GPXEditor.MergeDeleteItems.values()) {
            final List<GPXMeasurable> items = new ArrayList<>();
            final List<List<String>> before = List.of(model(first), model(second));
            for (GPXFile file : List.of(first, second)) {
                items.addAll(file.getGPXTracks().get(0).getGPXTrackSegments());
            }
            mergeDelete(robot, controller, mergeOrDelete, items);
            final int left = GPXEditor.MergeDeleteItems.MERGE.equals(mergeOrDelete) ? 1 : 0;
            for (GPXFile file : List.of(first, second)) {
                Assertions.assertEquals(left, file.getGPXTracks().get(0).getGPXTrackSegments().size());
                select(robot, file);
                undo(robot, controller);
            }
            Assertions.assertEquals(before, List.of(model(first), model(second)));
        }
    }

    // ctrl+a selects the file as well
    @Test
    public void fileSelectedWithItsItems(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        final List<GPXMeasurable> items = new ArrayList<>(List.of(file));
        items.addAll(file.getGPXTracks());
        merge(robot, controller, items);
        Assertions.assertEquals(1, file.getGPXTracks().size());
        assertUndoRedo(robot, controller, file, before);

        // closed without changing it - a changed file would ask for saving
        robot.interact(file::resetHasUnsavedChanges);
        items.clear();
        items.add(file);
        items.addAll(file.getGPXTracks());
        delete(robot, controller, items);
        Assertions.assertTrue(fx(() -> UndoTestSupport.fileList(robot).getRoot().getChildren().isEmpty()), "closed");
        Assertions.assertEquals(before, model(file));
        Assertions.assertFalse(file.hasUnsavedChanges());
    }

    // ctrl+c, merge, ctrl+v: the clipboard has the track itself, it is copied when it is pasted
    @Test
    public void pasteAfterMerge(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        final GPXTrack copied = file.getGPXTracks().get(1);
        final GPXRoute copiedRoute = file.getGPXRoutes().get(1);
        final List<GPXMeasurable> items = new ArrayList<>(file.getGPXTracks());
        items.addAll(file.getGPXRoutes());
        merge(robot, controller, items);
        robot.interact(() -> controller.insertMeasureablesAtPosition(file, List.of(copied, copiedRoute), GPXEditor.RelativePosition.BELOW, false));
        final GPXTrack pasted = file.getGPXTracks().get(1);
        Assertions.assertEquals("AT2", pasted.getName());
        Assertions.assertEquals(List.of(3, 2), pasted.getGPXTrackSegments().stream().map((segment) -> segment.getGPXWaypoints().size()).toList());
        Assertions.assertEquals(2, file.getGPXRoutes().get(1).getGPXWaypoints().size());
        undo(robot, controller);
        undo(robot, controller);
        Assertions.assertEquals(before, model(file));
    }

    // renaming has no undo step yet
    @Test
    public void undoAfterRenamingTheMergedTrack(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "A");
        final List<String> before = model(file);
        merge(robot, controller, List.copyOf(file.getGPXTracks()));
        robot.interact(() -> file.getGPXTracks().get(0).setName("Tour"));
        undo(robot, controller);
        Assertions.assertEquals(before, model(file));
    }
}