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
package tf.gpx.edit.items;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Values derived from the waypoints follow each change of them - findings of plan 4: speed and start time stayed after a
 * changed date, the maximum height after removing the highest point, and the descent of a route missed its first step.
 */
public class TestDerivedValues {
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <rte><name>R</name>
                <rtept lat="46.500" lon="11.500"><ele>%1$d</ele></rtept>
                <rtept lat="46.501" lon="11.500"><ele>%2$d</ele></rtept>
                <rtept lat="46.502" lon="11.500"><ele>%3$d</ele></rtept>
              </rte>
              <trk><name>T</name><trkseg>
                <trkpt lat="46.500" lon="11.500"><ele>%1$d</ele><time>2026-06-01T10:00:00Z</time></trkpt>
                <trkpt lat="46.501" lon="11.500"><ele>%2$d</ele><time>2026-06-01T10:10:00Z</time></trkpt>
                <trkpt lat="46.502" lon="11.500"><ele>%3$d</ele><time>2026-06-01T10:20:00Z</time></trkpt>
              </trkseg></trk>
            </gpx>
            """;

    @TempDir
    Path folder;

    private GPXFile file(final int first, final int second, final int third) throws IOException {
        final Path gpx = folder.resolve("derived.gpx");
        Files.writeString(gpx, GPX.formatted(first, second, third));
        return new GPXFile(gpx.toFile());
    }

    private static Date time(final String time) {
        return Date.from(Instant.parse("2026-06-01T" + time + ":00Z"));
    }

    @Test
    public void speedAndTimesFollowDate() throws IOException {
        final GPXTrackSegment segment = file(100, 100, 100).getGPXTracks().get(0).getGPXTrackSegments().get(0);
        final List<GPXWaypoint> points = segment.getGPXWaypoints();
        // asked before the change - as the tables and charts do when the track is shown
        final double secondSpeed = points.get(1).getSpeed();
        final double thirdSpeed = points.get(2).getSpeed();
        Assertions.assertTrue(secondSpeed > 0.0, "speed " + secondSpeed);
        Assertions.assertEquals(time("10:00"), segment.getStartTime());
        Assertions.assertEquals(time("10:20"), segment.getEndTime());

        // 5 instead of 10 minutes to the second point, 15 instead of 10 to the third
        points.get(1).setDate(time("10:05"));
        Assertions.assertEquals(2.0 * secondSpeed, points.get(1).getSpeed(), secondSpeed / 1000.0);
        Assertions.assertEquals(thirdSpeed * 2.0 / 3.0, points.get(2).getSpeed(), thirdSpeed / 1000.0);

        points.get(0).setDate(time("09:50"));
        points.get(2).setDate(time("10:30"));
        Assertions.assertEquals(time("09:50"), segment.getStartTime());
        Assertions.assertEquals(time("10:30"), segment.getEndTime());
    }

    @Test
    public void routeDescentCountsFirstStep() throws IOException {
        final GPXRoute route = file(300, 200, 150).getGPXRoutes().get(0);
        Assertions.assertEquals(150.0, route.getCumulativeDescent(), 0.001);
        Assertions.assertEquals(0.0, route.getCumulativeAscent(), 0.001);

        route.invert();
        Assertions.assertEquals(0.0, route.getCumulativeDescent(), 0.001);
        Assertions.assertEquals(150.0, route.getCumulativeAscent(), 0.001);
    }

    @Test
    public void maxElevationFollowsRemovedPoint() throws IOException {
        final GPXFile file = file(100, 300, 200);
        for (GPXMeasurable item : List.of(file.getGPXTracks().get(0).getGPXTrackSegments().get(0), file.getGPXRoutes().get(0))) {
            Assertions.assertEquals(300.0, item.getMaxElevation(), 0.001);
            item.getGPXWaypoints().remove(1);
            Assertions.assertEquals(200.0, item.getMaxElevation(), 0.001, item.getType().toString());
        }
    }
}