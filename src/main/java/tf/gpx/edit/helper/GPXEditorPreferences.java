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
package tf.gpx.edit.helper;

import eu.hansolo.fx.heatmap.ColorMapping;
import eu.hansolo.fx.heatmap.OpacityDistribution;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.prefs.Preferences;
import tf.gpx.edit.algorithms.EarthGeometry;
import tf.gpx.edit.algorithms.WaypointMatching;
import tf.gpx.edit.algorithms.reducer.WaypointReduction;
import tf.gpx.edit.algorithms.smoother.WaypointSmoothing;
import tf.geo.service.PlaceService;
import tf.geo.service.SrtmFormat;
import tf.geo.service.SrtmInterpolation;
import tf.gpx.edit.elevation.ElevationProviderOptions;
import tf.gpx.edit.main.GPXEditorManager;
import tf.gpx.edit.values.StatisticsViewer;
import tf.gpx.edit.viewer.GPXTrackviewer;
import tf.gpx.edit.viewer.TrackMap;
import tf.helper.general.IPreferencesStore;
import tf.helper.general.ITypedPreference;
import tf.helper.general.NodePreferencesStore;
import tf.helper.general.RecentFiles;

/**
 * Preferences of GPXEditor, stored with java.util.prefs via JavaHelper's NodePreferencesStore - see plan 1
 * (docs/superpowers/plans/2026-11-29-plan-1-fundament.md).
 */
public enum GPXEditorPreferences implements ITypedPreference {
    RECENTWINDOWWIDTH("recentWindowWidth", Double.toString(1200), Double.class),
    RECENTWINDOWHEIGTH("recentWindowHeigth", Double.toString(600), Double.class),
    RECENTWINDOWLEFT("recentWindowLeft", Double.toString(-1), Double.class),
    RECENTWINDOWTOP("recentWindowTop", Double.toString(-1), Double.class),
    RECENTLEFTDIVIDERPOS("recentLeftDividerPos", Double.toString(0.5), Double.class),
    RECENTCENTRALDIVIDERPOS("recentCentralDividerPos", Double.toString(0.58), Double.class),
    
    FIX_DISTANCE("fixDistance", Double.toString(1000), Double.class),
    REDUCTION_ALGORITHM("algorithm", WaypointReduction.ReductionAlgorithm.ReumannWitkam.name(), WaypointReduction.ReductionAlgorithm.class),
    DISTANCE_ALGORITHM("distanceAlgorithm", EarthGeometry.DistanceAlgorithm.Haversine.name(), EarthGeometry.DistanceAlgorithm.class),
    REDUCE_EPSILON("epsilon", Double.toString(50), Double.class),

    // TFE, 20200508: empty string is not a good default...
    SRTM_DATA_PATH("SRTMDataPath", System.getProperty("user.home"), String.class),
    // TFE, 20261129: only read to take over the value of before plan 2a (NEAREST_ONLY / AVERAGE_NEIGHBOURS) - see srtmInterpolation()
    SRTM_DATA_AVERAGE("SRTMDataAverage", "", String.class),
    // TFE, 20261129: GeoHelper's interpolation replaces "SRTM data average" (plan 2a) - read it via srtmInterpolation()
    SRTM_INTERPOLATION("srtmInterpolation", SrtmInterpolation.BILINEAR.name(), SrtmInterpolation.class),
    // the stored values SRTM1 / SRTM3 are the names of GeoHelper's SrtmFormat as well
    SRTM_DOWNLOAD_FORMAT("SRTMDownloadFormat", SrtmFormat.SRTM3.name(), SrtmFormat.class),
    HEIGHT_ASSIGN_MODE("heightAssignMode", ElevationProviderOptions.AssignMode.ALWAYS.name(), ElevationProviderOptions.AssignMode.class),
    // TFE, 20210107: we now can also use OpenElevationService :-)
    HEIGHT_LOOKUP_MODE("heightLookUpMode", ElevationProviderOptions.LookUpMode.SRTM_FIRST.name(), ElevationProviderOptions.LookUpMode.class),
    // TFE, 20200716: API keys are now stored as part of map layer information
    // OPENCYCLEMAP_API_KEY("openCycleMapApiKey", "", String::valueOf),
    ROUTING_API_KEY("routingApiKey", "", String.class),
    ROUTING_PROFILE("routingProfile", TrackMap.RoutingProfile.CyclingTour.name(), TrackMap.RoutingProfile.class),
    // TFE, 20220105: matching of track / route to streets
    MATCHING_API_KEY("matchingApiKey", "", String.class),
    MATCHING_ALGORITHM("matchingAlgorithm", WaypointMatching.MatchingAlgorithm.Mapbox.name(), WaypointMatching.MatchingAlgorithm.class),
    // TFE, 20261130: service of "What is here?" via GeoHelper (plan 2b) - Mapbox uses MATCHING_API_KEY, the language is
    // the one of the names ("" = default of the service)
    PLACE_SERVICE("placeService", PlaceService.MAPBOX.name(), PlaceService.class),
    GEONAMES_USERNAME("geoNamesUsername", "", String.class),
    PLACE_LANGUAGE("placeLanguage", "", String.class),

    BREAK_DURATION("breakDuration", Integer.toString(StatisticsViewer.BREAK_DURATION), Integer.class),
    SEARCH_RADIUS("searchRadius", Integer.toString(5000), Integer.class),

    ALWAYS_SHOW_FILE_WAYPOINTS("alwaysShowFileWaypoints", Boolean.toString(false), Boolean.class),
    MAX_WAYPOINTS_TO_SHOW("maxWaypointsToShow", Integer.toString(GPXTrackviewer.MAX_WAYPOINTS), Integer.class),
    INITIAL_BASELAYER("initialBaselayer", "", String.class),
    // TFE, 20261210: open groups of the layer tree, e.g. "[ Topo ::: Trails ]" - empty: none stored (plan 3d)
    MAP_EXPANDED_GROUPS("mapExpandedGroups", "", String.class),
    AUTO_ASSIGN_HEIGHT("autoAssignHeight", Boolean.toString(false), Boolean.class),
    // TFE, 20200214: some more options for chart pane
    // inspired by https://www.gpsvisualizer.com/tutorials/profiles_in_maps.html
    CHARTSPANE_HEIGHT("chartsPaneHeight", Double.toString(0.25), Double.class),
    // TFE, 20230917: even more options for chart pane
    HEIGHT_CHART_SHOW_SLOPE("heightChartShowSlope", Boolean.toString(false), Boolean.class),
    SHOW_SPEED_CHART("showSpeedChart", Boolean.toString(false), Boolean.class),

    WAYPOINT_ICON_SIZE("waypointIconSize", Integer.toString(18), Integer.class),
    WAYPOINT_LABEL_SIZE("waypointLabelSize", Integer.toString(10), Integer.class),
    WAYPOINT_LABEL_ANGLE("waypointLabelAngle", Integer.toString(90), Integer.class),
    WAYPOINT_THRESHOLD("waypointThreshold", Integer.toString(0), Integer.class),

    // TFE, 20200324: options for algorithm to find "stops" in tracks with no movement
    CLUSTER_RADIUS("clusterRadius", Double.toString(50.0), Double.class),
    CLUSTER_COUNT("clusterCount", Integer.toString(30), Integer.class),
    CLUSTER_DURATION("clusterDuration", Integer.toString(15), Integer.class),

    // TFE, 20200401: preferences for heatmap
    HEATMAP_COLORMAPPING("heatMapColorMapping", ColorMapping.BLUE_CYAN_GREEN_YELLOW_RED.name(), ColorMapping.class),
    HEATMAP_OPACITYDISTRIBUTION("heatMapOpacityDistribution", OpacityDistribution.CUSTOM.name(), OpacityDistribution.class),
    HEATMAP_EVENTRADIUS("heatMapEventRadius", Double.toString(20.0), Double.class),

    // TFE, 20201231: show/hide the star/end track symbols
    SHOW_TRACK_SYMBOLS("showTrackSymbols", Boolean.toString(true), Boolean.class),
    // TFE, 20210117: search string for coordinates / names
    SEARCH_URL("searchUrl", "https://www.google.com/search?q=%s", String.class),
    // TFE, 20261210: Overpass instance for "Search..." in the context menu of the map - empty: the public servers
    // of OverpassSearch, one after the other (plan 3d)
    OVERPASS_URL("overpassUrl", "", String.class),
    // TFE, 20210117: show/hide waypoint names
    SHOW_WAYPOINT_NAMES("showWaypointNames", Boolean.toString(true), Boolean.class),

    // TFE, 20210808: show images on map
    SHOW_IMAGES_ON_MAP("showImagesOnMap", Boolean.toString(true), Boolean.class),
    IMAGE_INFO_PATH("imageInfoPath", System.getProperty("user.home"), String.class),
    DEFAULT_IMAGE_PATH("defaultImagePath", System.getProperty("user.home"), String.class),
    IMAGE_SIZE("imageSize", Integer.toString(512), Integer.class),
    // TFE, 20261130: ExifTool for MakeImageJSON - searched on the PATH while empty, see exifTool() (plan 2b)
    EXIFTOOL_PATH("exifToolPath", "", String.class),

    // TFE, 2021222: parameters for filter algorithms
    SMOOTHING_ALGORITHM("smoothingAlgorithm", WaypointSmoothing.SmoothingAlgorithm.Hampel.name(), WaypointSmoothing.SmoothingAlgorithm.class),
    // according to https://arxiv.org/ftp/arxiv/papers/1808/1808.10489.pdf order > 2 doesn't improve the quality much
    // our test cases seems to level of for order = 4
    SAVITZKYGOLAY_ORDER("savitzkyGolayOrder", Integer.toString(8), Integer.class),
    // "In practice, alpha is usually set to a value between 0.1 and 0.3"
    // in our test samples alpha always ends up with a value of 1.0, meaining that previous points don't enter into the smoothing (except for the trend)
    DOUBLEEXP_ALPHA("doubleExpAlpha", Double.toString(0.2), Double.class),
    // For alpha = 0.2 lowest MSE is usually for gamma = 1.0 => no trend
    DOUBLEEXP_GAMMA("doubleExpGamma", Double.toString(1.0), Double.class),
    HAMPEL_WINDOW("hampelWindow", Integer.toString(3), Integer.class),
    HAMPEL_THRESHOLD("hampelThreshold", Double.toString(3), Double.class),
    DO_SMOOTHING_FOR_ELEVATION("smoothingElevation", Boolean.toString(false), Boolean.class),
    
    VALIDATE_XML_FORMAT("validateGPXFormat", Boolean.toString(true), Boolean.class),

    // TFE, 20261229: which line style values are written in addition to gpx_style:line - all of them are always read (plan 6b)
    WRITE_GARMIN_EXTENSIONS("writeGarminExtensions", Boolean.toString(false), Boolean.class),
    WRITE_LOCUS_EXTENSIONS("writeLocusExtensions", Boolean.toString(true), Boolean.class),
    
    // TFE, 20252812: option to pan to current location @ programm start if no gpx-files as parameters
    PAN_TO_CURRENTLOCATION_ON_START("panToCurrentLocationOnStart", Boolean.toString(true), Boolean.class);
    
    // additional preferences not handled here as enums
    // tableview settings: ColumnOrder, ColumnWidth, ColumnVisibility, SortOrder - see tf.helper.javafx.TableViewPreferences
    // map layer settings: Index, Enabled, EnabledOverlays - see tf.gpx.edit.leafletmap.MapLayerUsage

    public final static String MAPLAYER_PREFIX = "maplayer";
    public final static String BASELAYER_PREFIX = "baselayer";
    public final static String OVERLAY_PREFIX = "overlay";
    public final static String ADDITIONAL_MAPLAY_PREFIX = "additional";
    public final static String SEPARATOR = "-";

    public static final String PREF_STRING_PREFIX = "[ ";
    public static final String PREF_STRING_SUFFIX = " ]";
    public static final String PREF_STRING_SEP = " ::: ";

    private static final NodePreferencesStore STORE = new NodePreferencesStore(preferencesNode());

    private static final RecentFiles MYRECENTFILES = new RecentFiles(STORE, 10);

    private final String myPrefKey;
    private final String myDefaultValue;
    private final Class<?> myClass;

    private GPXEditorPreferences(final String key, final String defaultValue, final Class<?> classP) {
        myPrefKey = key;
        myDefaultValue = defaultValue;
        myClass = classP;
    }

    // TFE, 20261129: tests use their own node (set by the Gradle test tasks) - the real settings stay untouched
    private static Preferences preferencesNode() {
        final String testNode = System.getProperty("gpxeditor.preferences");
        if (testNode != null && !testNode.isBlank()) {
            return Preferences.userRoot().node(testNode);
        }
        return Preferences.userNodeForPackage(GPXEditorManager.class);
    }

    /**
     * @return the store of all preferences of GPXEditor - also for TableViewPreferences, map layers and the like
     */
    public static NodePreferencesStore store() {
        return STORE;
    }

    /**
     * TFE, 20261129: the SRTM interpolation - the stored one, otherwise taken over from the former "SRTM data average"
     * (NEAREST_ONLY = nearest, AVERAGE_NEIGHBOURS = bilinear), otherwise bilinear like GeoTagger (plan 2a).
     *
     * @return how to read between the grid points of the SRTM files
     */
    public static SrtmInterpolation srtmInterpolation() {
        // not getAsString(): that gives the default if nothing is stored - and then the old value has to be taken over
        final String stored = STORE.get(SRTM_INTERPOLATION.getKey(), "");
        for (SrtmInterpolation value : SrtmInterpolation.values()) {
            if (value.name().equals(stored)) {
                return value;
            }
        }
        return "NEAREST_ONLY".equals(SRTM_DATA_AVERAGE.getAsString()) ? SrtmInterpolation.NEAREST : SrtmInterpolation.BILINEAR;
    }

    /**
     * TFE, 20261130: the ExifTool executable - the stored one, otherwise the one the finder gives, which is then
     * stored (plan 2b).
     *
     * Quotes around the stored path are ignored, a stored value that is no path counts as none - it must never stop
     * GPXEditor from starting (final review of plan 2b).
     *
     * @param finder searches ExifTool, e.g. on the PATH - only asked while no usable path is stored
     * @return the executable, empty if none is stored and the finder has none
     */
    public static Optional<Path> exifTool(final Supplier<Optional<Path>> finder) {
        final String stored = EXIFTOOL_PATH.getAsString().replace("\"", "").trim();
        if (!stored.isEmpty()) {
            try {
                return Optional.of(Path.of(stored));
            } catch (InvalidPathException ex) {
                // e.g. "<" in it - search instead
            }
        }
        final Optional<Path> found = finder.get();
        found.ifPresent(path -> EXIFTOOL_PATH.put(path.toString()));
        return found;
    }

    /**
     * @return the recently opened gpx files
     */
    public static RecentFiles getRecentFiles() {
        return MYRECENTFILES;
    }

    @Override
    public String getKey() {
        return myPrefKey;
    }

    @Override
    public String getDefaultValue() {
        return myDefaultValue;
    }

    @Override
    public Class<?> getValueClass() {
        return myClass;
    }

    @Override
    public IPreferencesStore getStore() {
        return STORE;
    }
}
