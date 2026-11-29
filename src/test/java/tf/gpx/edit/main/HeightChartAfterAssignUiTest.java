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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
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
import tf.geo.service.SrtmInterpolation;
import tf.gpx.edit.elevation.ElevationProviderOptions;
import tf.gpx.edit.elevation.SRTMDataOptions;
import tf.gpx.edit.helper.GPXStructureHelper;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.viewer.charts.ChartsPane;
import tf.gpx.edit.viewer.charts.HeightChart;
import tf.gpx.edit.worker.GPXAssignElevationWorker;

/**
 * The height chart of a track that had no elevations - user finding at the check of plan 2a: after "Assign elevations"
 * the chart stayed empty, also after selecting the track again. The pane of the charts was hidden once a track without
 * elevations was shown (the charts calculate in the background, the pane looked at their data at once) and nothing showed
 * it again; and after assigning only the tables were refreshed.
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class HeightChartAfterAssignUiTest {
    // a track without elevations near Mount Everest - the SRTM test tile N27E086 has its elevations
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><name>T</name><trkseg>
                <trkpt lat="27.980" lon="86.920"/>
                <trkpt lat="27.985" lon="86.922"/>
                <trkpt lat="27.9881" lon="86.925"/>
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

    private GPXMeasurable loadTrack(final FxRobot robot, final GPXEditor controller) throws IOException {
        final Path gpx = folder.resolve("no-elevation.gpx");
        Files.writeString(gpx, GPX);
        robot.interact(() -> controller.parseAndAddFiles(List.of(gpx.toFile())));
        WaitForAsyncUtils.waitForFxEvents();
        final TreeTableView<GPXMeasurable> fileList = robot.lookup("#gpxFileListXML").query();
        return fileList.getRoot().getChildren().get(0).getValue().getGPXTracks().get(0);
    }

    // what selecting the track does - GPXEditor changes the list
    private static void show(final FxRobot robot, final GPXEditor controller, final GPXMeasurable track) {
        robot.interact(() -> controller.showGPXWaypoints(new ArrayList<>(List.of(track)), true, true));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void assignElevations(final FxRobot robot, final GPXEditor controller, final GPXMeasurable track) throws IOException {
        final Path srtmFolder = Files.createDirectory(folder.resolve("srtm"));
        Files.copy(Path.of("src/test/resources/N27E086.hgt"), srtmFolder.resolve("N27E086.hgt"));
        final GPXAssignElevationWorker worker = new GPXAssignElevationWorker(
                new ElevationProviderOptions(ElevationProviderOptions.AssignMode.ALWAYS, ElevationProviderOptions.LookUpMode.SRTM_ONLY),
                new SRTMDataOptions(SrtmInterpolation.NEAREST, srtmFolder.toString()),
                true,
                GPXAssignElevationWorker.WorkMode.ASSIGN_ELEVATION_VALUES);
        robot.interact(() -> GPXStructureHelper.getInstance().runVisitor(List.of(track), worker));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void waitForVisibleHeightChart() {
        // the charts calculate in a background task
        try {
            WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, () -> HeightChart.getInstance().hasNonZeroData() && ChartsPane.getInstance().isVisible());
        } catch (TimeoutException ex) {
            Assertions.fail("height chart has data: " + HeightChart.getInstance().hasNonZeroData()
                    + ", pane of the charts visible: " + ChartsPane.getInstance().isVisible());
        }
    }

    @Test
    public void chartPaneComesBackWhenTheTrackHasElevations(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXMeasurable track = loadTrack(robot, controller);
        // the user wants to see the charts (button of the map)
        robot.interact(() -> ChartsPane.getInstance().doSetVisible(true));
        show(robot, controller, track);

        assignElevations(robot, controller, track);
        // selected again by the user
        show(robot, controller, track);

        waitForVisibleHeightChart();
    }

    @Test
    public void chartIsDrawnAgainAfterAssigning(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXMeasurable track = loadTrack(robot, controller);
        robot.interact(() -> ChartsPane.getInstance().doSetVisible(true));
        show(robot, controller, track);

        assignElevations(robot, controller, track);
        // what the menu does after the dialog "Assign SRTM height values" - without selecting the track again
        robot.interact(() -> controller.elevationsAssigned(true));

        waitForVisibleHeightChart();
    }
}
