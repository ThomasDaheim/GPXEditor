/*
 *  Copyright (c) 2014ff Thomas Feuster
 *  All rights reserved.
 *  
 *  Redistribution and use in source and binary forms, with or without
 *  modification, are permitted provided that the following conditions
 *  1. Redistributions of source code must retain the above copyright
 *     notice, this list of conditions and the following disclaimer.
 *  2. Redistributions in binary form must reproduce the above copyright
 *     notice, this list of conditions and the following disclaimer in the
 *     documentation and/or other materials provided with the distribution.
 *  3. The name of the author may not be used to endorse or promote products
 *     derived from this software without specific prior written permission.
 *  
 *  THIS SOFTWARE IS PROVIDED BY THE AUTHOR ``AS IS'' AND ANY EXPRESS OR
 *  IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES
 *  OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 *  IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY DIRECT, INDIRECT,
 *  INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 *  NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
 *  DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
 *  THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 *  (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF
 *  THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package tf.gpx.edit.elevation;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.tuple.Pair;
import tf.geo.LatLon;
import tf.geo.service.ElevationLookup;
import tf.geo.service.GeoServiceException;
import tf.geo.service.JdkHttpTransport;
import tf.geo.service.OpenRouteServiceElevationProvider;
import tf.geo.service.Sleeper;
import tf.geo.service.SrtmElevationProvider;
import tf.gpx.edit.leafletmap.IGeoCoordinate;

/**
 * Elevations for GPXEditor - since plan 2a (docs/superpowers/plans/2026-11-29-plan-2a-hoehe-zentral.md) on top of
 * GeoHelper: SRTM tiles, openrouteservice and their combination are the same code as in GeoTagger. Keeps the
 * Pair / NO_ELEVATION interface for the callers (assign elevation, map, panorama, 3D viewer).
 *
 * @author thomas
 */
public class ElevationProvider implements IElevationProvider {
    private static final Logger LOGGER = Logger.getLogger(ElevationProvider.class.getName());
    private static final Pair<Boolean, Double> NONE = Pair.of(false, NO_ELEVATION);
    // tiles kept in memory: the panorama looks around 100 km, i.e. at up to ~9 tiles (SRTM1: ~26 MB each)
    static final int CACHED_TILES = 16;

    private final ElevationProviderOptions elevOptions;
    private final tf.geo.service.ElevationProvider srtm;
    private final ElevationLookup lookup;
    // each problem is logged once - the panorama asks up to a million times
    private final Set<String> loggedProblems = new HashSet<>();
    // TFE, 20261129: SRTM_ONLY providers are short-lived (panorama, 3D viewer, assign elevation) and ask very often - a
    // missing tile (sea, incomplete folder) is remembered so that it doesn't cost file system calls each time (final
    // review of plan 2a); the others must find a tile downloaded meanwhile (the "openelevation after download" bug)
    private final Set<Integer> missingTiles = ConcurrentHashMap.newKeySet();

    // only my builder can create me
    protected ElevationProvider(final ElevationProviderOptions elevOpts, final SRTMDataOptions srtmOpts, final tf.geo.service.ElevationProvider ors) {
        elevOptions = elevOpts;
        srtm = srtm(srtmOpts);
        final Duration orsInterval = ors instanceof OpenRouteServiceElevationProvider service ? service.minRequestInterval() : Duration.ZERO;
        lookup = new ElevationLookup(srtm, ors, elevOpts.getLookUpMode().toElevationSource(), Sleeper.threadSleep(), orsInterval);
    }

    /**
     * @param apiKey openrouteservice API key
     * @return openrouteservice with this key - or a stand-in that names the missing key if it is empty
     */
    static tf.geo.service.ElevationProvider openRouteService(final String apiKey) {
        final String key = apiKey == null ? "" : apiKey.trim();
        if (key.isEmpty()) {
            return tf.geo.service.ElevationProvider.unavailable("openrouteservice", "No openrouteservice API key in the preferences");
        }
        return new OpenRouteServiceElevationProvider(key, new JdkHttpTransport());
    }

    private static tf.geo.service.ElevationProvider srtm(final SRTMDataOptions srtmOpts) {
        final String folder = srtmOpts.getSRTMDataPath() == null ? "" : srtmOpts.getSRTMDataPath().trim();
        try {
            if (!folder.isEmpty() && Files.isDirectory(Path.of(folder))) {
                return new SrtmElevationProvider(Path.of(folder), srtmOpts.getSrtmInterpolation(), CACHED_TILES);
            }
        } catch (InvalidPathException ex) {
            // as a missing folder
        }
        return tf.geo.service.ElevationProvider.unavailable("SRTM", "SRTM folder not found: '" + folder + "' - please check the preferences");
    }

    @Override
    public ElevationProviderOptions getElevationProviderOptions() {
        return elevOptions;
    }

    // TFE, 20261031: single lookups don't need the list / map handling of getElevationsForCoordinates()
    // that overhead was larger than the actual lookup in the SRTM data (e.g. for panorama with ~1 mio lookups)
    @Override
    public Pair<Boolean, Double> getElevationForCoordinate(final double latitude, final double longitude) {
        final LatLon position = latLon(latitude, longitude);
        if (position == null) {
            return NONE;
        }
        final ElevationProviderOptions.LookUpMode mode = elevOptions.getLookUpMode();
        final boolean srtmOnly = ElevationProviderOptions.LookUpMode.SRTM_ONLY.equals(mode);
        if (srtmOnly || ElevationProviderOptions.LookUpMode.SRTM_FIRST.equals(mode)) {
            final int tileKey = (int) Math.floor(latitude) * 1000 + (int) Math.floor(longitude);
            if (srtmOnly && missingTiles.contains(tileKey)) {
                return NONE;
            }
            try {
                final OptionalDouble value = srtm.elevations(List.of(position)).get(0);
                if (value.isPresent()) {
                    return Pair.of(true, value.getAsDouble());
                }
                if (srtmOnly && srtm instanceof SrtmElevationProvider tiles && !tiles.missingTiles(List.of(position)).isEmpty()) {
                    missingTiles.add(tileKey);
                }
            } catch (GeoServiceException ex) {
                log(ex.getMessage());
                if (srtmOnly) {
                    // no SRTM folder - nothing to find in this tile
                    missingTiles.add(tileKey);
                }
            }
            if (srtmOnly) {
                return NONE;
            }
        }
        return lookup(List.of(position)).getOrDefault(position, NONE);
    }

    @Override
    public Pair<Boolean, Double> getElevationForCoordinate(final IGeoCoordinate coord) {
        return getElevationForCoordinate(coord.getLatitude(), coord.getLongitude());
    }

    @Override
    public List<Pair<Boolean, Double>> getElevationsForCoordinates(final List<? extends IGeoCoordinate> coords) {
        final List<LatLon> positions = new ArrayList<>(coords.size());
        for (IGeoCoordinate coord : coords) {
            positions.add(latLon(coord.getLatitude(), coord.getLongitude()));
        }
        final Map<LatLon, Pair<Boolean, Double>> found = lookup(positions.stream().filter(position -> position != null).toList());

        final List<Pair<Boolean, Double>> result = new ArrayList<>(coords.size());
        for (LatLon position : positions) {
            result.add(position == null ? NONE : found.getOrDefault(position, NONE));
        }
        return result;
    }

    // the values found - positions without value are missing in the map
    private Map<LatLon, Pair<Boolean, Double>> lookup(final List<LatLon> positions) {
        if (positions.isEmpty()) {
            return Map.of();
        }
        try {
            final ElevationLookup.Result result = lookup.lookup(positions, (done, total) -> { });
            if (result.problem() != null) {
                log(result.problem());
            }
            final Map<LatLon, Pair<Boolean, Double>> found = new java.util.HashMap<>();
            result.found().forEach((position, value) -> found.put(position, Pair.of(true, value)));
            return found;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Map.of();
        }
    }

    // GPXEditor allows coordinates outside +-90 / +-180 - GeoHelper doesn't: they have no elevation
    private static LatLon latLon(final double latitude, final double longitude) {
        try {
            return new LatLon(latitude, longitude);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void log(final String problem) {
        final boolean first;
        synchronized (loggedProblems) {
            first = loggedProblems.add(problem);
        }
        if (first) {
            LOGGER.log(Level.WARNING, "Elevation lookup: {0}", problem);
        }
    }
}