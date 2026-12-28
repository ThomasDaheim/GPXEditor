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
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.items.GPXTrack;
import tf.helper.doundo.DoUndoManager;

/**
 * Undo and redo of new names for files, tracks, routes and waypoints (plan 5b).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class RenameUndoUiTest {
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <rte><name>R</name>
                <rtept lat="46.60" lon="11.5"/>
                <rtept lat="46.61" lon="11.5"/>
              </rte>
              <trk><name>T</name><trkseg>
                <trkpt lat="46.50" lon="11.5"><name>P</name></trkpt>
                <trkpt lat="46.51" lon="11.5"/>
              </trkseg></trk>
              <trk><trkseg>
                <trkpt lat="46.70" lon="11.5"/>
                <trkpt lat="46.71" lon="11.5"/>
              </trkseg></trk>
            </gpx>
            """;
    private static final String METADATA = "<metadata><name>From Metadata</name></metadata>";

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

    private static void rename(final FxRobot robot, final GPXEditor controller, final GPXLineItem item, final String name) {
        robot.interact(() -> controller.renameItem(item, name));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private String saved(final GPXFile file) throws IOException {
        final Path path = folder.resolve("saved.xml");
        Assertions.assertTrue(MapTestSupport.fx(() -> file.writeToFile(path.toFile())));
        return Files.readString(path);
    }

    private void renameUndoRedo(final FxRobot robot, final GPXEditor controller, final GPXLineItem item, final String oldName) {
        final int before = steps(item.getGPXFile());
        rename(robot, controller, item, "neu");
        Assertions.assertEquals("neu", item.getName());
        Assertions.assertEquals(before + 1, steps(item.getGPXFile()));
        Assertions.assertTrue(UndoTestSupport.shownTexts(robot).contains("neu"));

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(oldName, item.getName());
        Assertions.assertFalse(UndoTestSupport.shownTexts(robot).contains("neu"));
        Assertions.assertTrue(UndoTestSupport.shownTexts(robot).contains(oldName));

        UndoTestSupport.redo(robot, controller);
        Assertions.assertEquals("neu", item.getName());
        Assertions.assertTrue(UndoTestSupport.shownTexts(robot).contains("neu"));

        UndoTestSupport.undo(robot, controller);
    }

    @Test
    public void renameTrackRouteAndWaypoint(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "rename.gpx", GPX);
        final GPXTrack track = file.getGPXTracks().get(0);
        UndoTestSupport.select(robot, track);

        renameUndoRedo(robot, controller, track, "T");
        renameUndoRedo(robot, controller, file.getGPXRoutes().get(0), "R");
        renameUndoRedo(robot, controller, track.getGPXTrackSegments().get(0).getGPXWaypoints().get(0), "P");
    }

    @Test
    public void itemWithoutName(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "rename.gpx", GPX);
        final GPXTrack track = file.getGPXTracks().get(1);
        UndoTestSupport.select(robot, track);
        final String before = saved(file);

        rename(robot, controller, track, "neu");
        Assertions.assertNotEquals(before, saved(file));

        UndoTestSupport.undo(robot, controller);
        Assertions.assertNull(track.getName());
        Assertions.assertEquals(before, saved(file));
    }

    @Test
    public void undoRestoresFileName(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "Tour S\u00fcd.gpx", GPX);
        UndoTestSupport.select(robot, file);

        rename(robot, controller, file, "Tour Nord");
        Assertions.assertEquals("Tour_Nord.gpx", file.getName());

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals("Tour S\u00fcd.gpx", file.getName());
        Assertions.assertTrue(UndoTestSupport.shownTexts(robot).contains("Tour S\u00fcd.gpx"));

        UndoTestSupport.redo(robot, controller);
        Assertions.assertEquals("Tour_Nord.gpx", file.getName());
    }

    @Test
    public void undoKeepsNameOfSaveAs(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "rename.gpx", GPX);
        UndoTestSupport.select(robot, file);
        rename(robot, controller, file, "new.gpx");

        // as "Save As" does it
        robot.interact(() -> file.setName("other.gpx"));

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals("other.gpx", file.getName());
        UndoTestSupport.redo(robot, controller);
        Assertions.assertEquals("other.gpx", file.getName());
    }

    @Test
    public void fileFromMetadata(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "rename.gpx", GPX.replace("  <rte>", METADATA + "  <rte>"));
        UndoTestSupport.select(robot, file.getGPXMetadata());

        UndoTestSupport.fireMenu(robot, file.getGPXMetadata(), "Rename...", "File from Metadata");
        Assertions.assertEquals("From_Metadata.gpx", file.getName());

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals("rename.gpx", file.getName());
    }

    @Test
    public void sameNameIsNoStep(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "rename_it.gpx", GPX);
        final GPXTrack track = file.getGPXTracks().get(0);
        UndoTestSupport.select(robot, track);

        rename(robot, controller, track, track.getName());
        // gets the same name again
        rename(robot, controller, file, "rename it");
        Assertions.assertEquals(0, steps(file));
        Assertions.assertFalse(file.hasUnsavedChanges());
    }

    @Test
    public void undoKeepsSameNameOfSaveAs(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "rename.gpx", GPX);
        UndoTestSupport.select(robot, file);
        rename(robot, controller, file, "new.gpx");

        // "Save As" with the suggested name - "Save" would write to rename.gpx afterwards
        robot.interact(() -> file.setSavedAs("new.gpx", folder.resolve("other") + "\\"));
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals("new.gpx", file.getName());

        // the other way round: saved under the old name after undo
        rename(robot, controller, file, "newer.gpx");
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals("new.gpx", file.getName());
        robot.interact(() -> file.setSavedAs("new.gpx", folder + "\\"));
        UndoTestSupport.redo(robot, controller);
        Assertions.assertEquals("new.gpx", file.getName());
    }
}
