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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import tf.geo.LatLon;
import tf.geo.service.GeoServiceException;
import tf.geo.service.SrtmElevationProvider;
import tf.geo.service.SrtmInterpolation;

/**
 * Calculated tour for the screenshots of the wiki (plan 7): around Mount Rainier in three days, heights from the SRTM tile of
 * the tests. Always the same file - and no real, private tour.
 */
final class WikiSampleTour {
    /** Where "Edit properties" and the horizon are shown. */
    static final LatLon PARADISE = new LatLon(46.7860, -121.7350);
    private static final LatLon SUMMIT = new LatLon(46.8523, -121.7603);
    private static final double METERS_PER_DEGREE = 111195;
    private static final double RADIUS = 8500;
    private static final double POINT_DISTANCE = 100;
    // fine steps to measure the length of the round
    private static final int STEPS = 36000;
    // 07:00 in summer at Mount Rainier
    private static final Instant START = Instant.parse("2025-07-12T14:00:00Z");
    private static final int BREAK_MINUTES = 45;

    private record Point(LatLon position, double elevation, Instant time) {
    }

    private record Place(String name, String symbol, LatLon position) {
    }

    private static final List<Place> PLACES = List.of(
            new Place("Paradise", "Lodge", PARADISE),
            new Place("Longmire", "Trail Head", new LatLon(46.7500, -121.8128)),
            new Place("Mowich Lake", "Campground", new LatLon(46.9326, -121.8637)),
            new Place("Sunrise", "Scenic Area", new LatLon(46.9147, -121.6420)));

    private static final List<LatLon> ROUTE = List.of(PARADISE, new LatLon(46.7760, -121.7560), new LatLon(46.7680, -121.7800),
            new LatLon(46.7590, -121.7980), new LatLon(46.7500, -121.8128));

    private static final List<String> COLORS = List.of("D2691E", "1E90FF", "2E8B57");
    private static final List<String> OPACITIES = List.of("1.0", "1.0", "0.7");

    private WikiSampleTour() {
    }

    /**
     * Writes the tour: three tracks with line style, one route, four waypoints and metadata.
     *
     * @param gpxFile file to write
     * @param srtmFolder folder with N46W122.hgt
     * @throws IOException if the file can't be written or the heights can't be read
     */
    static void write(final Path gpxFile, final Path srtmFolder) throws IOException {
        final SrtmElevationProvider heights = new SrtmElevationProvider(srtmFolder, SrtmInterpolation.BILINEAR);
        final List<LatLon> round = round();
        final int perDay = round.size() / COLORS.size();

        final StringBuilder gpx = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="GPXEditor" xmlns="http://www.topografix.com/GPX/1/1" xmlns:gpx_style="http://www.topografix.com/GPX/gpx_style/0/2">
                  <metadata>
                    <name>Around Mount Rainier</name>
                    <desc>Calculated sample tour - not a real trail</desc>
                    <author><name>GPXEditor</name></author>
                    <time>2025-07-12T14:00:00Z</time>
                    <keywords>sample, hiking</keywords>
                    <bounds minlat="46.75" minlon="-121.9" maxlat="46.95" maxlon="-121.62"/>
                  </metadata>
                """);
        final List<Double> placeHeights = elevations(heights, PLACES.stream().map(Place::position).toList());
        for (int i = 0; i < PLACES.size(); i++) {
            gpx.append(String.format(Locale.ROOT, "  <wpt %s><ele>%.1f</ele><name>%s</name><sym>%s</sym></wpt>%n",
                    attributes(PLACES.get(i).position()), placeHeights.get(i), PLACES.get(i).name(), PLACES.get(i).symbol()));
        }
        gpx.append("  <rte><name>Paradise - Longmire</name><number>1</number>\n");
        final List<Double> routeHeights = elevations(heights, ROUTE);
        for (int i = 0; i < ROUTE.size(); i++) {
            gpx.append(String.format(Locale.ROOT, "    <rtept %s><ele>%.1f</ele></rtept>%n", attributes(ROUTE.get(i)), routeHeights.get(i)));
        }
        gpx.append("  </rte>\n");
        for (int day = 0; day < COLORS.size(); day++) {
            final List<LatLon> positions = round.subList(day * perDay, day == COLORS.size() - 1 ? round.size() : (day + 1) * perDay);
            gpx.append(String.format("  <trk><name>Day %1$d</name><number>%1$d</number><extensions><gpx_style:line><gpx_style:color>%2$s</gpx_style:color>"
                    + "<gpx_style:opacity>%3$s</gpx_style:opacity><gpx_style:width>4</gpx_style:width></gpx_style:line></extensions><trkseg>%n",
                    day + 1, COLORS.get(day), OPACITIES.get(day)));
            for (Point point : walk(positions, elevations(heights, positions), START.plusSeconds(day * 24L * 3600), day == 1)) {
                gpx.append(String.format(Locale.ROOT, "    <trkpt %s><ele>%.1f</ele><time>%s</time></trkpt>%n",
                        attributes(point.position()), point.elevation(), point.time()));
            }
            gpx.append("  </trkseg></trk>\n");
        }
        Files.writeString(gpxFile, gpx.append("</gpx>\n"));
    }

    private static String attributes(final LatLon position) {
        return String.format(Locale.ROOT, "lat=\"%.6f\" lon=\"%.6f\"", position.latitude(), position.longitude());
    }

    private static List<Double> elevations(final SrtmElevationProvider heights, final List<LatLon> positions) throws IOException {
        try {
            return heights.elevations(positions).stream().map(OptionalDouble::orElseThrow).toList();
        } catch (GeoServiceException ex) {
            throw new IOException(ex);
        }
    }

    // around the summit with some bends, one point every 100 m
    private static List<LatLon> round() {
        final List<LatLon> result = new ArrayList<>();
        LatLon last = null;
        double distance = POINT_DISTANCE;
        for (int step = 0; step < STEPS; step++) {
            final double angle = 2 * Math.PI * step / STEPS;
            final double radius = RADIUS * (1 + 0.12 * Math.sin(5 * angle) + 0.05 * Math.sin(11 * angle));
            final LatLon position = move(SUMMIT, radius * Math.sin(angle), radius * Math.cos(angle));
            distance += last != null ? distance(last, position) : 0;
            if (distance >= POINT_DISTANCE) {
                result.add(position);
                distance = 0;
            }
            last = position;
        }
        return result;
    }

    private static LatLon move(final LatLon from, final double east, final double north) {
        return new LatLon(from.latitude() + north / METERS_PER_DEGREE,
                from.longitude() + east / (METERS_PER_DEGREE * Math.cos(Math.toRadians(from.latitude()))));
    }

    private static double distance(final LatLon from, final LatLon to) {
        final double north = (to.latitude() - from.latitude()) * METERS_PER_DEGREE;
        final double east = (to.longitude() - from.longitude()) * METERS_PER_DEGREE * Math.cos(Math.toRadians(from.latitude()));
        return Math.hypot(north, east);
    }

    // slower where it is steep - with one speed for all points the charts and distributions would show nothing
    private static List<Point> walk(final List<LatLon> positions, final List<Double> elevations, final Instant start, final boolean withBreak) {
        final List<Point> result = new ArrayList<>();
        Instant time = start;
        for (int i = 0; i < positions.size(); i++) {
            if (i > 0) {
                final double meters = distance(positions.get(i - 1), positions.get(i));
                final double slope = (elevations.get(i) - elevations.get(i - 1)) / meters;
                final double kmPerHour = Math.max(1.5, 5.0 * Math.exp(-1.5 * Math.abs(slope + 0.05)));
                time = time.plusSeconds(Math.round(meters / kmPerHour * 3.6));
            }
            result.add(new Point(positions.get(i), elevations.get(i), time));
            if (withBreak && i == positions.size() / 2) {
                for (int minute = 1; minute <= BREAK_MINUTES; minute++) {
                    time = time.plusSeconds(60);
                    final LatLon near = move(positions.get(i), 8 * Math.sin(minute * 2.4), 8 * Math.cos(minute * 1.7));
                    result.add(new Point(near, elevations.get(i), time));
                }
            }
        }
        return result;
    }
}
