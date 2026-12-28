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
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.DialogPane;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TreeTableRow;
import javafx.scene.input.DragEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.TransferMode;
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
import tf.gpx.edit.helper.GPXMeasurableView;
import tf.gpx.edit.helper.GPXWaypointView;
import tf.gpx.edit.helper.LatLonElev;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXRoute;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXTrackSegment;
import tf.gpx.edit.items.GPXWaypoint;
import static tf.gpx.edit.main.MapTestSupport.fx;
import static tf.gpx.edit.main.MapTestSupport.loadGpx;
import static tf.gpx.edit.main.MapTestSupport.polylines;
import static tf.gpx.edit.main.MapTestSupport.waitFor;
import static tf.gpx.edit.main.UndoTestSupport.redo;
import static tf.gpx.edit.main.UndoTestSupport.select;
import static tf.gpx.edit.main.UndoTestSupport.undo;
import tf.helper.doundo.DoUndoManager;
import tf.helper.javafx.AppClipboard;

/**
 * Moving and pasting tracks, segments and routes can be undone - one step per file, with a message after undoing only
 * one of them (plan 5, task 5).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class MoveItemsUndoUiTest {
    private static final String TRACK = """
              <trk><name>%s</name><trkseg>
                <trkpt lat="47.000" lon="11.000"/>
                <trkpt lat="47.001" lon="11.000"/>
                <trkpt lat="47.002" lon="11.000"/>
              </trkseg><trkseg>
                <trkpt lat="47.010" lon="11.000"/>
                <trkpt lat="47.011" lon="11.000"/>
              </trkseg></trk>
            """;
    private static final String ROUTE = """
              <rte><name>%s</name><rtept lat="46.990" lon="11.000"/><rtept lat="46.990" lon="11.010"/></rte>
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

    // file with two routes and two tracks, their names start with the prefix
    private GPXFile load(final FxRobot robot, final GPXEditor controller, final String name, final String prefix) throws IOException {
        return loadGpx(robot, controller, folder, name, "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<gpx version=\"1.1\" creator=\"test\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n"
                + ROUTE.formatted(prefix + "R1") + ROUTE.formatted(prefix + "R2")
                + TRACK.formatted(prefix + "T1") + TRACK.formatted(prefix + "T2") + "</gpx>\n");
    }

    private static List<String> tracks(final GPXFile file) {
        return file.getGPXTracks().stream().map(GPXTrack::getName).toList();
    }

    private static List<String> routes(final GPXFile file) {
        return file.getGPXRoutes().stream().map(GPXRoute::getName).toList();
    }

    // names of the tracks and routes of a file as shown in the tree
    private static List<String> tree(final FxRobot robot, final GPXFile file) {
        return fx(() -> UndoTestSupport.fileList(robot).getRoot().getChildren().stream().filter((item) -> item.getValue() == file)
                .flatMap((item) -> item.getChildren().stream()).map((item) -> item.getValue().getName()).toList());
    }

    private static void insert(final FxRobot robot, final GPXEditor controller, final GPXMeasurable target, final GPXMeasurable item,
            final GPXEditor.RelativePosition position, final boolean doRemove) {
        robot.interact(() -> controller.insertMeasureablesAtPosition(target, List.of(item), position, doRemove));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static int steps(final GPXFile file) {
        return DoUndoManager.getInstance().getUndoStackSize(file.getUndoKey());
    }

    private static GPXMeasurable selected(final FxRobot robot) {
        return fx(() -> UndoTestSupport.fileList(robot).getSelectionModel().getSelectedItem().getValue());
    }

    private static List<DialogPane> dialogs() {
        return fx(() -> Window.getWindows().stream().filter(Window::isShowing)
                .filter((window) -> window.getScene() != null && window.getScene().getRoot() instanceof DialogPane)
                .map((window) -> (DialogPane) window.getScene().getRoot()).toList());
    }

    // the message is shown with this title, header and text - and closed again
    private static void assertMessage(final FxRobot robot, final String title, final String header, final String text) {
        waitFor("message", () -> dialogs().size() == 1);
        final DialogPane dialog = dialogs().get(0);
        Assertions.assertEquals(title, ((Stage) dialog.getScene().getWindow()).getTitle());
        Assertions.assertEquals(header, dialog.getHeaderText());
        Assertions.assertEquals(text, ((TextArea) dialog.getExpandableContent()).getText());
        robot.interact(() -> dialog.getScene().getWindow().hide());
        assertNoMessage();
    }

    private static void assertNoMessage() {
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(0, dialogs().size(), "messages");
    }

    @Test
    public void moveWithinFile(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "a.gpx", "A");
        select(robot, file.getGPXRoutes().get(1));

        insert(robot, controller, file.getGPXRoutes().get(0), file.getGPXRoutes().get(1), GPXEditor.RelativePosition.ABOVE, true);
        Assertions.assertEquals(List.of("AR2", "AR1"), routes(file));
        Assertions.assertSame(file.getGPXRoutes().get(0), selected(robot), "inserted item is selected");
        Assertions.assertEquals(1, steps(file));

        undo(robot, controller);
        Assertions.assertEquals(List.of("AR1", "AR2"), routes(file));
        Assertions.assertEquals(List.of("AT1", "AT2", "AR1", "AR2"), tree(robot, file).stream().filter((name) -> name.startsWith("A")).toList());
        Assertions.assertEquals(0, steps(file));

        redo(robot, controller);
        Assertions.assertEquals(List.of("AR2", "AR1"), routes(file));
        assertNoMessage();
    }

    @Test
    public void moveSegmentsWithinTrack(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "a.gpx", "A");
        final GPXTrack track = file.getGPXTracks().get(0);
        final GPXTrackSegment first = track.getGPXTrackSegments().get(0);
        final GPXTrackSegment second = track.getGPXTrackSegments().get(1);
        select(robot, second);

        insert(robot, controller, first, second, GPXEditor.RelativePosition.ABOVE, true);
        Assertions.assertEquals(List.of(2, 3), track.getGPXTrackSegments().stream().map((segment) -> segment.getGPXWaypoints().size()).toList());

        undo(robot, controller);
        Assertions.assertSame(first, track.getGPXTrackSegments().get(0));
        Assertions.assertSame(second, track.getGPXTrackSegments().get(1));
        Assertions.assertSame(file, selected(robot).getGPXFile());
        // the next undo still finds this file
        redo(robot, controller);
        Assertions.assertEquals(List.of(2, 3), track.getGPXTrackSegments().stream().map((segment) -> segment.getGPXWaypoints().size()).toList());
    }

    @Test
    public void moveBetweenFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = load(robot, controller, "a.gpx", "A");
        final GPXFile b = load(robot, controller, "b.gpx", "B");
        final GPXTrack track = a.getGPXTracks().get(0);
        final int points = a.getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXTrack).size();

        insert(robot, controller, b.getGPXTracks().get(1), track, GPXEditor.RelativePosition.ABOVE, true);
        Assertions.assertEquals(List.of("AT2"), tracks(a));
        Assertions.assertEquals(List.of("BT1", "AT1", "BT2"), tracks(b));
        Assertions.assertEquals(1, steps(a));
        Assertions.assertEquals(1, steps(b));

        undo(robot, controller);
        robot.interact(() -> dialogs());
        waitFor("message", () -> dialogs().size() == 1);
        robot.interact(() -> dialogs().forEach((dialog) -> dialog.getScene().getWindow().hide()));
        Assertions.assertEquals(List.of("BT1", "BT2"), tracks(b));
        Assertions.assertEquals(List.of("AT2"), tracks(a));

        select(robot, a);
        undo(robot, controller);
        Assertions.assertEquals(List.of("AT1", "AT2"), tracks(a));
        Assertions.assertSame(track, a.getGPXTracks().get(0));
        Assertions.assertEquals(points, a.getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXTrack).size());
        Assertions.assertTrue(tree(robot, a).containsAll(List.of("AT1", "AT2")));
        assertNoMessage();
    }

    @Test
    public void firstUndoExplainsSecondStep(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = load(robot, controller, "a.gpx", "A");
        final GPXFile b = load(robot, controller, "b.gpx", "B");
        insert(robot, controller, b, a.getGPXTracks().get(0), GPXEditor.RelativePosition.BELOW, true);
        assertNoMessage();

        undo(robot, controller);
        assertMessage(robot, "Undo", "Move undone in \"b.gpx\" only",
                "Moving items between files is one undo step per file. To undo the move completely, select \"a.gpx\" and press Ctrl+Z there as well"
                + " (later changes in that file are undone first).");
        select(robot, a);
        undo(robot, controller);
        assertNoMessage();

        redo(robot, controller);
        assertMessage(robot, "Redo", "Move redone in \"a.gpx\" only",
                "Moving items between files is one redo step per file. To redo the move completely, select \"b.gpx\" and press Ctrl+Y there as well.");
        select(robot, b);
        redo(robot, controller);
        assertNoMessage();
        Assertions.assertEquals(List.of("BT1", "BT2", "AT1"), tracks(b));
    }

    @Test
    public void undoTellsWhenOtherFileIsClosed(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = load(robot, controller, "a.gpx", "A");
        final GPXFile b = load(robot, controller, "b.gpx", "B");
        insert(robot, controller, b, a.getGPXTracks().get(0), GPXEditor.RelativePosition.BELOW, true);
        robot.interact(() -> {
            // otherwise a dialog asks to save the changes
            a.resetHasUnsavedChanges();
            controller.closeFile(a);
        });
        WaitForAsyncUtils.waitForFxEvents();

        select(robot, b);
        undo(robot, controller);
        assertMessage(robot, "Undo", "Move undone in \"b.gpx\" only",
                "\"a.gpx\" is closed, so its part of the move can't be undone any more. Press Ctrl+Y to redo the move in \"b.gpx\".");
        Assertions.assertEquals(List.of("BT1", "BT2"), tracks(b));

        redo(robot, controller);
        assertNoMessage();
        Assertions.assertEquals(List.of("BT1", "BT2", "AT1"), tracks(b));
    }

    @Test
    public void noHintWithoutMoveBetweenFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = load(robot, controller, "a.gpx", "A");
        final GPXFile b = load(robot, controller, "b.gpx", "B");
        // copy to another file
        insert(robot, controller, b, a.getGPXTracks().get(0), GPXEditor.RelativePosition.BELOW, false);
        Assertions.assertEquals(0, steps(a));
        undo(robot, controller);
        assertNoMessage();
        // move within the file
        insert(robot, controller, b.getGPXTracks().get(0), b.getGPXTracks().get(1), GPXEditor.RelativePosition.ABOVE, true);
        undo(robot, controller);
        assertNoMessage();
    }

    @Test
    public void undoAfterPasteHitsTargetFile(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = load(robot, controller, "a.gpx", "A");
        final GPXFile b = load(robot, controller, "b.gpx", "B");
        final GPXTrack track = a.getGPXTracks().get(0);
        final GPXTrackSegment segment = track.getGPXTrackSegments().get(0);
        select(robot, track);
        robot.interact(() -> controller.deleteWaypoints(List.of(segment.getGPXWaypoints().get(0))));
        insert(robot, controller, b, track, GPXEditor.RelativePosition.BELOW, false);
        Assertions.assertEquals(List.of("BT1", "BT2", "AT1"), tracks(b));

        undo(robot, controller);
        Assertions.assertEquals(List.of("BT1", "BT2"), tracks(b));
        Assertions.assertEquals(2, segment.getGPXWaypoints().size(), "deleted point in the other file");
    }

    @Test
    public void editThenMoveAndBack(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "a.gpx", "A");
        final GPXTrack first = file.getGPXTracks().get(0);
        final GPXWaypoint point = first.getGPXTrackSegments().get(0).getGPXWaypoints().get(0);
        select(robot, first);
        robot.interact(() -> controller.updateWaypointLatLonElev(List.of(point), List.of(new LatLonElev(47.5, 11.5))));
        insert(robot, controller, file.getGPXTracks().get(1), first, GPXEditor.RelativePosition.BELOW, true);
        Assertions.assertEquals(List.of("AT2", "AT1"), tracks(file));

        undo(robot, controller);
        undo(robot, controller);
        Assertions.assertEquals(List.of("AT1", "AT2"), tracks(file));
        Assertions.assertEquals(47.0, firstPoint(file, 0).getLatitude());
        Assertions.assertEquals(11.0, firstPoint(file, 0).getLongitude());

        redo(robot, controller);
        redo(robot, controller);
        Assertions.assertEquals(List.of("AT2", "AT1"), tracks(file));
        Assertions.assertEquals(47.5, firstPoint(file, 1).getLatitude());
        Assertions.assertEquals(11.5, firstPoint(file, 1).getLongitude());
    }
    private static GPXWaypoint firstPoint(final GPXFile file, final int track) {
        return file.getGPXTracks().get(track).getGPXTrackSegments().get(0).getGPXWaypoints().get(0);
    }

    @Test
    public void redoGoneAfterNewChange(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "a.gpx", "A");
        select(robot, file);
        insert(robot, controller, file.getGPXTracks().get(0), file.getGPXTracks().get(1), GPXEditor.RelativePosition.ABOVE, true);
        undo(robot, controller);

        robot.interact(() -> controller.deleteWaypoints(List.of(firstPoint(file, 0))));
        robot.interact(() -> Assertions.assertFalse(controller.redoAction(), "redo"));
        Assertions.assertEquals(List.of("AT1", "AT2"), tracks(file));
    }

    @Test
    public void pasteOfCutSegmentCanBeUndone(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = load(robot, controller, "a.gpx", "A");
        final GPXTrack first = file.getGPXTracks().get(0);
        final GPXTrack second = file.getGPXTracks().get(1);
        final GPXTrackSegment cut = first.getGPXTrackSegments().get(0);
        select(robot, second);
        // as ctrl+x leaves it: not in its track any more and without parent
        robot.interact(() -> {
            first.getGPXTrackSegments().remove(cut);
            cut.setParent(null);
        });

        insert(robot, controller, second, cut, GPXEditor.RelativePosition.BELOW, false);
        Assertions.assertEquals(3, second.getGPXTrackSegments().size());
        undo(robot, controller);
        Assertions.assertEquals(2, second.getGPXTrackSegments().size());
        Assertions.assertEquals(1, first.getGPXTrackSegments().size());
    }

    @Test
    public void undoStaysInItsFileWithTwoFilesSelected(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = load(robot, controller, "a.gpx", "A");
        final GPXFile b = load(robot, controller, "b.gpx", "B");
        insert(robot, controller, b.getGPXTracks().get(0), b.getGPXTracks().get(1), GPXEditor.RelativePosition.ABOVE, true);
        insert(robot, controller, a.getGPXTracks().get(0), a.getGPXTracks().get(1), GPXEditor.RelativePosition.ABOVE, true);
        insert(robot, controller, a.getGPXRoutes().get(0), a.getGPXRoutes().get(1), GPXEditor.RelativePosition.ABOVE, true);

        // the last one counts
        select(robot, b, a);
        undo(robot, controller);
        undo(robot, controller);
        Assertions.assertEquals(List.of("AT1", "AT2"), tracks(a));
        Assertions.assertEquals(List.of("BT2", "BT1"), tracks(b));
    }

    @Test
    public void listAndMapFollow(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = load(robot, controller, "a.gpx", "A");
        final GPXFile b = load(robot, controller, "b.gpx", "B");
        // both routes and both segments of both tracks
        select(robot, b);
        waitFor("lines of the file", () -> polylines() == 6);

        insert(robot, controller, b, a.getGPXTracks().get(0), GPXEditor.RelativePosition.BELOW, false);
        waitFor("lines of the inserted track", () -> polylines() == 2);
        // the inserted track is gone - its file is shown
        undo(robot, controller);
        waitFor("lines of the file", () -> polylines() == 6);
        Assertions.assertSame(b, selected(robot));

        redo(robot, controller);
        waitFor("lines with the inserted track", () -> polylines() == 8);
        Assertions.assertEquals(3, fx(() -> UndoTestSupport.fileList(robot).getRoot().getChildren().get(1).getChildren().stream()
                .filter((item) -> item.getValue().isGPXTrack()).count()));
    }

    private GPXFile loadTracks(final FxRobot robot, final GPXEditor controller, final String name, final String... tracks) throws IOException {
        return loadGpx(robot, controller, folder, name, "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<gpx version=\"1.1\" creator=\"test\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n"
                + Stream.of(tracks).map(TRACK::formatted).collect(Collectors.joining()) + "</gpx>\n");
    }

    private static void press(final FxRobot robot, final Control list, final KeyCode key, final boolean shift, final boolean control) {
        robot.interact(() -> Event.fireEvent(list, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, shift, control, false, false)));
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    public void severalItemsKeepTheirOrder(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = loadTracks(robot, controller, "a.gpx", "1", "2", "3", "4");
        final GPXFile b = loadTracks(robot, controller, "b.gpx", "B");
        final List<GPXMeasurable> items = List.of(a.getGPXTracks().get(0), a.getGPXTracks().get(1));
        final GPXTrack fourth = a.getGPXTracks().get(3);
        select(robot, a);

        assertInsert(robot, controller, fourth, items, GPXEditor.RelativePosition.ABOVE, false, a, List.of("1", "2", "3", "1", "2", "4"));
        undo(robot, controller);
        assertInsert(robot, controller, fourth, items, GPXEditor.RelativePosition.BELOW, false, a, List.of("1", "2", "3", "4", "1", "2"));
        undo(robot, controller);
        assertInsert(robot, controller, fourth, items, GPXEditor.RelativePosition.ABOVE, true, a, List.of("3", "1", "2", "4"));
        undo(robot, controller);
        assertInsert(robot, controller, fourth, items, GPXEditor.RelativePosition.BELOW, true, a, List.of("3", "4", "1", "2"));
        undo(robot, controller);
        // onto one of them
        assertInsert(robot, controller, items.get(1), List.of(items.get(0), items.get(1), fourth), GPXEditor.RelativePosition.ABOVE, true, a, List.of("1", "2", "4", "3"));
        undo(robot, controller);
        Assertions.assertEquals(List.of("1", "2", "3", "4"), tracks(a));

        assertInsert(robot, controller, b, items, GPXEditor.RelativePosition.ABOVE, false, b, List.of("1", "2", "B"));
        undo(robot, controller);
        assertInsert(robot, controller, b, items, GPXEditor.RelativePosition.BELOW, true, b, List.of("B", "1", "2"));
        Assertions.assertEquals(List.of("3", "4"), tracks(a));
    }
    private static void assertInsert(final FxRobot robot, final GPXEditor controller, final GPXMeasurable target, final List<GPXMeasurable> items,
            final GPXEditor.RelativePosition position, final boolean doRemove, final GPXFile file, final List<String> expected) {
        robot.interact(() -> controller.insertMeasureablesAtPosition(target, items, position, doRemove));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(expected, tracks(file));
    }

    @Test
    public void pasteTwiceKeepsOrder(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadTracks(robot, controller, "a.gpx", "1", "2");
        // selected in another order than in the tree
        select(robot, file.getGPXTracks().get(1), file.getGPXTracks().get(0));

        press(robot, UndoTestSupport.fileList(robot), KeyCode.C, false, true);
        press(robot, UndoTestSupport.fileList(robot), KeyCode.V, false, true);
        Assertions.assertEquals(List.of("1", "2", "1", "2"), tracks(file));
        press(robot, UndoTestSupport.fileList(robot), KeyCode.V, false, true);
        Assertions.assertEquals(List.of("1", "2", "1", "2", "1", "2"), tracks(file));
        Assertions.assertEquals(2, steps(file));
    }

    @Test
    public void insertKeyCopies(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadTracks(robot, controller, "a.gpx", "1", "2");
        select(robot, file.getGPXTracks().get(0));
        press(robot, UndoTestSupport.fileList(robot), KeyCode.C, false, true);

        select(robot, file.getGPXTracks().get(1));
        press(robot, UndoTestSupport.fileList(robot), KeyCode.INSERT, false, false);
        Assertions.assertEquals(List.of("1", "1", "2"), tracks(file));
        undo(robot, controller);

        select(robot, file.getGPXTracks().get(1));
        press(robot, UndoTestSupport.fileList(robot), KeyCode.INSERT, true, false);
        Assertions.assertEquals(List.of("1", "2", "1"), tracks(file));
    }

    private static final String POINTS = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <rte><name>R</name><rtept lat="46.990" lon="11.000"/><rtept lat="46.990" lon="11.010"/></rte>
              <trk><name>T</name><trkseg>
                <trkpt lat="47.000" lon="11.000"/><trkpt lat="47.001" lon="11.000"/>
                <trkpt lat="47.002" lon="11.000"/><trkpt lat="47.003" lon="11.000"/>
              </trkseg></trk>
            </gpx>
            """;

    private static GPXTrackSegment segment(final GPXFile file) {
        return file.getGPXTracks().get(0).getGPXTrackSegments().get(0);
    }

    private static void move(final FxRobot robot, final GPXEditor controller, final GPXLineItem target, final List<GPXWaypoint> waypoints,
            final GPXEditor.RelativePosition position) {
        robot.interact(() -> controller.moveWaypoints(target, waypoints, position));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static TableView<GPXWaypoint> waypointList(final FxRobot robot) {
        return robot.lookup("#gpxTrackList").query();
    }

    @Test
    public void moveWaypointsWithinSegment(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "a.gpx", POINTS);
        final GPXTrackSegment segment = segment(file);
        final List<GPXWaypoint> before = List.copyOf(segment.getGPXWaypoints());
        final List<GPXWaypoint> after = List.of(before.get(2), before.get(3), before.get(0), before.get(1));
        select(robot, file.getGPXTracks().get(0));

        move(robot, controller, before.get(0), before.subList(2, 4), GPXEditor.RelativePosition.ABOVE);
        // the same objects
        Assertions.assertEquals(after, segment.getGPXWaypoints());
        Assertions.assertEquals(after, List.copyOf(waypointList(robot).getItems()));
        Assertions.assertEquals(1, steps(file));

        undo(robot, controller);
        Assertions.assertEquals(before, segment.getGPXWaypoints());
        Assertions.assertEquals(before, List.copyOf(waypointList(robot).getItems()));
        redo(robot, controller);
        Assertions.assertEquals(after, segment.getGPXWaypoints());
        undo(robot, controller);

        // into the route of the same file
        final GPXRoute route = file.getGPXRoutes().get(0);
        move(robot, controller, route, before.subList(1, 3), GPXEditor.RelativePosition.BELOW);
        Assertions.assertEquals(before.subList(1, 3), route.getGPXWaypoints().subList(2, 4));
        Assertions.assertEquals(List.of(before.get(0), before.get(3)), segment.getGPXWaypoints());
        Assertions.assertSame(route, before.get(1).getParent());
        Assertions.assertEquals(1, steps(file));
        undo(robot, controller);
        Assertions.assertEquals(before, segment.getGPXWaypoints());
        Assertions.assertSame(segment, before.get(1).getParent());
        Assertions.assertEquals(2, route.getGPXWaypoints().size());
    }

    @Test
    public void moveWaypointsBetweenFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = loadGpx(robot, controller, folder, "a.gpx", POINTS);
        final GPXFile b = loadGpx(robot, controller, folder, "b.gpx", POINTS);
        final List<GPXWaypoint> before = List.copyOf(segment(a).getGPXWaypoints());
        select(robot, a);

        move(robot, controller, segment(b), before.subList(0, 2), GPXEditor.RelativePosition.ABOVE);
        Assertions.assertEquals(before.subList(2, 4), segment(a).getGPXWaypoints());
        Assertions.assertEquals(List.of(47.0, 47.001, 47.0, 47.001, 47.002, 47.003), segment(b).getGPXWaypoints().stream().map(GPXWaypoint::getLatitude).toList());
        Assertions.assertEquals(1, steps(a));
        Assertions.assertEquals(1, steps(b));
        assertNoMessage();

        undo(robot, controller);
        assertMessage(robot, "Undo", "Move undone in \"a.gpx\" only",
                "Moving items between files is one undo step per file. To undo the move completely, select \"b.gpx\" and press Ctrl+Z there as well"
                + " (later changes in that file are undone first).");
        Assertions.assertEquals(before, segment(a).getGPXWaypoints());
        // each file has its own points
        segment(a).getGPXWaypoints().forEach((point) -> Assertions.assertSame(a, point.getGPXFile()));
        segment(b).getGPXWaypoints().forEach((point) -> Assertions.assertSame(b, point.getGPXFile()));

        select(robot, b);
        undo(robot, controller);
        Assertions.assertEquals(4, segment(b).getGPXWaypoints().size());
        assertNoMessage();
    }

    @Test
    public void moveWaypointsOntoThemselves(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "a.gpx", POINTS);
        final List<GPXWaypoint> before = List.copyOf(segment(file).getGPXWaypoints());
        select(robot, file);

        move(robot, controller, before.get(2), List.of(before.get(0), before.get(2)), GPXEditor.RelativePosition.ABOVE);
        Assertions.assertEquals(List.of(before.get(1), before.get(0), before.get(2), before.get(3)), segment(file).getGPXWaypoints());
        undo(robot, controller);
        move(robot, controller, before.get(3), List.of(before.get(1), before.get(3)), GPXEditor.RelativePosition.BELOW);
        Assertions.assertEquals(List.of(before.get(0), before.get(2), before.get(1), before.get(3)), segment(file).getGPXWaypoints());
    }

    @Test
    public void pastedWaypointsKeepTheirOrder(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "a.gpx", POINTS);
        select(robot, file.getGPXTracks().get(0));
        robot.interact(() -> {
            waypointList(robot).getSelectionModel().clearSelection();
            waypointList(robot).getSelectionModel().select(2);
            waypointList(robot).getSelectionModel().select(1);
        });

        press(robot, waypointList(robot), KeyCode.C, false, true);
        robot.interact(() -> waypointList(robot).getSelectionModel().clearAndSelect(0));
        press(robot, waypointList(robot), KeyCode.V, false, true);
        Assertions.assertEquals(List.of(47.001, 47.002, 47.0, 47.001, 47.002, 47.003), 
                segment(file).getGPXWaypoints().stream().map(GPXWaypoint::getLatitude).toList());
    }

    private static void drag(final FxRobot robot, final Node row, final EventType<DragEvent> type) {
        robot.interact(() -> Event.fireEvent(row, new DragEvent(type, null, 0, 0, 0, 0, TransferMode.MOVE, null, null, null)));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static Node row(final Control list, final int index) {
        return fx(() -> list.lookupAll(".indexed-cell").stream().filter(IndexedCell.class::isInstance).map(IndexedCell.class::cast).
                filter((cell) -> (cell instanceof TableRow || cell instanceof TreeTableRow) && cell.getIndex() == index).findFirst().orElseThrow());
    }

    @Test
    public void draggedWaypointsInTheList(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "a.gpx", POINTS);
        final List<GPXWaypoint> before = List.copyOf(segment(file).getGPXWaypoints());
        select(robot, file.getGPXTracks().get(0));

        final Node first = row(waypointList(robot), 0);
        robot.interact(() -> AppClipboard.getInstance().addContent(GPXWaypointView.DRAG_AND_DROP, List.of(before.get(2), before.get(3))));
        drag(robot, first, DragEvent.DRAG_ENTERED);
        drag(robot, first, DragEvent.DRAG_DROPPED);
        Assertions.assertEquals(List.of(before.get(2), before.get(3), before.get(0), before.get(1)), segment(file).getGPXWaypoints());
        Assertions.assertEquals(1, steps(file));
        undo(robot, controller);
        Assertions.assertEquals(before, segment(file).getGPXWaypoints());
    }

    @Test
    public void cancelledDragIsForgotten(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "a.gpx", POINTS);
        select(robot, file.getGPXTracks().get(0));

        robot.interact(() -> AppClipboard.getInstance().addContent(GPXWaypointView.DRAG_AND_DROP, List.of(segment(file).getGPXWaypoints().get(2))));
        drag(robot, row(waypointList(robot), 0), DragEvent.DRAG_DONE);
        Assertions.assertFalse(AppClipboard.getInstance().hasContent(GPXWaypointView.DRAG_AND_DROP));

        robot.interact(() -> AppClipboard.getInstance().addContent(GPXMeasurableView.DRAG_AND_DROP, UndoTestSupport.fileList(robot).getSelectionModel().getSelectedItems()));
        drag(robot, row(UndoTestSupport.fileList(robot), 0), DragEvent.DRAG_DONE);
        Assertions.assertFalse(AppClipboard.getInstance().hasContent(GPXMeasurableView.DRAG_AND_DROP));
    }

    @Test
    public void droppedWhereItWasChangesNothing(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "a.gpx", POINTS);
        final List<GPXWaypoint> before = List.copyOf(segment(file).getGPXWaypoints());
        select(robot, file);
        robot.interact(file::resetHasUnsavedChanges);

        move(robot, controller, before.get(1), List.of(before.get(1)), GPXEditor.RelativePosition.ABOVE);
        Assertions.assertEquals(before, segment(file).getGPXWaypoints());
        Assertions.assertEquals(0, steps(file));
        Assertions.assertFalse(file.hasUnsavedChanges());
    }
}
