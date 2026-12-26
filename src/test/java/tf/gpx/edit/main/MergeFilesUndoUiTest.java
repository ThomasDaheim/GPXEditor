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
import javafx.scene.control.DialogPane;
import javafx.scene.control.TextArea;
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
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXWaypoint;
import static tf.gpx.edit.main.MapTestSupport.fx;
import static tf.gpx.edit.main.MapTestSupport.loadGpx;
import static tf.gpx.edit.main.UndoTestSupport.redo;
import static tf.gpx.edit.main.UndoTestSupport.select;
import static tf.gpx.edit.main.UndoTestSupport.undo;
import tf.helper.doundo.DoUndoManager;

/**
 * Merge Files can be undone: all files are back with their name, their place in the list and their history (plan 5, task 6).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class MergeFilesUndoUiTest {
    private static final String TRACK = """
              <trk><name>%s</name><trkseg>
                <trkpt lat="47.000" lon="11.000"/>
                <trkpt lat="47.001" lon="11.000"/>
                <trkpt lat="47.002" lon="11.000"/>
              </trkseg></trk>
            """;
    private static final String ROUTE = """
              <rte><name>%s</name><rtept lat="46.990" lon="11.000"/><rtept lat="46.990" lon="11.010"/></rte>
            """;
    private static final String WAYPOINTS = """
              <wpt lat="47.1" lon="11.1"/><wpt lat="47.2" lon="11.1"/><wpt lat="47.3" lon="11.1"/>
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

    private GPXFile load(final FxRobot robot, final GPXEditor controller, final String name, final String content) throws IOException {
        return loadGpx(robot, controller, folder, name, "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<gpx version=\"1.1\" creator=\"test\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n" + content + "</gpx>\n");
    }

    // two tracks
    private GPXFile loadA(final FxRobot robot, final GPXEditor controller, final String name) throws IOException {
        return load(robot, controller, name, TRACK.formatted("AT1") + TRACK.formatted("AT2"));
    }
    // a track and a route
    private GPXFile loadB(final FxRobot robot, final GPXEditor controller) throws IOException {
        return load(robot, controller, "b.gpx", ROUTE.formatted("BR1") + TRACK.formatted("BT1"));
    }
    // three waypoints
    private GPXFile loadC(final FxRobot robot, final GPXEditor controller) throws IOException {
        return load(robot, controller, "c.gpx", WAYPOINTS);
    }

    // files in the list, top down
    private static List<GPXMeasurable> files(final FxRobot robot) {
        return fx(() -> UndoTestSupport.fileList(robot).getRoot().getChildren().stream().map((item) -> item.getValue()).toList());
    }

    // names of the tracks and routes of a file as shown in the tree
    private static List<String> tree(final FxRobot robot, final GPXFile file) {
        return fx(() -> UndoTestSupport.fileList(robot).getRoot().getChildren().stream().filter((item) -> item.getValue() == file)
                .flatMap((item) -> item.getChildren().stream()).map((item) -> item.getValue())
                .filter((item) -> !item.isGPXMetadata()).map((item) -> item.getName()).sorted().toList());
    }

    private static void merge(final FxRobot robot, final GPXEditor controller, final GPXFile... files) {
        robot.interact(() -> controller.mergeFiles(List.of(files)));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void assertCounts(final GPXFile file, final int tracks, final int routes, final int waypoints) {
        Assertions.assertEquals(List.of(tracks, routes, waypoints),
                List.of(file.getGPXTracks().size(), file.getGPXRoutes().size(), file.getGPXWaypoints().size()), file.getName());
        file.getGPXTracks().forEach((track) -> Assertions.assertSame(file, track.getGPXFile(), track.getName()));
        file.getGPXRoutes().forEach((route) -> Assertions.assertSame(file, route.getGPXFile(), route.getName()));
        file.getGPXWaypoints().forEach((waypoint) -> Assertions.assertSame(file, waypoint.getGPXFile()));
    }

    private static GPXWaypoint firstPoint(final GPXFile file) {
        return file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints().get(0);
    }

    private static void deleteFirstPoint(final FxRobot robot, final GPXEditor controller, final GPXFile file) {
        select(robot, file);
        robot.interact(() -> controller.deleteWaypoints(List.of(firstPoint(file))));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(2, points(file));
    }

    private static int points(final GPXFile file) {
        return file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints().size();
    }

    @Test
    public void undoSeparatesFilesAgain(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = loadA(robot, controller, "a.gpx");
        final GPXFile b = loadB(robot, controller);
        final GPXFile c = loadC(robot, controller);
        final List<GPXMeasurable> before = files(robot);
        Assertions.assertEquals(3, before.size());

        merge(robot, controller, a, b, c);
        Assertions.assertEquals(List.of(a), files(robot));
        Assertions.assertEquals("Merged.gpx", a.getName());
        assertCounts(a, 3, 1, 3);
        Assertions.assertEquals(1, DoUndoManager.getInstance().getUndoStackSize(a.getUndoKey()));

        undo(robot, controller);
        Assertions.assertEquals(before, files(robot));
        Assertions.assertEquals(List.of("a.gpx", "b.gpx", "c.gpx"), List.of(a.getName(), b.getName(), c.getName()));
        assertCounts(a, 2, 0, 0);
        assertCounts(b, 1, 1, 0);
        assertCounts(c, 0, 0, 3);
        Assertions.assertEquals(List.of("AT1", "AT2"), tree(robot, a));
        Assertions.assertEquals(List.of("BR1", "BT1"), tree(robot, b));

        redo(robot, controller);
        Assertions.assertEquals(List.of(a), files(robot));
        Assertions.assertEquals("Merged.gpx", a.getName());
        assertCounts(a, 3, 1, 3);
        Assertions.assertEquals(List.of("AT1", "AT2", "BR1", "BT1"), tree(robot, a));

        undo(robot, controller);
        Assertions.assertEquals(before, files(robot));
        assertCounts(b, 1, 1, 0);
    }

    @Test
    public void undoRestoresOriginalFileName(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final String name = "Tour S\u00fcd.gpx";
        final GPXFile a = loadA(robot, controller, name);
        final GPXFile b = loadB(robot, controller);
        Assertions.assertEquals(name, a.getName());

        merge(robot, controller, a, b);
        undo(robot, controller);
        Assertions.assertEquals(name, a.getName());
    }

    @Test
    public void historyOfAllFilesSurvives(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = loadA(robot, controller, "a.gpx");
        final GPXFile b = loadB(robot, controller);
        deleteFirstPoint(robot, controller, a);
        deleteFirstPoint(robot, controller, b);

        merge(robot, controller, a, b);
        undo(robot, controller);
        // the first file is selected
        undo(robot, controller);
        Assertions.assertEquals(3, points(a));
        Assertions.assertEquals(2, points(b));
        select(robot, b);
        undo(robot, controller);
        Assertions.assertEquals(3, points(b));
    }

    @Test
    public void undoAfterMergeOfSecondAndThirdFile(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = loadA(robot, controller, "a.gpx");
        final GPXFile b = loadB(robot, controller);
        final GPXFile c = loadC(robot, controller);
        final List<GPXMeasurable> before = files(robot);
        deleteFirstPoint(robot, controller, a);

        merge(robot, controller, b, c);
        Assertions.assertEquals(2, files(robot).size());
        assertCounts(b, 1, 1, 3);
        undo(robot, controller);
        Assertions.assertEquals(before, files(robot));
        assertCounts(b, 1, 1, 0);
        assertCounts(c, 0, 0, 3);
        Assertions.assertEquals(2, points(a));
    }

    @Test
    public void redoNeedsAllFiles(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = loadA(robot, controller, "a.gpx");
        final GPXFile b = loadB(robot, controller);
        final GPXFile c = loadC(robot, controller);
        merge(robot, controller, a, b, c);
        undo(robot, controller);
        robot.interact(() -> {
            // otherwise a dialog asks to save the changes
            b.resetHasUnsavedChanges();
            controller.closeFile(b);
        });
        select(robot, a);

        robot.interact(() -> Assertions.assertFalse(controller.redoAction(), "redo"));
        MapTestSupport.waitFor("message", () -> dialogs().size() == 1);
        Assertions.assertEquals("Merge can't be redone", dialogs().get(0).getHeaderText());
        Assertions.assertEquals("\"b.gpx\" is closed. To merge the other files, select them and use Structure > Merge Files.",
                ((TextArea) dialogs().get(0).getExpandableContent()).getText());
        robot.interact(() -> dialogs().forEach((dialog) -> dialog.getScene().getWindow().hide()));
        Assertions.assertEquals(List.of(a, c), files(robot));
        assertCounts(a, 2, 0, 0);
        assertCounts(c, 0, 0, 3);
    }

    private static List<DialogPane> dialogs() {
        return fx(() -> Window.getWindows().stream().filter(Window::isShowing)
                .filter((window) -> window.getScene() != null && window.getScene().getRoot() instanceof DialogPane)
                .map((window) -> (DialogPane) window.getScene().getRoot()).toList());
    }

    @Test
    public void newTrackAfterMergeSurvivesUndo(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = loadA(robot, controller, "a.gpx");
        final GPXFile b = loadB(robot, controller);
        merge(robot, controller, a, b);
        // "New... Track" has no undo step
        final GPXTrack added = new GPXTrack(a);
        robot.interact(() -> a.getGPXTracks().add(added));
        undo(robot, controller);
        assertCounts(a, 3, 0, 0);
        assertCounts(b, 1, 1, 0);
        Assertions.assertTrue(a.getGPXTracks().contains(added));
    }

    @Test
    public void lowerFileFirst(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile a = loadA(robot, controller, "a.gpx");
        final GPXFile b = loadB(robot, controller);
        final GPXFile c = loadC(robot, controller);
        final List<GPXMeasurable> before = files(robot);

        merge(robot, controller, c, a, b);
        Assertions.assertEquals(List.of(c), files(robot));
        undo(robot, controller);
        Assertions.assertEquals(before, files(robot));
        assertCounts(a, 2, 0, 0);
    }
}