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
package tf.gpx.edit.elevation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tf.geo.LatLon;
import tf.geo.service.SrtmInterpolation;
import tf.gpx.edit.helper.LatLonElev;

/**
 * GPXEditor's elevation lookup on top of GeoHelper - offline: SRTM tiles from the test resources, openrouteservice as
 * a fake (plan 2a, docs/superpowers/plans/2026-11-29-plan-2a-hoehe-zentral.md).
 */
public class TestElevationProvider {
    private static final double DELTA = 0.1;
    private static final LatLonElev EVEREST = new LatLonElev(27.9881, 86.9250);
    private static final LatLonElev RAINIER = new LatLonElev(46.8523, -121.7603);
    private static final LatLonElev COOK = new LatLonElev(-43.5950, 170.1418);
    private static final LatLonElev ACONCAGUA = new LatLonElev(-32.6532, -70.0109);
    private static final double ORS_VALUE = 111.0;

    @TempDir
    Path folder;

    // openrouteservice: the same value everywhere, the asked positions are kept
    private final List<LatLon> orsAsked = new ArrayList<>();
    private final tf.geo.service.ElevationProvider fakeOrs = new tf.geo.service.ElevationProvider() {
        @Override
        public List<OptionalDouble> elevations(List<LatLon> positions) {
            orsAsked.addAll(positions);
            return positions.stream().map(position -> OptionalDouble.of(ORS_VALUE)).toList();
        }

        @Override
        public String name() {
            return "openrouteservice";
        }
    };

    private void copyTiles(String... tiles) throws IOException {
        for (String tile : tiles) {
            Files.copy(Path.of("src/test/resources", tile + ".hgt"), folder.resolve(tile + ".hgt"));
        }
    }

    private IElevationProvider provider(ElevationProviderOptions.LookUpMode mode, SrtmInterpolation interpolation) {
        return new ElevationProviderBuilder(
                new ElevationProviderOptions(ElevationProviderOptions.AssignMode.ALWAYS, mode),
                new SRTMDataOptions(interpolation, folder.toString()))
                .setOpenRouteService(fakeOrs)
                .build();
    }

    @Test
    public void nearestMatchesOldValues() throws IOException {
        copyTiles("N27E086", "N46W122", "S44E170", "S33W071");
        final IElevationProvider provider = provider(ElevationProviderOptions.LookUpMode.SRTM_ONLY, SrtmInterpolation.NEAREST);

        // the values of the former TestSRTM.checkRealValues with NEAREST_ONLY
        Assertions.assertEquals(8840, provider.getElevationForCoordinate(EVEREST).getRight(), DELTA);
        Assertions.assertEquals(4369, provider.getElevationForCoordinate(RAINIER).getRight(), DELTA);
        Assertions.assertEquals(3712, provider.getElevationForCoordinate(COOK).getRight(), DELTA);
        Assertions.assertEquals(6929, provider.getElevationForCoordinate(ACONCAGUA).getRight(), DELTA);
        // the same via the list
        final List<Pair<Boolean, Double>> all = provider.getElevationsForCoordinates(List.of(EVEREST, RAINIER, COOK, ACONCAGUA));
        Assertions.assertEquals(List.of(8840.0, 4369.0, 3712.0, 6929.0), all.stream().map(Pair::getRight).toList());
        Assertions.assertTrue(orsAsked.isEmpty());
    }

    @Test
    public void srtmFirstUsesOrsOnlyForGaps() throws IOException {
        copyTiles("N27E086");
        final IElevationProvider provider = provider(ElevationProviderOptions.LookUpMode.SRTM_FIRST, SrtmInterpolation.NEAREST);

        final List<Pair<Boolean, Double>> result = provider.getElevationsForCoordinates(List.of(EVEREST, RAINIER));

        Assertions.assertEquals(Pair.of(true, 8840.0), result.get(0));
        Assertions.assertEquals(Pair.of(true, ORS_VALUE), result.get(1));
        Assertions.assertEquals(List.of(new LatLon(RAINIER.getLatitude(), RAINIER.getLongitude())), orsAsked);
    }

    @Test
    public void srtmLastUsesSrtmOnlyForGaps() throws IOException {
        copyTiles("N27E086");
        final IElevationProvider provider = provider(ElevationProviderOptions.LookUpMode.SRTM_LAST, SrtmInterpolation.NEAREST);

        final List<Pair<Boolean, Double>> result = provider.getElevationsForCoordinates(List.of(EVEREST));

        // openrouteservice knows everything - SRTM isn't needed
        Assertions.assertEquals(Pair.of(true, ORS_VALUE), result.get(0));
        Assertions.assertEquals(1, orsAsked.size());
    }

    @Test
    public void srtmNoneNeverReadsTiles() throws IOException {
        copyTiles("N27E086");
        final IElevationProvider provider = provider(ElevationProviderOptions.LookUpMode.SRTM_NONE, SrtmInterpolation.NEAREST);

        Assertions.assertEquals(Pair.of(true, ORS_VALUE), provider.getElevationForCoordinate(EVEREST));
    }

    @Test
    public void srtmOnlyWithoutTileHasNoElevation() {
        final IElevationProvider provider = provider(ElevationProviderOptions.LookUpMode.SRTM_ONLY, SrtmInterpolation.NEAREST);

        Assertions.assertEquals(Pair.of(false, IElevationProvider.NO_ELEVATION), provider.getElevationForCoordinate(EVEREST));
        Assertions.assertTrue(orsAsked.isEmpty());
    }

    @Test
    public void tileAddedLaterIsUsed() throws IOException {
        // the "openelevation after download & rescan" bug: a tile missing at the first lookup must be read once it is there
        final IElevationProvider before = provider(ElevationProviderOptions.LookUpMode.SRTM_FIRST, SrtmInterpolation.NEAREST);
        Assertions.assertEquals(Pair.of(true, ORS_VALUE), before.getElevationForCoordinate(EVEREST));
        Assertions.assertEquals(1, orsAsked.size());

        copyTiles("N27E086");
        orsAsked.clear();
        // the worker builds a new provider for each run (e.g. after download & rescan)
        final IElevationProvider after = provider(ElevationProviderOptions.LookUpMode.SRTM_FIRST, SrtmInterpolation.NEAREST);
        Assertions.assertEquals(Pair.of(true, 8840.0), after.getElevationForCoordinate(EVEREST));
        Assertions.assertTrue(orsAsked.isEmpty());
        // and the long-lived provider (e.g. the one of the map) finds it as well
        Assertions.assertEquals(Pair.of(true, 8840.0), before.getElevationForCoordinate(EVEREST));
        Assertions.assertTrue(orsAsked.isEmpty());
    }

    @Test
    public void srtmOnlyRemembersMissingTiles() throws IOException {
        // final review of plan 2a: the panorama asks ~1 mio times - a missing tile must not cost file system calls each
        // time; SRTM_ONLY providers are short-lived (panorama, 3D viewer)
        final IElevationProvider provider = provider(ElevationProviderOptions.LookUpMode.SRTM_ONLY, SrtmInterpolation.NEAREST);
        Assertions.assertEquals(Pair.of(false, IElevationProvider.NO_ELEVATION), provider.getElevationForCoordinate(EVEREST));

        copyTiles("N27E086");
        Assertions.assertEquals(Pair.of(false, IElevationProvider.NO_ELEVATION), provider.getElevationForCoordinate(EVEREST));
        // a new one finds it
        Assertions.assertEquals(Pair.of(true, 8840.0), provider(ElevationProviderOptions.LookUpMode.SRTM_ONLY, SrtmInterpolation.NEAREST).getElevationForCoordinate(EVEREST));
    }

    @Test
    public void invalidCoordinateHasNoElevation() {
        final IElevationProvider provider = provider(ElevationProviderOptions.LookUpMode.SRTM_FIRST, SrtmInterpolation.NEAREST);

        Assertions.assertEquals(Pair.of(false, IElevationProvider.NO_ELEVATION), provider.getElevationForCoordinate(95.0, 0.0));
        Assertions.assertEquals(List.of(Pair.of(false, IElevationProvider.NO_ELEVATION)),
                provider.getElevationsForCoordinates(List.of(new LatLonElev(95.0, 0.0))));
        Assertions.assertTrue(orsAsked.isEmpty());
    }

    @Test
    public void missingFolderAndKeyDontThrow() {
        final IElevationProvider provider = new ElevationProviderBuilder(
                new ElevationProviderOptions(ElevationProviderOptions.AssignMode.ALWAYS, ElevationProviderOptions.LookUpMode.SRTM_FIRST),
                new SRTMDataOptions(SrtmInterpolation.BILINEAR, folder.resolve("missing").toString()))
                .setOpenRouteServiceKey("")
                .build();

        Assertions.assertEquals(Pair.of(false, IElevationProvider.NO_ELEVATION), provider.getElevationForCoordinate(EVEREST));
        Assertions.assertEquals(List.of(Pair.of(false, IElevationProvider.NO_ELEVATION)), provider.getElevationsForCoordinates(List.of(EVEREST)));
    }

    @Test
    public void bilinearDiffersFromNearestOnlySlightly() throws IOException {
        copyTiles("N27E086");
        final double nearest = provider(ElevationProviderOptions.LookUpMode.SRTM_ONLY, SrtmInterpolation.NEAREST).getElevationForCoordinate(EVEREST).getRight();
        final double bilinear = provider(ElevationProviderOptions.LookUpMode.SRTM_ONLY, SrtmInterpolation.BILINEAR).getElevationForCoordinate(EVEREST).getRight();

        Assertions.assertEquals(nearest, bilinear, 100.0);
    }
}
