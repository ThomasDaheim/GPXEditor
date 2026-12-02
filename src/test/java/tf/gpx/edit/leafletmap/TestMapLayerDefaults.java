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

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Characterization of the standard map layers (plan 3a, task 2): their values are stored in the preferences of the
 * users (key = name) and move to GeoHelper's catalog - nothing may change.
 *
 * @author thomas
 */
public class TestMapLayerDefaults {
    // values of a standard layer as they are today
    private record Expected(String name, String url, String apiKey, int minZoom, int maxZoom, String attribution,
            MapLayer.LayerType type, int zIndex, MapLayer.TileLayerClass tileLayerClass) {
    }

    private static final String GOOGLE = "Map tiles from Google";
    private static final String BING = "Bing - map data copyright Microsoft and its suppliers";
    private static final String WAYMARKED = "&copy; http://waymarkedtrails.org, Sarah Hoffmann (CC-BY-SA)";

    private static Expected base(String name, String url, int minZoom, int maxZoom, String attribution,
            MapLayer.TileLayerClass tileLayerClass) {
        return new Expected(name, url, "", minZoom, maxZoom, attribution, MapLayer.LayerType.BASELAYER, 0, tileLayerClass);
    }

    private static Expected overlay(String name, String url, String attribution, int zIndex) {
        return new Expected(name, url, "", 0, 18, attribution, MapLayer.LayerType.OVERLAY, zIndex, MapLayer.TileLayerClass.STANDARD);
    }

    private static final List<Expected> BASELAYERS = List.of(
            base("OpenCycleMap", "https://tile.thunderforest.com/cycle/{z}/{x}/{y}.png?apikey=", 0, 18,
                    "&copy; OpenCycleMap, Map data &copy; OpenStreetMap contributors", MapLayer.TileLayerClass.STANDARD),
            base("MapBox", "https://api.mapbox.com/styles/v1/mapbox/outdoors-v11/tiles/{z}/{x}/{y}?access_token=", 0, 18,
                    "Map data &copy; OpenStreetMap contributors, Imagery &copy; Mapbox", MapLayer.TileLayerClass.MAPBOX),
            base("MapBox Satellite", "https://api.mapbox.com/styles/v1/mapbox/satellite-streets-v11/tiles/{z}/{x}/{y}?access_token=", 0, 18,
                    "Map data &copy; OpenStreetMap contributors, Imagery &copy; Mapbox", MapLayer.TileLayerClass.MAPBOX),
            base("OpenStreetMap", "http://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", 0, 18,
                    "Map data &copy; OpenStreetMap and contributors", MapLayer.TileLayerClass.STANDARD),
            base("Satellite Esri", "http://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}", 0, 18,
                    "&copy; Esri, DigitalGlobe, GeoEye, i-cubed, USDA FSA, USGS, AEX, Getmapping, Aerogrid, IGN, IGP, swisstopo and the GIS User Community",
                    MapLayer.TileLayerClass.STANDARD),
            base("Google Terrain", "http://mt0.google.com/vt/lyrs=p&x={x}&y={y}&z={z}", 0, 21, GOOGLE, MapLayer.TileLayerClass.STANDARD),
            base("Google Hybrid", "http://mt0.google.com/vt/lyrs=y&x={x}&y={y}&z={z}", 0, 21, GOOGLE, MapLayer.TileLayerClass.STANDARD),
            base("Google Aerial", "http://mt0.google.com/vt/lyrs=s&x={x}&y={y}&z={z}", 0, 21, GOOGLE, MapLayer.TileLayerClass.STANDARD),
            base("Google Roadmap", "http://mt0.google.com/vt/lyrs=m&x={x}&y={y}&z={z}", 0, 21, GOOGLE, MapLayer.TileLayerClass.STANDARD),
            base("Bing Maps", "https://ecn.t{s}.tiles.virtualearth.net/tiles/r{q}?g=864&mkt=en-gb&lbl=l1&stl=h&shading=hill&n=z", 3, 20,
                    BING, MapLayer.TileLayerClass.QUADKEY),
            base("Bing Aerial", "https://ecn.t{s}.tiles.virtualearth.net/tiles/a{q}?g=737&n=z", 3, 20, BING, MapLayer.TileLayerClass.QUADKEY),
            base("OpenTopoMap", "https://opentopomap.org/{z}/{x}/{y}.png", 0, 17, "Map data: &copy; OpenTopoMap.org",
                    MapLayer.TileLayerClass.STANDARD),
            base("DE: TopPlusOpen", "http://sgx.geodatenzentrum.de/wmts_topplus_open/tile/1.0.0/web/default/WEBMERCATOR/{z}/{y}/{x}.png", 0, 18,
                    "Map data: &copy; geodatenzentrum.de", MapLayer.TileLayerClass.STANDARD),
            base("ES: Topo (IGN)", "http://www.ign.es/wmts/mapa-raster?service=WMTS&request=GetTile&version=1.0.0&format=image/jpeg&layer=MTN&tilematrixset=GoogleMapsCompatible&style=default&tilematrix={z}&tilerow={y}&tilecol={x}",
                    0, 18, "Map data: &copy; IGN.es", MapLayer.TileLayerClass.STANDARD),
            base("Hike & Bike Map", "http://{s}.tiles.wmflabs.org/hikebike/{z}/{x}/{y}.png", 0, 18,
                    "&copy; HikeBikeMap.org, Map data &copy; OpenStreetMap and contributors", MapLayer.TileLayerClass.STANDARD),
            base("MTB Map", "http://tile.mtbmap.cz/mtbmap_tiles/{z}/{x}/{y}.png", 0, 18, "&copy; OpenStreetMap and USGS",
                    MapLayer.TileLayerClass.STANDARD));

    private static final List<Expected> OVERLAYS = List.of(
            overlay("Contour Lines", "https://maps.heigit.org/openmapsurfer/tiles/asterc/webmercator/{z}/{x}/{y}.png",
                    "Imagery from GIScience Research Group @ University of Heidelberg | Map data ASTER GDEM", 90),
            overlay("Hill Shading", "https://tiles.wmflabs.org/hillshading/{z}/{x}/{y}.png", "&copy; OpenStreetMap", 91),
            overlay("Hiking Trails", "https://tile.waymarkedtrails.org/hiking/{z}/{x}/{y}.png", WAYMARKED, 100),
            overlay("Cycling Trails", "https://tile.waymarkedtrails.org/cycling/{z}/{x}/{y}.png", WAYMARKED, 101),
            overlay("MTB Trails", "https://tile.waymarkedtrails.org/mtb/{z}/{x}/{y}.png", WAYMARKED, 102),
            overlay("Slopes", "https://tile.waymarkedtrails.org/slopes/{z}/{x}/{y}.png", WAYMARKED, 103),
            overlay("Railways", "https://{s}.tiles.openrailwaymap.org/standard/{z}/{x}/{y}.png",
                    "Map data: &copy; OpenStreetMap contributors | Map style: &copy; OpenRailwayMap (CC-BY-SA)", 99));

    private static void assertLayers(final List<Expected> expected, final List<MapLayer> actual) {
        Assertions.assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            final Expected want = expected.get(i);
            final MapLayer layer = actual.get(i);
            Assertions.assertEquals(want.name(), layer.getName());
            // the key of a standard layer is its name - stored in the preferences of the users
            Assertions.assertEquals(want.name(), layer.getKey());
            Assertions.assertEquals(want.url(), layer.getURL(), want.name());
            Assertions.assertEquals(want.apiKey(), layer.getAPIKey(), want.name());
            Assertions.assertEquals(want.minZoom(), layer.getMinZoom(), want.name());
            Assertions.assertEquals(want.maxZoom(), layer.getMaxZoom(), want.name());
            Assertions.assertEquals(want.attribution(), layer.getAttribution(), want.name());
            Assertions.assertEquals(want.type(), layer.getLayerType(), want.name());
            Assertions.assertEquals(want.zIndex(), layer.getZIndex(), want.name());
            Assertions.assertEquals(want.tileLayerClass(), layer.getTileLayerClass(), want.name());
            Assertions.assertFalse(layer.isDeletable(), want.name());
        }
    }

    /**
     * The 16 standard base layers in their order.
     */
    @Test
    public void defaultBaselayersUnchanged() {
        assertLayers(BASELAYERS, MapLayer.getDefaultBaselayer());
    }

    /**
     * The 7 standard overlays in their order.
     */
    @Test
    public void defaultOverlaysUnchanged() {
        assertLayers(OVERLAYS, MapLayer.getDefaultOverlays());
    }

    private static void assertSameValues(final MapLayer expected, final MapLayer actual) {
        Assertions.assertEquals(expected.getName(), actual.getName());
        Assertions.assertEquals(expected.getURL(), actual.getURL());
        Assertions.assertEquals(expected.getAPIKey(), actual.getAPIKey());
        Assertions.assertEquals(expected.getMinZoom(), actual.getMinZoom());
        Assertions.assertEquals(expected.getMaxZoom(), actual.getMaxZoom());
        Assertions.assertEquals(expected.getAttribution(), actual.getAttribution());
        Assertions.assertEquals(expected.getLayerType(), actual.getLayerType());
        Assertions.assertEquals(expected.getZIndex(), actual.getZIndex());
        Assertions.assertEquals(expected.getTileLayerClass(), actual.getTileLayerClass());
    }

    /**
     * The layers of GPXEditor go to GeoHelper's map with all their values (plan 3a, task 6).
     */
    @Test
    public void toGeoLayerKeepsValues() {
        final List<MapLayer> all = new java.util.ArrayList<>(MapLayer.getDefaultBaselayer());
        all.addAll(MapLayer.getDefaultOverlays());
        for (MapLayer layer : all) {
            final tf.geo.map.MapLayer geo = layer.toGeoLayer();
            Assertions.assertEquals(layer.getName(), geo.name());
            Assertions.assertEquals(layer.getURL(), geo.url(), layer.getName());
            Assertions.assertEquals(layer.getAPIKey(), geo.apiKey(), layer.getName());
            Assertions.assertEquals(layer.getMinZoom(), geo.minZoom(), layer.getName());
            Assertions.assertEquals(layer.getMaxZoom(), geo.maxZoom(), layer.getName());
            Assertions.assertEquals(layer.getAttribution(), geo.attribution(), layer.getName());
            Assertions.assertEquals(layer.getZIndex(), geo.zIndex(), layer.getName());
            Assertions.assertEquals(layer.getTileLayerClass().name(), geo.tileLayerClass().name(), layer.getName());
            Assertions.assertEquals(MapLayer.LayerType.BASELAYER.equals(layer.getLayerType())
                    ? tf.geo.map.MapLayer.LayerType.BASE : tf.geo.map.MapLayer.LayerType.OVERLAY, geo.type(), layer.getName());
        }
        // a changed value (e.g. the API key from the preferences) goes along
        final MapLayer own = new MapLayer(MapLayer.LayerType.OVERLAY);
        own.setAPIKey("key");
        own.setZIndex(120);
        Assertions.assertEquals("key", own.toGeoLayer().apiKey());
        Assertions.assertEquals(120, own.toGeoLayer().zIndex());
        Assertions.assertEquals(tf.geo.map.MapLayer.LayerType.OVERLAY, own.toGeoLayer().type());
    }

    /**
     * What is stored in the preferences comes back - for a standard and an own layer.
     */
    @Test
    public void preferenceStringRoundTrip() {
        final MapLayer standardCopy = new MapLayer(MapLayer.LayerType.BASELAYER);
        standardCopy.fromPreferenceString(MapLayer.OPENTOPOMAP.toPreferenceString());
        assertSameValues(MapLayer.OPENTOPOMAP, standardCopy);

        final MapLayer own = new MapLayer(MapLayer.LayerType.OVERLAY);
        own.setName("My overlay");
        own.setURL("https://example.org/{z}/{x}/{y}.png");
        own.setAPIKey("key");
        own.setMinZoom(2);
        own.setMaxZoom(15);
        own.setAttribution("&copy; me");
        own.setZIndex(120);
        own.setTileLayerClass(MapLayer.TileLayerClass.QUADKEY);
        final MapLayer ownCopy = new MapLayer(MapLayer.LayerType.BASELAYER);
        ownCopy.fromPreferenceString(own.toPreferenceString());
        assertSameValues(own, ownCopy);
    }
}
