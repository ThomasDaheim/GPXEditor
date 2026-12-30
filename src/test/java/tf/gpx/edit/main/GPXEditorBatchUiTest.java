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
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import tf.gpx.edit.algorithms.reducer.WaypointReduction;
import tf.gpx.edit.helper.GPXStructureHelper;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXWaypoint;

/**
 * Command line processing works without the window of GPXEditor (plan 7). It runs on the JavaFX thread - as GPXEditorManager
 * does it.
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class GPXEditorBatchUiTest {
    // nearly a straight line: the points in the middle are less than 1 m beside it
    private static final String POINTS = """
            <%1$s lat="47.0000" lon="11.0000"/>
            <%1$s lat="47.0100" lon="11.00001"/>
            <%1$s lat="47.0200" lon="11.0000"/>
            <%1$s lat="47.0300" lon="11.00001"/>
            <%1$s lat="47.0400" lon="11.0000"/>
            """;
    // the first point is far away from all others - "fixTracks" checks the start and the end of a track
    private static final String OUTLIER = """
            <trkpt lat="47.5000" lon="11.5000"/>
            <trkpt lat="47.0000" lon="11.0000"/>
            <trkpt lat="47.0001" lon="11.0000"/>
            <trkpt lat="47.0002" lon="11.0000"/>
            <trkpt lat="47.0003" lon="11.0000"/>
            """;

    @TempDir
    Path folder;

    @BeforeEach
    public void setUp() {
        GPXStructureHelper.getInstance().setCallback(GPXEditorBatch.getInstance());
    }

    @AfterEach
    public void tearDown() {
        // GPXEditor is started only once per JVM - the following tests need it as callback again
        GPXStructureHelper.getInstance().setCallback(UiTestSupport.runningController());
    }

    private GPXFile load(final String content) throws IOException {
        final Path file = folder.resolve("batch.gpx");
        Files.writeString(file, "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<gpx version=\"1.1\" creator=\"test\" xmlns=\"http://www.topografix.com/GPX/1/1\">" + content + "</gpx>");
        return new GPXFile(file.toFile());
    }

    private static List<Double> latitudes(final List<GPXWaypoint> waypoints) {
        return waypoints.stream().map(GPXWaypoint::getLatitude).collect(Collectors.toList());
    }

    @ParameterizedTest
    @EnumSource(value = WaypointReduction.ReductionAlgorithm.class, names = {"DouglasPeucker", "VisvalingamWhyatt", "ReumannWitkam"})
    public void reducesTracksAndRoutes(final WaypointReduction.ReductionAlgorithm algorithm, final FxRobot robot) throws IOException {
        final GPXFile file = load("<rte>" + POINTS.formatted("rtept") + "</rte><trk><trkseg>" + POINTS.formatted("trkpt") + "</trkseg></trk>");

        robot.interact(() -> GPXStructureHelper.getInstance().reduceGPXMeasurables(List.of(file), algorithm, 50.0));

        final List<Double> track = latitudes(file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints());
        Assertions.assertTrue(track.size() < 5, "nothing removed: " + track);
        Assertions.assertEquals(47.0, track.get(0));
        Assertions.assertEquals(47.04, track.get(track.size() - 1));
        Assertions.assertEquals(track, latitudes(file.getGPXRoutes().get(0).getGPXWaypoints()));
    }

    @Test
    public void removesOutlierInAllTracks(final FxRobot robot) throws IOException {
        final GPXFile file = load("<trk><trkseg>" + OUTLIER + "</trkseg></trk><trk><trkseg>" + OUTLIER + "</trkseg></trk>");

        robot.interact(() -> GPXStructureHelper.getInstance().fixGPXMeasurables(List.of(file), 1000.0));

        for (int track = 0; track < 2; track++) {
            Assertions.assertEquals(List.of(47.0, 47.0001, 47.0002, 47.0003),
                    latitudes(file.getGPXTracks().get(track).getGPXTrackSegments().get(0).getGPXWaypoints()));
        }
    }
}
