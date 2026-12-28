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
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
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
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.values.EditGPXMetadata;
import tf.gpx.edit.values.LinkTable;
import tf.helper.doundo.DoUndoManager;

/**
 * Undo and redo of new, changed, renamed and deleted metadata (plan 5b).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class MetadataUndoUiTest {
    private static final String TRACK = """
              <trk><name>T</name><trkseg>
                <trkpt lat="46.50" lon="11.5"/>
                <trkpt lat="46.51" lon="11.5"/>
              </trkseg></trk>
            </gpx>
            """;
    private static final String HEADER = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
            """;
    private static final String METADATA = """
              <metadata><name>a</name><desc>old</desc><author><name>me</name></author><keywords>k</keywords></metadata>
            """;
    // order of the text fields in the form
    private static final int NAME = 0;
    private static final int DESC = 1;
    private static final int AUTHOR = 2;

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

    private static TextField field(final int number) {
        return EditGPXMetadata.getInstance().getPane().getChildren().stream().
                filter(TextField.class::isInstance).map(TextField.class::cast).skip(number).findFirst().orElseThrow();
    }

    private static void save(final FxRobot robot) {
        final Button button = EditGPXMetadata.getInstance().getPane().getChildren().stream().
                filter(Button.class::isInstance).map(Button.class::cast).findFirst().orElseThrow();
        robot.interact(button::fire);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static List<GPXMeasurable> rows(final FxRobot robot, final GPXFile file) {
        return UndoTestSupport.fileList(robot).getRoot().getChildren().stream().filter((item) -> item.getValue() == file).
                flatMap((item) -> item.getChildren().stream()).map(TreeItem::getValue).toList();
    }

    private static void assertMetadata(final FxRobot robot, final GPXFile file, final String name, final String desc) {
        Assertions.assertEquals(name, file.getGPXMetadata().getName());
        Assertions.assertEquals(desc, file.getGPXMetadata().getMetadata().getDesc());
        Assertions.assertEquals(List.of(file.getGPXMetadata(), file.getGPXTracks().get(0)), rows(robot, file), "metadata first");
    }

    private static void assertForm(final String name, final String desc) {
        Assertions.assertEquals(name, field(NAME).getText());
        Assertions.assertEquals(desc, field(DESC).getText());
    }

    @Test
    public void newMetadata(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "meta.gpx", HEADER + TRACK);
        UndoTestSupport.select(robot, file);

        UndoTestSupport.fireMenu(robot, file, "New...", "Metadata");
        Assertions.assertEquals(1, steps(file));
        assertMetadata(robot, file, "New Metadata", null);
        Assertions.assertEquals(file, UndoTestSupport.fileList(robot).getSelectionModel().getSelectedItem().getValue());

        UndoTestSupport.undo(robot, controller);
        Assertions.assertNull(file.getGPXMetadata());
        Assertions.assertEquals(List.of(file.getGPXTracks().get(0)), rows(robot, file));

        UndoTestSupport.redo(robot, controller);
        assertMetadata(robot, file, "New Metadata", null);
    }

    @Test
    public void deleteMetadata(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "meta.gpx", HEADER + METADATA + TRACK);
        UndoTestSupport.select(robot, file.getGPXMetadata());

        UndoTestSupport.fireMenu(robot, file.getGPXMetadata(), "Delete");
        assertDeleteUndoRedo(robot, controller, file);

        // as with the delete key
        UndoTestSupport.select(robot, file.getGPXMetadata());
        robot.interact(() -> controller.mergeDeleteItems(List.of(file.getGPXMetadata()), GPXEditor.MergeDeleteItems.DELETE));
        WaitForAsyncUtils.waitForFxEvents();
        assertDeleteUndoRedo(robot, controller, file);
    }

    /**
     * Deleting refreshes the list while its listener is switched off - registered twice, each selection would be shown twice.
     */
    @Test
    public void selectionIsShownOnceAfterDelete(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "meta.gpx", HEADER + METADATA + TRACK);
        UndoTestSupport.select(robot, file.getGPXMetadata());
        robot.interact(() -> controller.mergeDeleteItems(List.of(file.getGPXMetadata()), GPXEditor.MergeDeleteItems.DELETE));
        WaitForAsyncUtils.waitForFxEvents();

        robot.interact(controller::removeGPXFileListListener);
        UndoTestSupport.select(robot, file.getGPXTracks().get(0));
        Assertions.assertEquals(List.of(file), controller.getShownGPXMeasurables(), "no second listener");
        robot.interact(controller::addGPXFileListListener);
    }

    private static void assertDeleteUndoRedo(final FxRobot robot, final GPXEditor controller, final GPXFile file) {
        Assertions.assertNull(file.getGPXMetadata());
        Assertions.assertEquals(1, steps(file));
        Assertions.assertEquals(file, UndoTestSupport.fileList(robot).getSelectionModel().getSelectedItem().getValue());

        UndoTestSupport.undo(robot, controller);
        assertMetadata(robot, file, "a", "old");
        Assertions.assertEquals("me", file.getGPXMetadata().getMetadata().getAuthor().getName());
        Assertions.assertEquals("k", file.getGPXMetadata().getMetadata().getKeywords());

        UndoTestSupport.redo(robot, controller);
        Assertions.assertNull(file.getGPXMetadata());
        Assertions.assertEquals(List.of(file.getGPXTracks().get(0)), rows(robot, file));
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(0, steps(file));
    }

    @Test
    public void metadataFromFile(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "meta.gpx", HEADER + METADATA + TRACK);
        UndoTestSupport.select(robot, file.getGPXMetadata());

        UndoTestSupport.fireMenu(robot, file.getGPXMetadata(), "Rename...", "Metadata from file");
        assertMetadata(robot, file, "meta", "old");
        assertForm("meta", "old");
        Assertions.assertTrue(UndoTestSupport.shownTexts(robot).contains("meta"));

        UndoTestSupport.undo(robot, controller);
        assertMetadata(robot, file, "a", "old");
        assertForm("a", "old");
        Assertions.assertTrue(UndoTestSupport.shownTexts(robot).contains("a"));
        Assertions.assertFalse(UndoTestSupport.shownTexts(robot).contains("meta"));
    }

    @Test
    public void saveMetadata(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "meta.gpx", HEADER + METADATA + TRACK);
        UndoTestSupport.select(robot, file.getGPXMetadata());

        robot.interact(() -> {
            field(NAME).setText("b");
            field(DESC).setText("new");
            field(AUTHOR).setText("you");
        });
        save(robot);
        assertMetadata(robot, file, "b", "new");
        Assertions.assertEquals("you", file.getGPXMetadata().getMetadata().getAuthor().getName());
        // still the one that is edited
        Assertions.assertEquals(file.getGPXMetadata(), UndoTestSupport.fileList(robot).getSelectionModel().getSelectedItem().getValue());

        UndoTestSupport.undo(robot, controller);
        assertMetadata(robot, file, "a", "old");
        assertForm("a", "old");
        Assertions.assertEquals("me", field(AUTHOR).getText());
        Assertions.assertEquals("me", file.getGPXMetadata().getMetadata().getAuthor().getName());

        UndoTestSupport.redo(robot, controller);
        assertMetadata(robot, file, "b", "new");
        assertForm("b", "new");
        Assertions.assertEquals("you", field(AUTHOR).getText());
    }

    @Test
    public void renameAndSaveAndBack(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "meta.gpx", HEADER + METADATA.replace("<desc>old</desc>", "") + TRACK);
        UndoTestSupport.select(robot, file.getGPXMetadata());

        robot.interact(() -> controller.renameItem(file.getGPXMetadata(), "b"));
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(() -> field(DESC).setText("new"));
        save(robot);
        assertMetadata(robot, file, "b", "new");
        Assertions.assertEquals(2, steps(file));

        UndoTestSupport.undo(robot, controller);
        assertMetadata(robot, file, "b", null);
        UndoTestSupport.undo(robot, controller);
        assertMetadata(robot, file, "a", null);

        UndoTestSupport.redo(robot, controller);
        UndoTestSupport.redo(robot, controller);
        assertMetadata(robot, file, "b", "new");
        assertForm("b", "new");
    }

    @Test
    public void editedLinkComesBack(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "meta.gpx", 
                HEADER + "<metadata><name>a</name><link href=\"h\"><text>old</text></link></metadata>" + TRACK);
        UndoTestSupport.select(robot, file.getGPXMetadata());
        final LinkTable table = UndoTestSupport.linkTable(EditGPXMetadata.getInstance().getPane());

        // not saved yet
        UndoTestSupport.editLinkText(robot, table, "new");
        Assertions.assertEquals(List.of("new"), UndoTestSupport.texts(table.getItems()));
        Assertions.assertEquals(List.of("old"), UndoTestSupport.texts(file.getGPXMetadata().getMetadata().getLinks()));

        save(robot);
        Assertions.assertEquals(List.of("new"), UndoTestSupport.texts(file.getGPXMetadata().getMetadata().getLinks()));
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(List.of("old"), UndoTestSupport.texts(file.getGPXMetadata().getMetadata().getLinks()));
        Assertions.assertEquals(List.of("old"), UndoTestSupport.texts(table.getItems()));
        UndoTestSupport.redo(robot, controller);
        Assertions.assertEquals(List.of("new"), UndoTestSupport.texts(file.getGPXMetadata().getMetadata().getLinks()));
    }
}
