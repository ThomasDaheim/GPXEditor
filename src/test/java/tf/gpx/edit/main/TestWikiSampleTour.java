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
import java.nio.file.Path;
import java.util.List;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXWaypoint;

/**
 * The calculated tour shown in the screenshots of the wiki (plan 7).
 */
public class TestWikiSampleTour {
    @TempDir
    Path folder;

    private GPXFile tour;

    @BeforeEach
    public void setUp() throws IOException {
        final Path file = folder.resolve("tour.gpx");
        WikiSampleTour.write(file, Path.of("src", "test", "resources"));
        tour = new GPXFile(file.toFile());
    }

    private static List<GPXWaypoint> waypoints(final GPXTrack track) {
        return track.getGPXTrackSegments().get(0).getGPXWaypoints();
    }

    @Test
    public void hasAllParts() {
        Assertions.assertEquals(List.of("Day 1", "Day 2", "Day 3"), tour.getGPXTracks().stream().map(GPXTrack::getName).toList());
        Assertions.assertEquals(1, tour.getGPXRoutes().size());
        Assertions.assertEquals(5, tour.getGPXRoutes().get(0).getGPXWaypoints().size());
        Assertions.assertEquals(List.of("Paradise", "Longmire", "Mowich Lake", "Sunrise"), tour.getGPXWaypoints().stream().map(GPXWaypoint::getName).toList());
        Assertions.assertEquals("Around Mount Rainier", tour.getGPXMetadata().getName());
    }

    @Test
    public void allTrackpointsAreInsideOfTheTileWithHeightAndDate() {
        for (GPXTrack track : tour.getGPXTracks()) {
            Assertions.assertTrue(waypoints(track).size() > 100, track.getName());
            for (GPXWaypoint waypoint : waypoints(track)) {
                Assertions.assertTrue(waypoint.getLatitude() >= 46 && waypoint.getLatitude() <= 47, "latitude " + waypoint.getLatitude());
                Assertions.assertTrue(waypoint.getLongitude() >= -122 && waypoint.getLongitude() <= -121, "longitude " + waypoint.getLongitude());
                Assertions.assertTrue(waypoint.getElevation() >= 500 && waypoint.getElevation() <= 4400, "elevation " + waypoint.getElevation());
                Assertions.assertNotNull(waypoint.getDate());
            }
        }
    }

    @Test
    public void datesIncreaseAndSecondDayHasABreak() {
        for (GPXTrack track : tour.getGPXTracks()) {
            for (int i = 1; i < waypoints(track).size(); i++) {
                Assertions.assertTrue(waypoints(track).get(i).getDate().after(waypoints(track).get(i - 1).getDate()), track.getName() + " " + i);
            }
        }
        // 45 points around the place of the break, one per minute
        Assertions.assertEquals(waypoints(tour.getGPXTracks().get(0)).size() + 45, waypoints(tour.getGPXTracks().get(1)).size(), 1);
    }

    @Test
    public void eachDayHasItsLineStyle() {
        final List<GPXTrack> tracks = tour.getGPXTracks();
        Assertions.assertEquals(Color.web("#D2691E"), tracks.get(0).getLineStyle().getColor());
        Assertions.assertEquals(Color.web("#1E90FF"), tracks.get(1).getLineStyle().getColor());
        Assertions.assertEquals(Color.web("#2E8B57"), tracks.get(2).getLineStyle().getColor());
        Assertions.assertEquals(4.0, tracks.get(0).getLineStyle().getWidth());
        Assertions.assertEquals(0.7, tracks.get(2).getLineStyle().getOpacity());
    }
}
