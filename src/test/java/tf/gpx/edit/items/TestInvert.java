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
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Inverting mirrors the times (decision F7): t' = start + end - t for the inverted element, the duration stays positive.
 */
public class TestInvert {
    // two segments with a break of 30 minutes, a route with times
    private static final String TRACK_AND_ROUTE = gpx("""
              <rte><name>R</name>
                <rtept lat="47.50" lon="11.5"><time>2026-06-01T12:00:00Z</time></rtept>
                <rtept lat="47.51" lon="11.5"><time>2026-06-01T12:10:00Z</time></rtept>
                <rtept lat="47.52" lon="11.5"><time>2026-06-01T12:30:00Z</time></rtept>
              </rte>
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
            """);
    private static final List<String> FIRST_SEGMENT = List.of("46.50@01 10:00", "46.51@01 10:10", "46.52@01 10:30");
    private static final List<String> SECOND_SEGMENT = List.of("46.53@01 11:00", "46.54@01 11:10");

    @TempDir
    Path folder;

    private static String gpx(final String content) {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
            """ + content + "</gpx>\n";
    }

    private GPXFile file(final String content) throws IOException {
        final Path gpx = folder.resolve("invert.gpx");
        Files.writeString(gpx, content);
        return new GPXFile(gpx.toFile());
    }

    // "latitude@day hour:minute" in UTC, "-" without time
    private static List<String> points(final List<GPXWaypoint> waypoints) {
        final SimpleDateFormat format = new SimpleDateFormat("dd HH:mm", Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return waypoints.stream().map((point) -> String.format(Locale.ROOT, "%.2f@%s", point.getLatitude(),
                point.getDate() == null ? "-" : format.format(point.getDate()))).toList();
    }

    private static List<String> segment(final GPXFile file, final int track, final int segment) {
        return points(file.getGPXTracks().get(track).getGPXTrackSegments().get(segment).getGPXWaypoints());
    }

    @Test
    public void trackMirrorsOverWholeTrack() throws IOException {
        final GPXFile file = file(TRACK_AND_ROUTE);
        final GPXTrack track = file.getGPXTracks().get(0);
        Assertions.assertEquals(TimeUnit.MINUTES.toMillis(40), track.getCumulativeDuration());
        Assertions.assertEquals(TimeUnit.MINUTES.toMillis(70), track.getOverallDuration());

        track.invert();

        Assertions.assertEquals(List.of("46.54@01 10:00", "46.53@01 10:10"), segment(file, 0, 0));
        Assertions.assertEquals(List.of("46.52@01 10:40", "46.51@01 11:00", "46.50@01 11:10"), segment(file, 0, 1));
        Assertions.assertEquals(TimeUnit.MINUTES.toMillis(40), track.getCumulativeDuration());
        Assertions.assertEquals(TimeUnit.MINUTES.toMillis(70), track.getOverallDuration());
        // not part of the track
        Assertions.assertEquals(List.of("47.50@01 12:00", "47.51@01 12:10", "47.52@01 12:30"), points(file.getGPXRoutes().get(0).getGPXWaypoints()));
    }

    @Test
    public void segmentMirrorsOverItself() throws IOException {
        final GPXFile file = file(TRACK_AND_ROUTE);

        file.getGPXTracks().get(0).getGPXTrackSegments().get(0).invert();

        Assertions.assertEquals(List.of("46.52@01 10:00", "46.51@01 10:20", "46.50@01 10:30"), segment(file, 0, 0));
        Assertions.assertEquals(SECOND_SEGMENT, segment(file, 0, 1));
    }

    @Test
    public void routeMirrorsOverItself() throws IOException {
        final GPXFile file = file(TRACK_AND_ROUTE);
        // inverted with its file: over its own times, not over those of the tracks
        file.invert();
        Assertions.assertEquals(List.of("47.52@01 12:00", "47.51@01 12:20", "47.50@01 12:30"), points(file.getGPXRoutes().get(0).getGPXWaypoints()));
        Assertions.assertEquals(List.of("46.54@01 10:00", "46.53@01 10:10"), segment(file, 0, 0));

        // inverted alone
        file.getGPXRoutes().get(0).invert();
        Assertions.assertEquals(List.of("47.50@01 12:00", "47.51@01 12:10", "47.52@01 12:30"), points(file.getGPXRoutes().get(0).getGPXWaypoints()));
    }

    @Test
    public void invertTwiceRestoresEverything() throws IOException {
        final GPXFile file = file(TRACK_AND_ROUTE);
        final GPXTrack track = file.getGPXTracks().get(0);
        final GPXRoute route = file.getGPXRoutes().get(0);
        final List<String> routeBefore = points(route.getGPXWaypoints());
        for (GPXLineItem item : List.of(file, track, track.getGPXTrackSegments().get(0), route)) {
            item.invert();
            item.invert();

            Assertions.assertEquals(FIRST_SEGMENT, segment(file, 0, 0), item.getType().toString());
            Assertions.assertEquals(SECOND_SEGMENT, segment(file, 0, 1), item.getType().toString());
            Assertions.assertEquals(routeBefore, points(route.getGPXWaypoints()), item.getType().toString());
        }
    }

    @Test
    public void unorderedTimesCanBeRestored() throws IOException {
        final GPXFile file = file(gpx("""
              <trk><name>T</name><trkseg>
                <trkpt lat="46.50" lon="11.5"><time>2026-06-01T10:00:00Z</time></trkpt>
                <trkpt lat="46.51" lon="11.5"><time>2026-06-01T10:30:00Z</time></trkpt>
                <trkpt lat="46.52" lon="11.5"><time>2026-06-01T10:10:00Z</time></trkpt>
              </trkseg></trk>
            """));
        final List<String> before = segment(file, 0, 0);
        // earliest and latest time, not those of the first and the last point
        file.getGPXTracks().get(0).invert();
        Assertions.assertEquals(List.of("46.52@01 10:20", "46.51@01 10:00", "46.50@01 10:30"), segment(file, 0, 0));

        file.getGPXTracks().get(0).invert();
        Assertions.assertEquals(before, segment(file, 0, 0));
    }

    @Test
    public void fileMirrorsTracksTogetherAndKeepsWaypoints() throws IOException {
        final GPXFile file = file(gpx("""
              <wpt lat="45.00" lon="11.5"><time>2026-06-01T08:00:00Z</time><name>POI</name></wpt>
              <trk><name>A</name><trkseg>
                <trkpt lat="46.50" lon="11.5"><time>2026-06-01T10:00:00Z</time></trkpt>
                <trkpt lat="46.51" lon="11.5"><time>2026-06-01T11:00:00Z</time></trkpt>
              </trkseg></trk>
              <trk><name>B</name><trkseg>
                <trkpt lat="46.60" lon="11.5"><time>2026-06-02T10:00:00Z</time></trkpt>
                <trkpt lat="46.61" lon="11.5"><time>2026-06-02T12:00:00Z</time></trkpt>
              </trkseg></trk>
            """));

        file.invert();

        // the break of 23 hours stays
        Assertions.assertEquals("B", file.getGPXTracks().get(0).getName());
        Assertions.assertEquals(List.of("46.61@01 10:00", "46.60@01 12:00"), segment(file, 0, 0));
        Assertions.assertEquals(List.of("46.51@02 11:00", "46.50@02 12:00"), segment(file, 1, 0));
        Assertions.assertEquals(List.of("45.00@01 08:00"), points(file.getGPXWaypoints()));
    }

    @Test
    public void pointsWithoutTimeStayWithout() throws IOException {
        final GPXFile file = file(gpx("""
              <trk><name>none</name><trkseg>
                <trkpt lat="46.50" lon="11.5"/>
                <trkpt lat="46.51" lon="11.5"/>
              </trkseg></trk>
              <trk><name>some</name><trkseg>
                <trkpt lat="46.60" lon="11.5"><time>2026-06-01T10:00:00Z</time></trkpt>
                <trkpt lat="46.61" lon="11.5"/>
                <trkpt lat="46.62" lon="11.5"><time>2026-06-01T10:30:00Z</time></trkpt>
              </trkseg></trk>
            """));

        file.getGPXTracks().forEach(GPXTrack::invert);

        Assertions.assertEquals(List.of("46.51@-", "46.50@-"), segment(file, 0, 0));
        Assertions.assertEquals(List.of("46.62@01 10:00", "46.61@-", "46.60@01 10:30"), segment(file, 1, 0));
    }
}