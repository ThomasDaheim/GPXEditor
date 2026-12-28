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
package tf.gpx.edit.worker;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tf.geo.LatLon;
import tf.geo.service.SrtmInterpolation;
import tf.geo.service.SrtmTile;
import tf.gpx.edit.elevation.ElevationProviderOptions;
import tf.gpx.edit.elevation.IElevationProvider;
import tf.gpx.edit.elevation.SRTMDataOptions;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXWaypoint;

/**
 * Assigning elevations: which points get one, which tiles are needed (plan 2a).
 */
public class TestAssignElevationWorker {
    @Test
    public void missingOnlyKeepsExistingElevation() {
        // "Only assign for missing elevations": before plan 2a exactly the points WITH an elevation were assigned
        Assertions.assertTrue(GPXAssignElevationWorker.needsElevation(false, IElevationProvider.NO_ELEVATION));
        Assertions.assertFalse(GPXAssignElevationWorker.needsElevation(false, 500.0));
        // "Always assign elevation"
        Assertions.assertTrue(GPXAssignElevationWorker.needsElevation(true, IElevationProvider.NO_ELEVATION));
        Assertions.assertTrue(GPXAssignElevationWorker.needsElevation(true, 500.0));
    }

    @Test
    public void missingOnlyAsksOnlyForPointsWithoutElevation(@TempDir final Path folder) throws IOException {
        // final review of plan 2a: the worker has to use the assign mode of its options - two points with, one without
        // elevation; the SRTM folder is empty, so no elevation is found and nothing is written (no editor needed)
        final Path gpx = folder.resolve("three.gpx");
        Files.writeString(gpx, """
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
                  <wpt lat="46.5" lon="11.5"><ele>500</ele><name>A</name></wpt>
                  <wpt lat="46.6" lon="11.6"><ele>600</ele><name>B</name></wpt>
                  <wpt lat="46.7" lon="11.7"><name>C</name></wpt>
                </gpx>
                """);

        final GPXAssignElevationWorker missingOnly = worker(ElevationProviderOptions.AssignMode.MISSING_ONLY, folder);
        new GPXFile(gpx.toFile()).acceptVisitor(missingOnly);
        Assertions.assertEquals(2, missingOnly.getAlreadyHeightCount());
        Assertions.assertEquals(1, missingOnly.getNoHeightCount());

        final GPXAssignElevationWorker always = worker(ElevationProviderOptions.AssignMode.ALWAYS, folder);
        new GPXFile(gpx.toFile()).acceptVisitor(always);
        Assertions.assertEquals(0, always.getAlreadyHeightCount());
        Assertions.assertEquals(3, always.getNoHeightCount());
    }

    private static GPXAssignElevationWorker worker(final ElevationProviderOptions.AssignMode mode, final Path srtmFolder) {
        return new GPXAssignElevationWorker(
                new ElevationProviderOptions(mode, ElevationProviderOptions.LookUpMode.SRTM_ONLY),
                new SRTMDataOptions(SrtmInterpolation.NEAREST, srtmFolder.toString()),
                false,
                GPXAssignElevationWorker.WorkMode.ASSIGN_ELEVATION_VALUES);
    }

    @Test
    public void heightWithoutUndoIsSetAtOnce() {
        // no editor needed, the point isn't in any list yet
        final GPXWaypoint waypoint = new GPXWaypoint(new GPXFile(), 46.52, -121.9);
        final GPXAssignElevationWorker worker = worker(ElevationProviderOptions.AssignMode.ALWAYS, Path.of("src/test/resources"));
        worker.assignElevations(List.of(waypoint));

        Assertions.assertEquals(1, worker.getAssignedHeightCount());
        Assertions.assertTrue(waypoint.getElevation() > 100, "height " + waypoint.getElevation());
    }

    @Test
    public void requiredTilesAreNamedLikeGeoHelper() {
        final GPXFile gpxFile = new GPXFile(new File("src/test/resources/testbasicediting.gpx"));
        final GPXAssignElevationWorker worker = new GPXAssignElevationWorker(
                new ElevationProviderOptions(ElevationProviderOptions.AssignMode.ALWAYS, ElevationProviderOptions.LookUpMode.SRTM_ONLY),
                new SRTMDataOptions(SrtmInterpolation.NEAREST, "."),
                false,
                GPXAssignElevationWorker.WorkMode.CHECK_DATA_FILES);

        gpxFile.acceptVisitor(worker);

        final List<String> expected = gpxFile.getCombinedGPXWaypoints(null).stream()
                .map(waypoint -> SrtmTile.name(new LatLon(waypoint.getLatitude(), waypoint.getLongitude())))
                .distinct().sorted().toList();
        Assertions.assertFalse(expected.isEmpty());
        Assertions.assertEquals(expected, worker.getRequiredSRTMDataFiles().stream().sorted().toList());
    }
}
