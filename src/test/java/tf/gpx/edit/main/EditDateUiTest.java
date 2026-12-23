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
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javafx.application.Platform;
import javafx.scene.control.Button;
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
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.values.EditGPXWaypoints;

/**
 * "Edit waypoint(s)" with an earlier date of the first waypoint moves all of them back, undo and redo included.
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class EditDateUiTest {
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><name>T</name><trkseg>
                <trkpt lat="46.50" lon="11.5"><time>2026-06-01T10:00:00Z</time></trkpt>
                <trkpt lat="46.51" lon="11.5"><time>2026-06-01T10:10:00Z</time></trkpt>
                <trkpt lat="46.52" lon="11.5"><time>2026-06-01T10:30:00Z</time></trkpt>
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

    private static List<String> times(final List<GPXWaypoint> waypoints) {
        return waypoints.stream().map((waypoint) -> waypoint.getDate().toInstant().toString().substring(11, 16)).toList();
    }

    // opens the dialog and saves without changing anything
    private static void editAndSave(final FxRobot robot, final List<GPXWaypoint> waypoints) throws TimeoutException {
        final EditGPXWaypoints dialog = EditGPXWaypoints.getInstance();
        // returns only after the dialog is closed
        Platform.runLater(() -> dialog.editWaypoints(waypoints));
        WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, dialog::isShowing);
        robot.interact(() -> dialog.getScene().getRoot().lookupAll(".button").stream()
                .filter((node) -> node instanceof Button button && "Save Properties".equals(button.getText()))
                .map(Button.class::cast).findFirst().orElseThrow().fire());
        WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, () -> !dialog.isShowing());
        WaitForAsyncUtils.waitForFxEvents();
    }

    // review of plan 4: after a waypoint without date the dialog showed no date for a waypoint with the same date as before
    @Test
    public void untouchedDateStaysAfterWaypointWithoutDate(final FxRobot robot) throws TimeoutException, IOException {
        final List<GPXWaypoint> waypoints = load(robot, UiTestSupport.waitUntilStarted(manager));
        robot.interact(() -> waypoints.get(1).setDate(null));

        editAndSave(robot, waypoints.subList(0, 1));
        editAndSave(robot, waypoints.subList(1, 2));
        Assertions.assertNull(waypoints.get(1).getDate());
        editAndSave(robot, waypoints.subList(0, 1));
        Assertions.assertEquals(Instant.parse("2026-06-01T10:00:00Z"), dateOf(waypoints.get(0)));

        // the same with several waypoints
        editAndSave(robot, waypoints.subList(1, 2));
        editAndSave(robot, List.of(waypoints.get(0), waypoints.get(2)));
        Assertions.assertEquals(Instant.parse("2026-06-01T10:00:00Z"), dateOf(waypoints.get(0)));
        Assertions.assertEquals(Instant.parse("2026-06-01T10:30:00Z"), dateOf(waypoints.get(2)));
    }

    private static Instant dateOf(final GPXWaypoint waypoint) {
        return waypoint.getDate() == null ? null : waypoint.getDate().toInstant();
    }

    private List<GPXWaypoint> load(final FxRobot robot, final GPXEditor controller) throws IOException {
        final Path gpx = folder.resolve("dates.gpx");
        Files.writeString(gpx, GPX);
        robot.interact(() -> controller.parseAndAddFiles(List.of(gpx.toFile())));
        WaitForAsyncUtils.waitForFxEvents();
        final TreeTableView<GPXMeasurable> fileList = robot.lookup("#gpxFileListXML").query();
        // undo works on the selected file
        robot.interact(() -> fileList.getSelectionModel().select(fileList.getRoot().getChildren().get(0)));
        WaitForAsyncUtils.waitForFxEvents();
        return List.copyOf(fileList.getRoot().getChildren().get(0).getValue().getGPXTracks().get(0)
                .getGPXTrackSegments().get(0).getGPXWaypoints());
    }

    @Test
    public void undoRestoresDates(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final List<GPXWaypoint> waypoints = load(robot, controller);
        // what the dialog returns
        final GPXWaypoint datapoint = waypoints.get(0).cloneMe(false);
        datapoint.setDate(Date.from(Instant.parse("2026-06-01T09:00:00Z")));

        robot.interact(() -> controller.setWaypointInformation(waypoints, datapoint));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(List.of("09:00", "09:10", "09:30"), times(waypoints));

        robot.interact(() -> Assertions.assertTrue(controller.undoAction(), "undo"));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(List.of("10:00", "10:10", "10:30"), times(waypoints));

        robot.interact(() -> Assertions.assertTrue(controller.redoAction(), "redo"));
        WaitForAsyncUtils.waitForFxEvents();
        Assertions.assertEquals(List.of("09:00", "09:10", "09:30"), times(waypoints));
    }
}