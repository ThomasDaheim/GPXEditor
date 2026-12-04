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
package tf.gpx.edit.viewer;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tf.geo.map.PngIcon;

/**
 * The PNG icons of GPXEditor's markers as GeoHelper's PngIcon - sizes as the former icon classes of TrackMarker.js
 * (plan 3b).
 */
public class TestMarkerManagerIcons {
    @Test
    public void sizesMapToPngIcons() {
        final MarkerIcon icon = MarkerManager.getInstance().getMarkerForSymbol(MarkerManager.SpecialMarker.PlaceMarkIcon.getIconName());
        final String base64 = MarkerManager.getInstance().getIcon(icon.getIconJSName());
        Assertions.assertFalse(base64.isBlank());

        Assertions.assertEquals(new PngIcon(icon.getIconJSName(), base64, 24, 24, 12, 13), MarkerManager.pngIcon(icon, MarkerManager.DEFAULT_ICON_SIZE));
        Assertions.assertEquals(new PngIcon(icon.getIconJSName() + "@8x8", base64, 8, 8, 3, 4), MarkerManager.pngIcon(icon, "8"));
        Assertions.assertEquals(new PngIcon(icon.getIconJSName() + "@8x88", base64, 8, 88, 4, 84), MarkerManager.pngIcon(icon, MarkerManager.LONG_ICON_SIZE));
    }

    /**
     * GeoHelper knows an icon by its name only: the same icon in another size gets its own name - otherwise the size sent
     * last would hold for both (review plan 3b, minor 3). The default size keeps the plain name, the scripts of the map
     * use it (search results, pictures).
     */
    @Test
    public void otherSizeHasOwnName() {
        final MarkerIcon icon = MarkerManager.getInstance().getMarkerForSymbol(MarkerManager.SpecialMarker.TrackPointLineIcon.getIconName());

        Assertions.assertEquals(icon.getIconJSName(), MarkerManager.pngIcon(icon, MarkerManager.DEFAULT_ICON_SIZE).name());
        Assertions.assertNotEquals(MarkerManager.pngIcon(icon, MarkerManager.DEFAULT_ICON_SIZE).name(),
                MarkerManager.pngIcon(icon, MarkerManager.LONG_ICON_SIZE).name());
    }
}
