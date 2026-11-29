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
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Values derived from the elevation follow a change of the elevation - user finding at the check of plan 2a: after
 * "Assign elevation" on a track without elevations slope, +dH and -dH stayed 0 (cached since 2025-06 / 2016).
 */
public class TestElevationChange {
    // a track without elevations, like a route planned in Garmin Desktop
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><name>T</name><trkseg>
                <trkpt lat="46.500" lon="11.500"/>
                <trkpt lat="46.501" lon="11.500"/>
                <trkpt lat="46.502" lon="11.500"/>
              </trkseg></trk>
            </gpx>
            """;

    @TempDir
    Path folder;

    private GPXTrackSegment segment() throws IOException {
        final Path gpx = folder.resolve("no-elevation.gpx");
        Files.writeString(gpx, GPX);
        return new GPXFile(gpx.toFile()).getGPXTracks().get(0).getGPXTrackSegments().get(0);
    }

    @Test
    public void derivedValuesFollowTheElevation() throws IOException {
        final GPXTrackSegment segment = segment();
        final List<GPXWaypoint> points = segment.getGPXWaypoints();
        // asked before the change - as the tables and charts do when the track is shown
        Assertions.assertEquals(0.0, points.get(1).getElevationDiff(), 0.001);
        Assertions.assertEquals(0.0, points.get(1).getSlope(), 0.001);
        Assertions.assertEquals(0.0, segment.getCumulativeAscent(), 0.001);
        Assertions.assertEquals(0.0, segment.getCumulativeDescent(), 0.001);

        points.get(0).setElevation(100.0);
        points.get(1).setElevation(200.0);
        points.get(2).setElevation(150.0);

        Assertions.assertEquals(100.0, points.get(1).getElevationDiff(), 0.001);
        Assertions.assertTrue(points.get(1).getSlope() > 0.0, "slope " + points.get(1).getSlope());
        // the next point depends on the elevation of the changed one as well
        Assertions.assertEquals(-50.0, points.get(2).getElevationDiff(), 0.001);
        Assertions.assertEquals(100.0, segment.getCumulativeAscent(), 0.001);
        Assertions.assertEquals(50.0, segment.getCumulativeDescent(), 0.001);
    }

    @Test
    public void derivedValuesFollowThePosition() throws IOException {
        final GPXTrackSegment segment = segment();
        final List<GPXWaypoint> points = segment.getGPXWaypoints();
        final double before = points.get(1).getDistance();
        final double lengthBefore = segment.getLength();

        // e.g. a marker dragged on the map
        points.get(1).setLatitude(46.511);

        Assertions.assertTrue(points.get(1).getDistance() > before * 5, "distance " + points.get(1).getDistance());
        Assertions.assertTrue(points.get(2).getDistance() > before * 5, "distance of the next " + points.get(2).getDistance());
        Assertions.assertTrue(segment.getLength() > lengthBefore * 5, "length " + segment.getLength());
    }
}
