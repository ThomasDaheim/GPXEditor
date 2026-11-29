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

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import tf.geo.LatLon;
import tf.geo.service.SrtmElevationProvider;
import tf.geo.service.SrtmInterpolation;
import tf.geo.service.SrtmTile;

/**
 * The SRTM files of a folder - which tiles are missing. Without JavaFX, used by the dialogs (plan 2a).
 */
public final class SrtmFiles {
    private SrtmFiles() {
    }

    /**
     * @param tiles names of the required tiles, e.g. N46E011
     * @param folder folder of the SRTM files
     * @return the tiles without a file in the folder, sorted - all of them if the folder doesn't exist
     */
    public static List<String> missingTiles(final List<String> tiles, final String folder) {
        final List<LatLon> corners = tiles.stream()
                // a point inside the tile - GeoHelper names the tiles by the point; N90... and ...E180 are the tiles of
                // points on exactly 90 / 180 degrees: their point stays on the edge (final review of plan 2a)
                .map(tile -> new LatLon(Math.min(SrtmTile.latitude(tile) + 0.5, 90.0), Math.min(SrtmTile.longitude(tile) + 0.5, 180.0)))
                .toList();
        try {
            // the interpolation doesn't matter here - the files aren't read
            return new SrtmElevationProvider(Path.of(folder == null ? "" : folder), SrtmInterpolation.NEAREST).missingTiles(corners);
        } catch (InvalidPathException ex) {
            return tiles.stream().sorted().toList();
        }
    }
}