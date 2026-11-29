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
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tf.geo.LatLon;
import tf.geo.service.SrtmInterpolation;
import tf.geo.service.SrtmTile;
import tf.gpx.edit.elevation.ElevationProviderOptions;
import tf.gpx.edit.elevation.IElevationProvider;
import tf.gpx.edit.elevation.SRTMDataOptions;
import tf.gpx.edit.items.GPXFile;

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
