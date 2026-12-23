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
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TreeTableView;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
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
import tf.gpx.edit.algorithms.ExecuteAlgorithm;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXWaypoint;

/**
 * "Find Stationaries" with "Find impacted only" keeps all waypoints and shows the found ones in red in the waypoint list.
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class FindStationariesUiTest {
    private static final int WALK = 3;
    private static final int STOP = 40;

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

    // a few points 1 km apart, 40 minutes jumping to and fro within some meters, a few points 1 km apart
    private static String gpx() {
        final StringBuilder points = new StringBuilder();
        final Instant begin = Instant.parse("2026-06-01T10:00:00Z");
        for (int i = 0; i < WALK + STOP + WALK; i++) {
            final int stop = Math.clamp(i - WALK, 0, STOP - 1);
            final double walk = (i < WALK) ? (i - WALK) * 0.01 : Math.max(0, i - WALK - STOP + 1) * 0.01;
            points.append("<trkpt lat=\"").append(46.5 + walk + (stop % 2) * 0.0001).append("\" lon=\"").append(11.5 + stop * 0.000005)
                    .append("\"><time>").append(begin.plusSeconds(60L * i)).append("</time></trkpt>\n");
        }
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><name>T</name><trkseg>
            """ + points + "</trkseg></trk></gpx>";
    }

    private static MenuItem menuItem(final List<MenuItem> items, final String text) {
        for (MenuItem item : items) {
            final MenuItem found = text.equals(item.getText()) ? item : (item instanceof Menu menu ? menuItem(menu.getItems(), text) : null);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static void findOnly(final FxRobot robot) throws TimeoutException {
        final MenuItem stationaries = robot.lookup((node) -> node instanceof MenuBar).queryAllAs(MenuBar.class).stream()
                .map((bar) -> menuItem(List.copyOf(bar.getMenus()), "Find Stationaries")).filter((item) -> item != null).findFirst().orElseThrow();
        // a stage - must be created on the JavaFX thread
        final ExecuteAlgorithm dialog = WaitForAsyncUtils.waitForAsyncFx(10000, ExecuteAlgorithm::getInstance);
        // returns only after the dialog is closed
        Platform.runLater(stationaries::fire);
        WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, dialog::isShowing);
        robot.interact(() -> {
            ((CheckBox) dialog.getScene().getRoot().lookup(".check-box")).setSelected(true);
            dialog.getScene().getRoot().lookupAll(".button").stream()
                    .filter((node) -> node instanceof Button button && "Execute".equals(button.getText()))
                    .map(Button.class::cast).findFirst().orElseThrow().fire();
        });
        WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, () -> !dialog.isShowing());
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    public void foundWaypointsAreShownInRed(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        GPXEditorPreferences.CLUSTER_RADIUS.put(50.0);
        GPXEditorPreferences.CLUSTER_COUNT.put(30);
        GPXEditorPreferences.CLUSTER_DURATION.put(15);
        final Path gpx = folder.resolve("stationaries.gpx");
        Files.writeString(gpx, gpx());
        robot.interact(() -> controller.parseAndAddFiles(List.of(gpx.toFile())));
        WaitForAsyncUtils.waitForFxEvents();
        final TreeTableView<GPXMeasurable> fileList = robot.lookup("#gpxFileListXML").query();
        robot.interact(() -> fileList.getSelectionModel().select(fileList.getRoot().getChildren().get(0)));
        WaitForAsyncUtils.waitForFxEvents();
        final TableView<GPXWaypoint> waypoints = robot.lookup("#gpxTrackList").query();
        Assertions.assertEquals(WALK + STOP + WALK, waypoints.getItems().size());

        findOnly(robot);

        Assertions.assertEquals(WALK + STOP + WALK, waypoints.getItems().size(), "nothing is removed");
        Assertions.assertTrue(waypoints.getItems().filtered(GPXWaypoint::isHighlight).size() >= 30, "stop is found");
        // the list as shown: found waypoints in red, the others not
        robot.interact(() -> waypoints.scrollTo(0));
        WaitForAsyncUtils.waitForFxEvents();
        final List<TableRow<?>> rows = waypoints.lookupAll(".table-row-cell").stream().<TableRow<?>>map((node) -> (TableRow<?>) node)
                .filter((row) -> row.isVisible() && row.getItem() instanceof GPXWaypoint).toList();
        Assertions.assertTrue(rows.stream().anyMatch((row) -> ((GPXWaypoint) row.getItem()).isHighlight()), "found waypoint is visible");
        for (TableRow<?> row : rows) {
            final List<Paint> fills = row.getBackground() == null ? List.of()
                    : row.getBackground().getFills().stream().map((fill) -> fill.getFill()).toList();
            Assertions.assertEquals(((GPXWaypoint) row.getItem()).isHighlight(), fills.contains(Color.FIREBRICK),
                    "row " + row.getIndex() + " " + row.getStyleClass() + " " + fills);
        }
    }
}
