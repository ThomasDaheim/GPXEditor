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
package tf.gpx.edit.actions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXWaypoint;

/**
 * "Edit waypoint(s)": a new date of the first waypoint moves all edited ones - finding of plan 4: an earlier date moved
 * them later, a cleared date was an error.
 */
public class TestShiftDates {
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

    @TempDir
    Path folder;

    private List<GPXWaypoint> waypoints() throws IOException {
        final Path gpx = folder.resolve("dates.gpx");
        Files.writeString(gpx, GPX);
        return new GPXFile(gpx.toFile()).getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints();
    }

    private static Date time(final String time) {
        return Date.from(Instant.parse("2026-06-01T" + time + ":00Z"));
    }

    private static List<Date> dates(final List<GPXWaypoint> waypoints) {
        return waypoints.stream().map(GPXWaypoint::getDate).toList();
    }

    @Test
    public void earlierDateShiftsBack() throws IOException {
        final List<GPXWaypoint> waypoints = waypoints();
        UpdateWaypointInformationAction.shiftDates(waypoints, waypoints.get(0).getDate(), time("09:00"));
        Assertions.assertEquals(List.of(time("09:00"), time("09:10"), time("09:30")), dates(waypoints));
    }

    @Test
    public void laterDateShiftsForward() throws IOException {
        final List<GPXWaypoint> waypoints = waypoints();
        UpdateWaypointInformationAction.shiftDates(waypoints, waypoints.get(0).getDate(), time("11:00"));
        Assertions.assertEquals(List.of(time("11:00"), time("11:10"), time("11:30")), dates(waypoints));
    }

    // decision of the user 23.12.2026: the new start time would be a jump back in the middle of the track
    @Test
    public void waypointWithoutDateStaysWithout() throws IOException {
        final List<GPXWaypoint> waypoints = waypoints();
        waypoints.get(1).setDate(null);
        UpdateWaypointInformationAction.shiftDates(waypoints, waypoints.get(0).getDate(), time("09:00"));
        Assertions.assertEquals(time("09:00"), waypoints.get(0).getDate());
        Assertions.assertNull(waypoints.get(1).getDate());
        Assertions.assertEquals(time("09:30"), waypoints.get(2).getDate());
    }

    @Test
    public void clearedDateRemovesDates() throws IOException {
        final List<GPXWaypoint> waypoints = waypoints();
        UpdateWaypointInformationAction.shiftDates(waypoints, waypoints.get(0).getDate(), null);
        waypoints.forEach((waypoint) -> Assertions.assertNull(waypoint.getDate()));
    }

    @Test
    public void noOldDateSetsNewDate() throws IOException {
        final List<GPXWaypoint> waypoints = waypoints();
        waypoints.get(0).setDate(null);
        UpdateWaypointInformationAction.shiftDates(waypoints, null, time("09:00"));
        Assertions.assertEquals(List.of(time("09:00"), time("09:00"), time("09:00")), dates(waypoints));
        // a shared object would change all of them at once later
        Assertions.assertNotSame(waypoints.get(0).getDate(), waypoints.get(1).getDate());
        Assertions.assertNotSame(waypoints.get(1).getDate(), waypoints.get(2).getDate());
    }
}