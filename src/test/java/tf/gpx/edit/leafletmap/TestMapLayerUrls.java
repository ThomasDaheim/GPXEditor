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

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.helper.PreferencesTestSupport;

/**
 * Dead tile services and the open groups of the layer tree in the preferences (plan 3d): a stored URL the catalog
 * doesn't use anymore is replaced on load, the open groups have an own key - the preference strings of the layers keep
 * their nine fields for older GPXEditor versions (K27).
 *
 * @author thomas
 */
public class TestMapLayerUrls {
    private static final String WMFLABS_HILL_SHADING = "https://tiles.wmflabs.org/hillshading/{z}/{x}/{y}.png";
    private static final String ARCGIS_RELIEF =
            "https://services.arcgisonline.com/ArcGIS/rest/services/World_Shaded_Relief/MapServer/tile/{z}/{y}/{x}.jpg";

    // the preference string of the layer with another URL - nine fields as stored by all versions
    private static String withUrl(final MapLayer layer, final String url) {
        final String sep = GPXEditorPreferences.PREF_STRING_SEP;
        return GPXEditorPreferences.PREF_STRING_PREFIX + layer.getName() + sep + url + sep + layer.getAPIKey() + sep
                + layer.getMinZoom() + sep + layer.getMaxZoom() + sep + layer.getAttribution() + sep + layer.getLayerType().name()
                + sep + layer.getZIndex() + sep + layer.getTileLayerClass().name() + GPXEditorPreferences.PREF_STRING_SUFFIX;
    }

    @Test
    public void retiredUrlReplacedOnLoad() {
        final MapLayer hillShading = MapLayer.HILL_SHADING;
        final String original = hillShading.toPreferenceString();
        try {
            hillShading.fromPreferenceString(withUrl(hillShading, WMFLABS_HILL_SHADING));
            Assertions.assertEquals(tf.geo.map.MapLayer.HILL_SHADING.url(), hillShading.getURL());
            // the user's opaque relief in place of the dead hill shading (manual check of plan 3c)
            hillShading.fromPreferenceString(withUrl(hillShading, ARCGIS_RELIEF));
            Assertions.assertEquals(tf.geo.map.MapLayer.HILL_SHADING.url(), hillShading.getURL());
        } finally {
            hillShading.fromPreferenceString(original);
        }
    }

    @Test
    public void retiredUrlTakesZoomAndAttribution() {
        // review of plan 3d: every stored Hill Shading has max zoom 18 and the OSM attribution - with only the URL
        // replaced, Leaflet asks waymarkedtrails for zoom 17/18 tiles it doesn't have and the relief vanishes
        final MapLayer hillShading = MapLayer.HILL_SHADING;
        final String original = hillShading.toPreferenceString();
        final String sep = GPXEditorPreferences.PREF_STRING_SEP;
        try {
            hillShading.fromPreferenceString(GPXEditorPreferences.PREF_STRING_PREFIX + "Hill Shading" + sep + ARCGIS_RELIEF
                    + sep + sep + "0" + sep + "18" + sep + "&copy; OpenStreetMap" + sep + "OVERLAY" + sep + "91" + sep
                    + "STANDARD" + GPXEditorPreferences.PREF_STRING_SUFFIX);
            Assertions.assertEquals(tf.geo.map.MapLayer.HILL_SHADING.url(), hillShading.getURL());
            Assertions.assertEquals(tf.geo.map.MapLayer.HILL_SHADING.maxZoom(), hillShading.getMaxZoom());
            Assertions.assertEquals(tf.geo.map.MapLayer.HILL_SHADING.attribution(), hillShading.getAttribution());
        } finally {
            hillShading.fromPreferenceString(original);
        }
    }

    @Test
    public void catalogOpacityReachesMap() {
        // manual check of plan 3d: hill shading half opaque - a value of the catalog, not stored in the preferences
        final MapLayer hillShading = MapLayer.HILL_SHADING;
        final String original = hillShading.toPreferenceString();
        try {
            Assertions.assertEquals(0.5, hillShading.toGeoLayer().opacity());
            hillShading.fromPreferenceString(original);
            Assertions.assertEquals(0.5, hillShading.toGeoLayer().opacity());
            // the preference string keeps its nine fields
            Assertions.assertEquals(9, hillShading.toPreferenceString().split(GPXEditorPreferences.PREF_STRING_SEP).length);
        } finally {
            hillShading.fromPreferenceString(original);
        }
        Assertions.assertEquals(1.0, MapLayer.OPENSTREETMAP.toGeoLayer().opacity());
        Assertions.assertEquals(1.0, new MapLayer(MapLayer.LayerType.OVERLAY).toGeoLayer().opacity());
    }

    @Test
    public void ownUrlKept() {
        final MapLayer osm = MapLayer.OPENSTREETMAP;
        final String original = osm.toPreferenceString();
        try {
            osm.fromPreferenceString(withUrl(osm, "https://example.org/{z}/{x}/{y}.png"));
            Assertions.assertEquals("https://example.org/{z}/{x}/{y}.png", osm.getURL());
        } finally {
            osm.fromPreferenceString(original);
        }
        // an own layer keeps any URL - also one the catalog retired
        final MapLayer own = new MapLayer(MapLayer.LayerType.OVERLAY);
        own.fromPreferenceString(withUrl(own, ARCGIS_RELIEF));
        Assertions.assertEquals(ARCGIS_RELIEF, own.getURL());
    }

    @Test
    public void newKeysLeaveLayerStringsReadableByOldVersion() {
        PreferencesTestSupport.assumeTestNode();
        MapLayerUsage.getInstance().setMapLayerState(loaded(Optional.of(Set.of("Satellite", "Trails"))));
        try {
            GPXEditorPreferences.store().clear();
            MapLayerUsage.getInstance().loadPreferences(GPXEditorPreferences.store());
            MapLayerUsage.getInstance().savePreferences(GPXEditorPreferences.store());

            for (MapLayer layer : MapLayerUsage.getInstance().getKnownMapLayers()) {
                final String stored = GPXEditorPreferences.store().get(MapLayerUsage.prefKeyMaplayer(layer), "");
                // GPXEditor before plan 3c accepts exactly nine fields, split without -1
                Assertions.assertEquals(9, stored.split(GPXEditorPreferences.PREF_STRING_SEP).length, layer.getName());
            }
            Assertions.assertEquals("[ Satellite ::: Trails ]", GPXEditorPreferences.MAP_EXPANDED_GROUPS.getAsString());
        } finally {
            GPXEditorPreferences.store().clear();
            MapLayerUsage.getInstance().setMapLayerState(null);
        }
    }

    @Test
    public void expandedGroupsKeptWhenMapNotAsked() {
        PreferencesTestSupport.assumeTestNode();
        try {
            GPXEditorPreferences.store().clear();
            GPXEditorPreferences.MAP_EXPANDED_GROUPS.put("[ Topo ]");
            // a map without tree (or not loaded) doesn't know open groups - the stored ones stay
            MapLayerUsage.getInstance().setMapLayerState(loaded(Optional.empty()));
            MapLayerUsage.getInstance().savePreferences(GPXEditorPreferences.store());
            Assertions.assertEquals("[ Topo ]", GPXEditorPreferences.MAP_EXPANDED_GROUPS.getAsString());
        } finally {
            GPXEditorPreferences.store().clear();
            MapLayerUsage.getInstance().setMapLayerState(null);
        }
    }

    // a loaded map with the first base layer shown, no overlays on and these groups open
    private static MapLayerState loaded(final Optional<Set<String>> groups) {
        return new MapLayerState() {
            @Override
            public boolean isInitialized() {
                return true;
            }

            @Override
            public String getCurrentBaselayer() {
                return MapLayer.OPENSTREETMAP.getKey();
            }

            @Override
            public Map<String, Boolean> getOverlaysForBaselayer(final MapLayer base) {
                return Map.of();
            }

            @Override
            public Optional<Set<String>> getExpandedGroups() {
                return groups;
            }
        };
    }
}