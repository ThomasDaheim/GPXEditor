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
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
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
import tf.gpx.edit.items.GPXWaypoint;
import tf.helper.doundo.DoUndoManager;

/**
 * The undo history belongs to the file, not to its name (plan 5, decision U3).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class UndoKeyUiTest {
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><name>T</name><trkseg>
                <trkpt lat="46.50" lon="11.5"/>
                <trkpt lat="46.51" lon="11.5"/>
                <trkpt lat="46.52" lon="11.5"/>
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

    private static List<GPXWaypoint> points(final GPXFile file) {
        return file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints();
    }

    private static void deleteFirstPoint(final FxRobot robot, final GPXEditor controller, final GPXFile file) {
        robot.interact(() -> controller.deleteWaypoints(List.of(points(file).get(0))));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(2, points(file).size());
    }

    private static GPXFile newFile(final FxRobot robot) {
        final MenuItem newFile = robot.lookup((node) -> node instanceof MenuBar).queryAllAs(MenuBar.class).stream()
                .flatMap((bar) -> bar.getMenus().stream()).filter((menu) -> "File".equals(menu.getText()))
                .flatMap((menu) -> menu.getItems().stream()).filter((item) -> "New".equals(item.getText())).findFirst().orElseThrow();
        robot.interact(newFile::fire);
        WaitForAsyncUtils.waitForFxEvents();
        return UndoTestSupport.fileList(robot).getRoot().getChildren().getLast().getValue().getGPXFile();
    }

    @Test
    public void undoAfterRename(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "name.gpx", GPX);
        UndoTestSupport.select(robot, file);
        deleteFirstPoint(robot, controller, file);

        robot.interact(() -> file.setName("other.gpx"));

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(3, points(file).size());
    }

    @Test
    public void newFilesHaveOwnHistory(final FxRobot robot) throws TimeoutException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile first = newFile(robot);
        final GPXFile second = newFile(robot);
        Assertions.assertNotSame(first, second);
        robot.interact(() -> controller.insertWaypointsAtPosition(first, List.of(new GPXWaypoint(first, 46.5, 11.5)), GPXEditor.RelativePosition.BELOW));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(1, first.getGPXWaypoints().size());

        UndoTestSupport.select(robot, second);
        robot.interact(() -> Assertions.assertFalse(controller.undoAction(), "nothing to undo in the second file"));
        Assertions.assertEquals(1, first.getGPXWaypoints().size());

        UndoTestSupport.select(robot, first);
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(0, first.getGPXWaypoints().size());
    }

    @Test
    public void closeForgetsHistory(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "close.gpx", GPX);
        UndoTestSupport.select(robot, file);
        deleteFirstPoint(robot, controller, file);
        final String key = file.getUndoKey();
        Assertions.assertTrue(DoUndoManager.getInstance().canUndo(key));

        robot.interact(() -> {
            file.setName("other.gpx");
            // otherwise a dialog asks to save the changes
            file.resetHasUnsavedChanges();
            controller.closeFile(file);
        });

        Assertions.assertFalse(DoUndoManager.getInstance().canUndo(key));
    }
}
