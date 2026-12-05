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
package tf.gpx.edit.leafletmap;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tf.gpx.edit.helper.GPXEditorPreferences;

/**
 * The group of a map layer in the preferences (plan 3c): tenth field of the preference string, old strings with nine
 * fields keep the group the layer has.
 *
 * @author thomas
 */
public class TestMapLayerGroup {
    // a copy of the standard layer, so that the tests don't change the shared constants
    private static MapLayer copyOf(final MapLayer layer) {
        final MapLayer copy = new MapLayer(layer.getLayerType());
        copy.fromPreferenceString(layer.toPreferenceString());
        copy.setGroup(layer.getGroup());
        return copy;
    }

    // the preference string as written before plan 3c - nine fields, no group
    private static String oldPreferenceString(final MapLayer layer) {
        final String sep = GPXEditorPreferences.PREF_STRING_SEP;
        return GPXEditorPreferences.PREF_STRING_PREFIX + layer.getName() + sep + "https://example.org/{z}/{x}/{y}.png" + sep
                + layer.getAPIKey() + sep + "1" + sep + "16" + sep + layer.getAttribution() + sep + layer.getLayerType().name() + sep
                + layer.getZIndex() + sep + layer.getTileLayerClass().name() + GPXEditorPreferences.PREF_STRING_SUFFIX;
    }

    @Test
    public void catalogGroups() {
        Assertions.assertEquals("Streets", MapLayer.OPENSTREETMAP.getGroup());
        Assertions.assertEquals("Sport", MapLayer.HIKE_BIKE_MAP.getGroup());
        Assertions.assertEquals("Terrain", MapLayer.CONTOUR_LINES.getGroup());
        Assertions.assertEquals("", MapLayer.RAILWAY_LINES.getGroup());
        Assertions.assertEquals("", new MapLayer(MapLayer.LayerType.BASELAYER).getGroup());
    }

    @Test
    public void groupRoundTrip() {
        final MapLayer own = new MapLayer(MapLayer.LayerType.BASELAYER);
        own.setGroup("Mine");
        final MapLayer copy = new MapLayer(MapLayer.LayerType.BASELAYER);
        copy.fromPreferenceString(own.toPreferenceString());
        Assertions.assertEquals("Mine", copy.getGroup());
    }

    @Test
    public void oldPreferenceStringKeepsCatalogGroup() {
        final MapLayer osm = copyOf(MapLayer.OPENSTREETMAP);
        osm.fromPreferenceString(oldPreferenceString(osm));
        Assertions.assertEquals("Streets", osm.getGroup());
        // the other values come from the string
        Assertions.assertEquals("https://example.org/{z}/{x}/{y}.png", osm.getURL());
        Assertions.assertEquals(1, osm.getMinZoom());
        Assertions.assertEquals(16, osm.getMaxZoom());
    }

    @Test
    public void emptyGroupSurvivesRoundTrip() {
        final MapLayer osm = copyOf(MapLayer.OPENSTREETMAP);
        osm.setGroup("");
        final String stored = osm.toPreferenceString();
        final MapLayer loaded = copyOf(MapLayer.OPENSTREETMAP);
        loaded.fromPreferenceString(stored);
        Assertions.assertEquals("", loaded.getGroup());
    }

    @Test
    public void additionalLayerWithoutGroup() {
        final MapLayer own = new MapLayer(MapLayer.LayerType.OVERLAY);
        own.fromPreferenceString(oldPreferenceString(own));
        Assertions.assertEquals("", own.getGroup());
        own.setGroup(null);
        Assertions.assertEquals("", own.getGroup());
    }

    @Test
    public void wrongFieldCountIgnored() {
        final String sep = GPXEditorPreferences.PREF_STRING_SEP;
        final MapLayer osm = copyOf(MapLayer.OPENSTREETMAP);
        final String stored = osm.toPreferenceString();
        final String body = stored.substring(GPXEditorPreferences.PREF_STRING_PREFIX.length(),
                stored.length() - GPXEditorPreferences.PREF_STRING_SUFFIX.length());
        final String eleven = GPXEditorPreferences.PREF_STRING_PREFIX + "Other" + sep + body + GPXEditorPreferences.PREF_STRING_SUFFIX;
        final String eight = GPXEditorPreferences.PREF_STRING_PREFIX + "Other" + sep + "u" + sep + "" + sep + "0" + sep + "18" + sep
                + "a" + sep + "BASELAYER" + sep + "0" + GPXEditorPreferences.PREF_STRING_SUFFIX;
        osm.fromPreferenceString(eleven);
        osm.fromPreferenceString(eight);
        Assertions.assertEquals("OpenStreetMap", osm.getName());
        Assertions.assertEquals("Streets", osm.getGroup());
    }

    @Test
    public void toGeoLayerPassesGroup() {
        Assertions.assertEquals("Satellite", MapLayer.SATELITTE.toGeoLayer().group());
        final MapLayer own = new MapLayer(MapLayer.LayerType.OVERLAY);
        own.setGroup("Mine");
        Assertions.assertEquals("Mine", own.toGeoLayer().group());
    }
}
