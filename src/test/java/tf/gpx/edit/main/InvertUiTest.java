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
import java.util.List;
import java.util.concurrent.TimeoutException;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableView;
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
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.items.GPXMeasurable;

/**
 * "Invert" of the file list mirrors the times (decision F7), undo and redo included.
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class InvertUiTest {
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><name>T</name>
                <trkseg>
                  <trkpt lat="46.50" lon="11.5"><time>2026-06-01T10:00:00Z</time></trkpt>
                  <trkpt lat="46.51" lon="11.5"><time>2026-06-01T10:10:00Z</time></trkpt>
                  <trkpt lat="46.52" lon="11.5"><time>2026-06-01T10:30:00Z</time></trkpt>
                </trkseg>
                <trkseg>
                  <trkpt lat="46.53" lon="11.5"><time>2026-06-01T11:00:00Z</time></trkpt>
                  <trkpt lat="46.54" lon="11.5"><time>2026-06-01T11:10:00Z</time></trkpt>
                </trkseg>
              </trk>
            </gpx>
            """;
    private static final List<String> BEFORE = List.of("46.5@10:00", "46.51@10:10", "46.52@10:30", "46.53@11:00", "46.54@11:10");
    private static final List<String> INVERTED = List.of("46.54@10:00", "46.53@10:10", "46.52@10:40", "46.51@11:00", "46.5@11:10");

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

    private static List<String> points(final GPXMeasurable track) {
        return track.getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXTrack).stream()
                .map((point) -> point.getLatitude() + "@" + point.getDate().toInstant().toString().substring(11, 16)).toList();
    }

    @Test
    public void undoRestoresTimes(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final Path gpx = folder.resolve("invert.gpx");
        Files.writeString(gpx, GPX);
        robot.interact(() -> controller.parseAndAddFiles(List.of(gpx.toFile())));
        WaitForAsyncUtils.waitForFxEvents();
        final TreeTableView<GPXMeasurable> fileList = robot.lookup("#gpxFileListXML").query();
        final GPXMeasurable track = fileList.getRoot().getChildren().get(0).getValue().getGPXTracks().get(0);
        robot.interact(() -> {
            final TreeItem<GPXMeasurable> fileItem = fileList.getRoot().getChildren().get(0);
            fileItem.setExpanded(true);
            fileList.getSelectionModel().clearSelection();
            fileList.getSelectionModel().select(fileItem.getChildren().stream().filter((item) -> track.equals(item.getValue())).findFirst().orElseThrow());
        });
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(BEFORE, points(track));

        robot.interact(() -> controller.invertItems(null));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(INVERTED, points(track));

        robot.interact(() -> Assertions.assertTrue(controller.undoAction(), "undo"));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(BEFORE, points(track));

        robot.interact(() -> Assertions.assertTrue(controller.redoAction(), "redo"));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(INVERTED, points(track));
    }
}