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

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IllegalFormatException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.beans.value.ObservableValue;
import javafx.geometry.BoundingBox;
import javafx.geometry.Point2D;
import javafx.scene.CacheHint;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.input.DragEvent;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.Pane;
import javafx.scene.robot.Robot;
import javafx.scene.web.WebEvent;
import netscape.javascript.JSObject;
import org.apache.commons.collections4.BidiMap;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.bidimap.DualHashBidiMap;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.commons.text.StringEscapeUtils;
import org.controlsfx.control.PopOver;
import tf.gpx.edit.actions.ChangeListsAction;
import tf.gpx.edit.actions.FileLists;
import tf.gpx.edit.actions.GPXLineItemAction.LineItemAction;
import tf.gpx.edit.elevation.AssignElevation;
import tf.gpx.edit.elevation.ElevationProviderBuilder;
import tf.gpx.edit.elevation.ElevationProviderOptions;
import tf.gpx.edit.elevation.IElevationProvider;
import tf.gpx.edit.extension.LineStyle;
import tf.gpx.edit.helper.GPXEditorParameters;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.helper.LatLonElev;
import tf.gpx.edit.helper.LatLonHelper;
import tf.gpx.edit.helper.TimeZoneProvider;
import tf.gpx.edit.image.ImageProvider;
import tf.gpx.edit.image.MapImage;
import tf.gpx.edit.image.MapImageViewer;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.items.GPXLineItemHelper;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXRoute;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXTrackSegment;
import tf.gpx.edit.items.GPXWaypoint;
import tf.geo.LatLon;
import tf.geo.map.ExpandedGroups;
import tf.geo.map.Js;
import tf.geo.map.LeafletMapView;
import tf.geo.map.MapConfig;
import tf.geo.map.MapFeature;
import tf.geo.map.CircleIcon;
import tf.geo.map.LinePoint;
import tf.geo.map.MapIcon;
import tf.geo.map.MapListener;
import tf.geo.map.MapMarker;
import tf.geo.map.MarkerColor;
import tf.geo.map.TrackLine;
import tf.geo.map.ZoomControl;
import tf.gpx.edit.leafletmap.IGeoCoordinate;
import tf.gpx.edit.leafletmap.MapLayer;
import tf.gpx.edit.leafletmap.MapLayerState;
import tf.gpx.edit.leafletmap.MapLayerUsage;
import tf.gpx.edit.main.GPXEditor;
import tf.gpx.edit.main.StartupTiming;
import tf.gpx.edit.sun.SunPathForDay;
import tf.gpx.edit.sun.SunPathForSpecialsDates;
import tf.gpx.edit.values.EnterLatLon;
import tf.gpx.edit.values.LatLonInfoViewer;
import tf.gpx.edit.viewer.MarkerManager.SpecialMarker;
import tf.gpx.edit.viewer.charts.ChartsPane;
import tf.helper.doundo.DoUndoManager;
import tf.helper.general.IPreferencesHolder;
import tf.helper.general.ObjectsHelper;
import tf.helper.javafx.ColorConverter;
import tf.helper.javafx.ShowAlerts;

/**
 * Show GPXWaypoints of a GPXLineItem in a customized LeafletMapView using own markers and highlight selected ones
 * TFE, 20261202: based on GeoHelper's LeafletMapView (plan 3a) - GeoHelper sets up the page, the layers, the controls,
 * the coordinates and the ctrl + drag selection; TrackMap adds its scripts in onMapCreated().
 * @author thomas
 */
public class TrackMap extends LeafletMapView implements IPreferencesHolder, MapLayerState {
    private final static String LEAFLET_PATH = "/leaflet";
    private final static String MIN_EXT = ".min";

    private final static TrackMap INSTANCE = new TrackMap();

    public enum RoutingProfile {
        DrivingCar("driving-car"),
        DrivingHGV("driving-hgv"),
        CyclingRegular("cycling-regular"),
        CyclingRoad("cycling-road"),
        CyclingSafe("cycling-safe"),
        CyclingMountain("cycling-mountain"),
        CyclingTour("cycling-tour"),
        CyclingElectric("cycling-electric"),
        FootWalking("foot-walking"),
        FootHiking("foot-hiking"),
        Wheelchair("wheelchair");

        private final String profileName;
        
        RoutingProfile(final String profile) {
            profileName = profile;
        }
        
        public String getProfileName() {
            return profileName;
        }

        @Override
        public String toString() {
            return name();
        }
    }

    public enum MatchingProfile {
        Driving("driving"),
        Walking("walking"),
        Cycling("cycling");

        private final String profileName;
        
        MatchingProfile(final String profile) {
            profileName = profile;
        }
        
        public String getProfileName() {
            return profileName;
        }

        @Override
        public String toString() {
            return profileName;
        }
        
        public static MatchingProfile fromRoutingProfile(final RoutingProfile profile) {
            switch(profile) {
                case CyclingElectric, CyclingMountain, CyclingRegular, CyclingRoad, CyclingSafe, CyclingTour:
                    return Cycling;
                case DrivingCar, DrivingHGV:
                    return Driving;
                case FootHiking, FootWalking, Wheelchair:
                    return Walking;
                default :
                    return Cycling;
            }
        }
    }

    // values for amneties: https://wiki.openstreetmap.org/wiki/Key:amenity, https://wiki.openstreetmap.org/wiki/Key:tourism
    private enum SearchItem {
        Lodging("[\"tourism\"=\"hotel\"]", MarkerManager.SpecialMarker.LodgingSearchIcon, true),
        Restaurant("[\"amenity\"=\"restaurant\"]", MarkerManager.SpecialMarker.RestaurantSearchIcon, true),
        FastFood("[\"amenity\"=\"fast_food\"]", MarkerManager.SpecialMarker.FastFoodSearchIcon, true),
        Bar("[\"amenity\"=\"bar\"]", MarkerManager.SpecialMarker.BarSearchIcon, true),
        Winery("[\"amenity\"=\"winery\"]", MarkerManager.SpecialMarker.WinerySearchIcon, true),
        SearchResult("", MarkerManager.SpecialMarker.SearchResultIcon, false);
        
        private final String searchString;
        private final SpecialMarker resultMarker;
        private final boolean showInContextMenu;
        
        SearchItem(final String search, final SpecialMarker marker, final boolean showItem) {
            searchString = search;
            resultMarker = marker;
            showInContextMenu = showItem;
        }

        public String getSearchString() {
            return searchString;
        }   

        public SpecialMarker getResultMarker() {
            return resultMarker;
        }   
        
        public boolean showInContextMenu() {
            return showInContextMenu;
        }
    }
    
    // options attached to a marker rom a search
    private enum MarkerOptions {
        Searchname,
        Name,
        Cousine,
        Phone,
        Email,
        Website,
        Description;
    }
    // marker currently under mouse - if any
    private class CurrentMarker {
        private final SearchItem searchItem;
        private final int markerCount;
        private LatLonElev latlong;
        private Map<String, String> markerOptions;
        
        public CurrentMarker(final HashMap<String, String> options, final LatLonElev position) {
            assert options.get("SearchItem") != null;
            
            // searchitem is returned as just another option of the marker - we want this as separate attribute
            searchItem = SearchItem.valueOf(options.get("SearchItem"));
            options.remove("SearchItem");
            
            // markerCount is returned as just another option of the marker - we want this as separate attribute
            markerCount = Integer.parseInt(options.get("MarkerCount"));
            options.remove("MarkerCount");
            
            markerOptions = options;
            
            latlong = position;
        }
    }
    private CurrentMarker currentMarker;
    
    public enum MapButtonState {
        ON,
        OFF;
        
        public static MapButtonState fromBoolean(final Boolean state) {
            if (state) {
                return ON;
            } else {
                return OFF;
            }
        }
    }
    
    // TFE; 20220309: store stuff in properties instead of userdata for context menu
    private enum KnowProperties {
        LATLON,
        WAYPOINT,
        MARKER,
        ROUTE
    }
    
    // TFE, 20261202: one counter for the ids of markers, tracks and routes (plan 3b)
    private int idCounter = 1;

    // TFE, 20181009: store gpxRoute under cursor
    private GPXRoute currentGPXRoute;
    
    // TFE, 20190908: store waypoint under cursor
    private GPXWaypoint currentGPXWaypoint;

    private final static String NOT_SHOWN = "Not shown";
    private final static String TRACKPOINT_MARKER = "Trackpoint";
    private final static String ROUTEPOINT_MARKER = "Routepoint";
    
    // pane with the map and the panes on top of it (charts, heat map)
    private Pane myMapPane;
    // TFE, 20261202: the layers given to the map in initMap() - same order as on the page
    private final List<MapLayer> myBaselayer = new ArrayList<>();
    private final List<MapLayer> myOverlays = new ArrayList<>();
    // TFE, 20261202: ids of the tracks and routes shown via GeoHelper - and per id the shown (thinned out) waypoints of
    // the line in their order (plan 3b)
    private final Set<String> shownTracks = new LinkedHashSet<>();
    private final Map<String, List<GPXWaypoint>> shownLinePoints = new HashMap<>();
    // TFE, 20261226: per id of a route the positions its line has on the map (plan 5)
    private final Map<String, List<Position>> shownRoutePositions = new HashMap<>();
    // the map also reports longitudes beyond 180 - LatLon refuses them
    private record Position(double latitude, double longitude) {
    }
    // TFE, 20261226: undo step that still takes changes of this route - while it is drawn or a new point is moved (plan 5)
    private static final String VERTEX_NEW = "editable:vertex:new";
    private static final String VERTEX_DRAGEND = "editable:vertex:dragend";
    private static final String DRAWING_END = "editable:drawing:end";
    private ChangeListsAction openRouteStep = null;
    // TFE, 20261226: items are drawn later - only the last ones wanted until then (plan 5)
    private int drawingCount = 0;
    private boolean fitBoundsWanted = false;
    private String openRoute = null;
    private boolean isDrawingRoute = false;
    private int openRouteChangeCount = 0;
    // TFE, 20261202: all markers wanted on the map by id - sent to GeoHelper with flushMarkers() at the end of each
    // action, only the changes go to the page (plan 3b)
    private final LinkedHashMap<String, MapMarker> mapMarkers = new LinkedHashMap<>();
    // TFE, 20191125: a selected track or route point is a small yellow circle with red border
    private static final CircleIcon SELECTED_POINT_ICON = new CircleIcon(4, "red", "yellow", 1, 1.0);

    private GPXEditor myGPXEditor;

    private List<GPXMeasurable> myGPXLineItems;

    // store gpxlineitem fileWaypointsCount, trackSegments, routes + markers as apache bidirectional map
    private final BidiMap<String, GPXWaypoint> fileWaypoints = new DualHashBidiMap<>();
    private final BidiMap<String, GPXWaypoint> selectedWaypoints = new DualHashBidiMap<>();
    private final BidiMap<String, GPXTrackSegment> trackSegments = new DualHashBidiMap<>();
    private final BidiMap<String, GPXWaypoint> trackWaypoints = new DualHashBidiMap<>();
    private final BidiMap<String, GPXRoute> routes = new DualHashBidiMap<>();
    private final BidiMap<String, GPXWaypoint> routeWaypoints = new DualHashBidiMap<>();

    // store start/end fileWaypointsCount of trackSegments and routes + markers as apache bidirectional map
    private final BidiMap<String, GPXWaypoint> markers = new DualHashBidiMap<>();
    
    // TFE, 20210820: keep track of map images that we have visited so far
    private final List<MapImage> mapImages = new ArrayList<>();
    private final PopOver mapImagePopOver = new PopOver();
    private Integer currentMapImageId = null;

    private BoundingBox mapBounds;

    private boolean isLoaded = false;
    private boolean isInitialized = false;
    // TFE, 20261210: no open groups stored - a change of the base layer opens its group in the tree (plan 3d)
    private boolean expandSelectedGroup = true;
    // TFE, 20261129: panes, mouse handlers and context menu of the map exist - they survive a new map page
    private boolean isFxSetUp = false;
    
    private TrackMap() {
        // TFE, 20261202: GeoHelper keeps the callback as "jscallback" and "console" of the page
        super(new TrackMapCallback());
        ((TrackMapCallback) callback()).setTrackMap(this);

        // TFE, 20261202: ctrl + drag is drawn by GeoHelper - rectangles below 3 pixels are clicks (plan 3a, K7)
        setMapListener(new MapListener() {
            // TFE, 20261202: clicking, dragging and hovering markers come from GeoHelper (plan 3b)
            @Override
            public void markerClicked(final String id, final boolean shiftDown) {
                final MapMarker marker = mapMarkers.get(id);
                if (marker != null) {
                    selectGPXWaypointFromMarker(id, new LatLonElev(marker.position().latitude(), marker.position().longitude()), shiftDown);
                }
            }

            @Override
            public void markerMoved(final String id, final LatLon position) {
                moveGPXWaypoint(id, new LatLonElev(position.latitude(), position.longitude()));
            }

            @Override
            public void markerHovered(final String id, final LatLon position, final boolean entered) {
                if (entered) {
                    setCurrentWaypoint(id, position.latitude(), position.longitude());
                } else {
                    removeCurrentWaypoint();
                }
            }

            @Override
            public void areaSelected(final LatLon southWest, final LatLon northEast, final boolean shiftDown) {
                selectGPXWaypointsInBoundingBox("",
                        new BoundingBox(southWest.latitude(), southWest.longitude(),
                                northEast.latitude() - southWest.latitude(), northEast.longitude() - southWest.longitude()),
                        shiftDown);
            }
        });

        currentMarker = null;
        currentGPXRoute = null;

        // TFE, 20200121: show height with coordinate in context menu; try local SRTM data first to avoid remote calls
        // TFE, 20261129: the provider is built for each request - see getElevationForCoordinate()

        setVisible(false);
        
        getStylesheets().add(TrackMap.class.getResource("/GPXEditor_TrackMap.min.css").toExternalForm());
        
        // init popover for images
        mapImagePopOver.setAutoHide(false);
        mapImagePopOver.setAutoFix(true);
        mapImagePopOver.setCloseButtonEnabled(true);
        mapImagePopOver.setDetached(true);
        mapImagePopOver.setArrowLocation(PopOver.ArrowLocation.TOP_CENTER);
        mapImagePopOver.setArrowSize(0);

        mapImagePopOver.addEventHandler(KeyEvent.KEY_PRESSED, (t) -> {
            if (MapImageViewer.isCompleteCode(t.getCode())) {
                hidePicturePopup(currentMapImageId);
            }
        });
    }
    
    public static TrackMap getInstance() {
        return INSTANCE;
    }
    
    public void initMap() {
        myBaselayer.clear();
        myBaselayer.addAll(MapLayerUsage.getInstance().getEnabledSortedBaselayer());
        myOverlays.clear();
        myOverlays.addAll(MapLayerUsage.getInstance().getEnabledSortedOverlays());

        // TFE, 20261202: GeoHelper's map (plan 3a): zoom buttons top right, scale bottom left, coordinates top left
        final IGeoCoordinate center = GPXEditorParameters.getInstance().getMapCenter();
        final MapConfig defaultConfig = new MapConfig(
                myBaselayer.stream().map(MapLayer::toGeoLayer).toList(),
                myOverlays.stream().map(MapLayer::toGeoLayer).toList(),
                new LatLon(center.getLatitude(), center.getLongitude()),
                10,
                40,
                15,
                ZoomControl.TOP_RIGHT,
                EnumSet.of(MapFeature.COORDINATES));
        // TFE, 20261210: the groups of the layer tree as the user left them; nothing stored: the group of the shown base
        // layer is opened (plan 3d)
        final Optional<Set<String>> expandedGroups = ExpandedGroups.fromPreference(GPXEditorPreferences.MAP_EXPANDED_GROUPS.getAsString());
        expandSelectedGroup = expandedGroups.isEmpty();
        final MapConfig myMapConfig = expandedGroups.map(defaultConfig::withExpandedGroups).orElse(defaultConfig);

        // TFE, 20261129: initMap() runs again after Preferences -> Import (GPXEditor.initialize): displayMap() loads a new
        // page without our scripts - onMapCreated() adds them again
        isInitialized = false;
        final CompletableFuture<Void> cfMapLoadState = displayMap(myMapConfig);
        cfMapLoadState.whenComplete((Void result, Throwable u) -> {
            // TFE, 20210219: things could also go wrong here...
            if (u != null) {
                Logger.getLogger(TrackMap.class.getName()).log(Level.SEVERE, "Map initialization failed!", u);
            }
        });
    }

    /**
     * TFE, 20261202: GeoHelper has set up the page, the layers and the controls - now our scripts (plan 3a).
     */
    @Override
    protected void onMapCreated() {
        isLoaded = true;
        initialize();
    }
    
    public void setEnable(final boolean enabled) {
        setDisable(!enabled);
        setVisible(enabled);
        
        getWebView().setDisable(!enabled);
        getWebView().setVisible(enabled);
    }

    private void initialize() {
        if (!isInitialized) {
//            System.out.println("Start map initialize: " + Instant.now());
//            // get console.log output in java as well
//            // https://stackoverflow.com/a/49077436
//            com.sun.javafx.webkit.WebConsoleListener.setDefaultListener(
//                (webView, message, lineNumber, sourceId)-> System.out.println("Console: [" + sourceId + ":" + lineNumber + "] " + message)
//            );
            // show "alert" Javascript messages in stdout (useful to debug)
            getWebView().getEngine().setOnAlert((WebEvent<String> arg0) -> {
                System.out.println("TrackMap: " + arg0.getData());
            });
            
            getWebView().setCache(true);
            getWebView().setCacheHint(CacheHint.SPEED);
                
            // TFE, 20230130: lets try firebug once again
            // https://stackoverflow.com/a/73124798
            //execScript("var firebug=document.createElement('script');firebug.setAttribute('src','https://lupatec.eu/getfirebug/firebug-lite-compressed.js');document.body.appendChild(firebug);(function(){if(window.firebug.version){firebug.init();}else{setTimeout(arguments.callee);}})();void(firebug);");
        
            // TFE, 20261202: "jscallback" and "console" are set by GeoHelper - with our TrackMapCallback (plan 3a, K3)

            addStyleFromPath(LEAFLET_PATH + "/leaflet" + MIN_EXT + ".css");

            // map helper functions for selecting, clicking, ...
            // TFE, 20261202: unminified - changed in plan 3b, no measurable difference in load time
            addScriptFromPath(LEAFLET_PATH + "/MapHelper.js");

            // map helper functions for manipulating layer control entries
            // TFE, 20261205: unminified - the .min.js was older and didn't switch overlays per base layer (plan 3c, point 7)
            // TFE, 20261210: with stored open groups a change of the base layer doesn't open its group (plan 3d)
            execScript("var expandSelectedGroup = " + expandSelectedGroup + ";");
            addScriptFromPath(LEAFLET_PATH + "/LayerControl.js");
            // set api key for open cycle map
//            execScript("changeMapLayerUrl(1, \"https://tile.thunderforest.com/cycle/{z}/{x}/{y}.png?apikey=" + GPXEditorPreferences.OPENCYCLEMAP_API_KEY.getAsString() + "\");");

            Platform.runLater(() -> {
                // TFE, 20261202: mouse and center coordinates come from GeoHelper (MapFeature.COORDINATES, plan 3a, K6)

                // TFE, 20261202: icons of markers are GeoHelper's PngIcons - TrackMarker.js isn't needed anymore (plan 3b)

    //            // https://github.com/Leaflet/Leaflet.Editable
                addScriptFromPath(LEAFLET_PATH + "/editable/Leaflet.Editable.min.js");
                // TFE, 20200510: draw instead of editable
                // TFE, 20201025: rolled back since "New Route" not working properly
                // since we have an optimization for many waypointsToShow here...
    //            addScriptFromPath(LEAFLET_PATH + "/draw/Leaflet.draw" + MIN_EXT + ".js");
    //            addScriptFromPath(LEAFLET_PATH + "/draw/Leaflet.Draw.Event" + MIN_EXT + ".js");
    //            addScriptFromPath(LEAFLET_PATH + "/draw/ext/TouchEvents" + MIN_EXT + ".js");
    //            addScriptFromPath(LEAFLET_PATH + "/draw/edit/handler/Edit.Poly" + MIN_EXT + ".js");
    //            addScriptFromPath(LEAFLET_PATH + "/draw/edit/handler/vertices-edit-lazy" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/EditRoutes.js");

                // https://github.com/smeijer/leaflet-geosearch
                // https://smeijer.github.io/leaflet-geosearch/#openstreetmap
                addStyleFromPath(LEAFLET_PATH + "/search/leaflet-search.src" + MIN_EXT + ".css");
                addScriptFromPath(LEAFLET_PATH + "/search/leaflet-search.src" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/GeoSearch" + MIN_EXT + ".js");
                // load search icon later after markers are initialized

                // support for autorouting
                // https://github.com/perliedman/leaflet-routing-machine
                addStyleFromPath(LEAFLET_PATH + "/routing/leaflet-routing-machine" + MIN_EXT + ".css");
                addScriptFromPath(LEAFLET_PATH + "/routing/leaflet-routing-machine" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/openrouteservice/ors-js-client" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/openrouteservice/L.Routing.OpenRouteServiceV2" + MIN_EXT + ".js");
                addStyleFromPath(LEAFLET_PATH + "/geocoder/Control.Geocoder" + MIN_EXT + ".css");
                addScriptFromPath(LEAFLET_PATH + "/geocoder/Control.Geocoder" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/Routing.js");
                // we need an api key
                execScript("initRouting(\"" + GPXEditorPreferences.ROUTING_API_KEY.getAsString() + "\");");

                // support for ruler
                // https://github.com/gokertanrisever/leaflet-ruler
                addStyleFromPath(LEAFLET_PATH + "/ruler/leaflet-ruler" + MIN_EXT + ".css");
                addScriptFromPath(LEAFLET_PATH + "/ruler/leaflet-ruler" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/Ruler" + MIN_EXT + ".js");

                // add support for lat / lon lines
                // https://github.com/cloudybay/leaflet.latlng-graticule
                addScriptFromPath(LEAFLET_PATH + "/graticule/leaflet.latlng-graticule" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/ShowLatLan" + MIN_EXT + ".js");

                // support for custom buttons
                // https://github.com/CliffCloud/Leaflet.EasyButton
                addStyleFromPath(LEAFLET_PATH + "/easybutton/easy-button" + MIN_EXT + ".css");
                addScriptFromPath(LEAFLET_PATH + "/easybutton/easy-button" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/ChartsPaneButton" + MIN_EXT + ".js");
                // TFE, 20200313: support for heat map
                addScriptFromPath(LEAFLET_PATH + "/HeatMapButton" + MIN_EXT + ".js");

                // support to re-center
                addStyleFromPath(LEAFLET_PATH + "/CenterButton" + MIN_EXT + ".css");
                addScriptFromPath(LEAFLET_PATH + "/CenterButton" + MIN_EXT + ".js");

                // support for playback
                // https://github.com/hallahan/LeafletPlayback
                addScriptFromPath(LEAFLET_PATH + "/jquery/jquery-3.5.1.slim" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/playback/LeafletPlayback" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/Playback" + MIN_EXT + ".js");
                addStyleFromPath(LEAFLET_PATH + "/Playback" + MIN_EXT + ".css");

                // geolocation not working in webview

                // TFE, 2020820: support for images on maps
                // TFE, 20261202: markercluster is loaded by GeoHelper (plan 3a)
                addScriptFromPath(LEAFLET_PATH + "/PictureIcons" + MIN_EXT + ".js");
                setPictureIconsButtonState(GPXEditorPreferences.SHOW_IMAGES_ON_MAP.getAsType());

                // TFE, 20220309: support for sunrise / sunset lines on map
                addScriptFromPath(LEAFLET_PATH + "/SunriseSunset" + MIN_EXT + ".js");
                addStyleFromPath(LEAFLET_PATH + "/SunriseSunset" + MIN_EXT + ".css");

                // TFE, 20230201: show / hide timezones overlay
                addScriptFromPath(LEAFLET_PATH + "/timezones/L.timezones" + MIN_EXT + ".js");
                addScriptFromPath(LEAFLET_PATH + "/Timezones" + MIN_EXT + ".js");

    //            System.out.println("  JS+CSS loaded: " + Instant.now());

              // TFE, 20261129: the JavaFX side is set up only once - a new map page (see initMap()) only needs the scripts
              if (!isFxSetUp) {
                myMapPane = (Pane) getParent();
            
                // TFE, 20200317: add heat map
                final HeatMapPane heatMapPane = HeatMapPane.getInstance();
                myMapPane.prefHeightProperty().addListener((ObservableValue<? extends Number> observable, Number oldValue, Number newValue) -> {
                    if (newValue != null && newValue != oldValue) {
                        heatMapPane.setSize(myMapPane.getWidth(), newValue.doubleValue());
                        if (heatMapPane.isVisible()) {
                            updateHeatMapPane();
                        }
                    }
                });
                myMapPane.prefWidthProperty().addListener((ObservableValue<? extends Number> observable, Number oldValue, Number newValue) -> {
                    if (newValue != null && newValue != oldValue) {
                        heatMapPane.setSize(newValue.doubleValue(), myMapPane.getHeight());
                        if (heatMapPane.isVisible()) {
                            updateHeatMapPane();
                        }
                    }
                });
                heatMapPane.setSize(myMapPane.getWidth(), myMapPane.getHeight());
                myMapPane.getChildren().add(heatMapPane); 
                heatMapPane.toFront();
                heatMapPane.setVisible(false);

//                System.out.println("  Heatmap loaded: " + Instant.now());

                // TFE, 20190712: show heightchart above trackSegments - like done in leaflet-elevation
                // TFE, 20191119: show chartsPane pane instead to support multiple charts (height, speed, ...)
                final ChartsPane chartsPane = ChartsPane.getInstance();
                // TFE, 20200214: allow resizing of pane and store height as percentage in preferences
    //            chartsPane.prefHeightProperty().bind(Bindings.multiply(parentPane.heightProperty(), 0.25));
                final double percentage = GPXEditorPreferences.CHARTSPANE_HEIGHT.getAsType();
                chartsPane.setPrefHeight(myMapPane.getHeight() * percentage);
                chartsPane.setMinHeight(60.0);
                chartsPane.prefHeightProperty().addListener((ObservableValue<? extends Number> observable, Number oldValue, Number newValue) -> {
                    // store height in percentage as preference
                    if (newValue != null && newValue != oldValue) {
                        GPXEditorPreferences.CHARTSPANE_HEIGHT.put(newValue.doubleValue() / myMapPane.getHeight());
                    }
                });
                myMapPane.prefHeightProperty().addListener((ObservableValue<? extends Number> observable, Number oldValue, Number newValue) -> {
                    // resize chartsPane with pane - not done via bind() anymore
                    if (newValue != null && newValue != oldValue) {
                        // reload preference - might have changed in the meantime
                        final double perc = GPXEditorPreferences.CHARTSPANE_HEIGHT.getAsType();
                        final double newHeight = newValue.doubleValue() * perc;
                        chartsPane.setPrefHeight(newHeight);
    //                    System.out.println("newValue: " + newValue.doubleValue() + ", chartHeight: " + chartsPane.getHeight());
                    }
                });
                chartsPane.prefWidthProperty().bind(myMapPane.prefWidthProperty());
                // TODO: scale chartsPane in x direction - not happening automatically ???
                AnchorPane.setBottomAnchor(chartsPane, 20.0);
                myMapPane.getChildren().add(chartsPane); 
                chartsPane.toFront();
                chartsPane.setVisible(false);
                
//                System.out.println("  Chartspane loaded: " + Instant.now());

                // TFE, 20261202: the rectangle of mouse + cntrl is drawn by GeoHelper - see setMapListener() in the
                // constructor (plan 3a, K7)

                // TODO: disable heatmap while dragging
    
                // enable drag & drop of gpx by routing events to GPXTreeTableView?
                getWebView().setOnDragOver((DragEvent event) -> {
                    myGPXEditor.onDragOver(event);
                });

                getWebView().setOnDragDropped((DragEvent event) -> {
                    myGPXEditor.onDragDropped(event);
                });

                // we want our own context menu!
                getWebView().setContextMenuEnabled(false);
                createContextMenu();

//                System.out.println("  Contextmenu loaded: " + Instant.now());
              }
                // TFE, 20261129: GPXEditor.initialize() clears the map pane again (Preferences -> Import) - put the panes on
                // top of the map back
                for (javafx.scene.Node overlayPane : List.<javafx.scene.Node>of(HeatMapPane.getInstance(), ChartsPane.getInstance())) {
                    if (!myMapPane.getChildren().contains(overlayPane)) {
                        myMapPane.getChildren().add(overlayPane);
                        overlayPane.toFront();
                        overlayPane.setVisible(false);
                    }
                }

                // the icons used by name in our scripts - again for each new map page
                MarkerManager.getInstance().loadSpecialIcons();

                // now we can set the search icon to use
                execScript("setSearchResultIcon(\"" + MarkerManager.SpecialMarker.SearchResultIcon.getMarkerIcon().getIconJSName() + "\");");

//                System.out.println("  Icons loaded: " + Instant.now());

                // TFE, 20210614: needs to be set before call to setCurrentBaselayer()
                isInitialized = true;
                
                initializeAfterMapLoaded();

                // TFE, 20190901: load preferences - now things are up & running
                // TFE, 20261129: only after the first page - it opens the files of the command line, inits the image store, ...
                if (!isFxSetUp) {
                    isFxSetUp = true;
                    myGPXEditor.initializeAfterMapLoaded();
                    StartupTiming.mark(StartupTiming.MAP);
                }

//                System.out.println("  Initalize after map loaded completed: " + Instant.now());
            });

            // TFE, 20200713: show empty map in any case - no need to have a gpx loaded
            // center to current location - NOT WORKING, see LeafletMapView
//            execScript("centerToLocation();");
            setVisible(true);
            
//            System.out.println("  Set visible: " + Instant.now());

            // TFE, 20211105: initialize bounding box here
            final Double[] bounds = new Double[4];
            final JSObject jsValue = (JSObject) execScript("getMapBounds();");
            Object slotVal;
            for (int i = 0; i < 4; i++) {
                slotVal = jsValue.getSlot(i);
                if ("undefined".equals(slotVal.toString())) {
                    break;
                }
                bounds[i] = Double.valueOf(slotVal.toString());
            }
            mapBounds = new BoundingBox(bounds[0], bounds[1], bounds[2]-bounds[0], bounds[3]-bounds[1]);

//            System.out.println("Done map initialize: " + Instant.now());
        }
    }
    private void initializeAfterMapLoaded() {
        // TFE, 20200713: now we can enable the overlays per baselayer
        setOverlaysForBaselayer();
        // set current layer
        setCurrentBaselayer(GPXEditorPreferences.INITIAL_BASELAYER.getAsType());

//                System.out.println("  Overlays loaded: " + Instant.now());

        // TFE, 20180901: load stored values for track & height map
        GPXTrackviewer.getInstance().loadPreferences(GPXEditorPreferences.store());
    }
    
    private void createContextMenu() {
        // https://stackoverflow.com/questions/27047447/customized-context-menu-on-javafx-webview-webengine
        final ContextMenu contextMenu = new ContextMenu();

        // only a placeholder :-) text will be overwritten, when context menu is shown
        final MenuItem showCord = new MenuItem("Show coordinate");
        // TFE; 20210115: open coordinate in browser (hopefully google...)
        showCord.setOnAction((t) -> {
            if (myGPXEditor.getHostServices() != null) {
                assert (contextMenu.getProperties().get(KnowProperties.LATLON) != null);
                final LatLonElev curLocation = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.LATLON));

                final GPXWaypoint curWaypoint = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.WAYPOINT));
                
                String searchString;
                if (curWaypoint != null && curWaypoint.getName() != null && !curWaypoint.getName().isEmpty()) {
                    searchString = curWaypoint.getName();
                } else {
                    // TFE, 20240324: insert comma since searching is otherwise messed up for negative lngs
                    searchString = curLocation.getLatitude().toString() + "," + curLocation.getLongitude().toString();
                }

                try {
                    // https://stackoverflow.com/a/57147734
                    final String asciiString = String.format(Locale.US, GPXEditorPreferences.SEARCH_URL.getAsString(), new URI(null, searchString, null).toASCIIString());
                    
                    myGPXEditor.getHostServices().showDocument(asciiString);
                } catch (IllegalFormatException | URISyntaxException ex) {
                    Logger.getLogger(TrackMap.class.getName()).log(Level.SEVERE, null, ex);
                }
            }
        });
        
        final MenuItem showHorizon = new MenuItem("Show Horizon");
        showHorizon.setOnAction((event) -> {
            assert (contextMenu.getProperties().get(KnowProperties.LATLON) != null);
            LatLonElev curLocation = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.LATLON));

            final GPXWaypoint curWaypoint = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.WAYPOINT));
            if (curWaypoint != null) {
                curLocation = new LatLonElev(curWaypoint.getLatitude(), curWaypoint.getLongitude(), curWaypoint.getElevation());
            }

            myGPXEditor.showHorizon(curLocation);
        });
        
        // TFE; 20220309: support to show sunrise / sunset directions
        final MenuItem showSunriseSunset = new MenuItem("Show Sunrise/Sunset");
        showSunriseSunset.setOnAction((event) -> {
            assert (contextMenu.getProperties().get(KnowProperties.LATLON) != null);
            LatLonElev curLocation = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.LATLON));

            final GPXWaypoint curWaypoint = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.WAYPOINT));
            if (curWaypoint != null) {
                curLocation = new LatLonElev(curWaypoint.getLatitude(), curWaypoint.getLongitude(), curWaypoint.getElevation());
            }

            // get data and add as lines AND make sure those get ereased on changing of location
            final GregorianCalendar time = GregorianCalendar.from(ZonedDateTime.now());
            time.setTimeZone(TimeZoneProvider.getInstance().getTimeZone(curLocation));
            final SunPathForDay sunPathForDay = new SunPathForDay(time, curLocation, 69.29);
            sunPathForDay.calcSunriseSunsetForHorizon();
            
//            final StringBuilder builder = new StringBuilder();
//            if (sunPathForDay.sunNeverRises()) {
//                builder.append("The sun doesn't rise today");
//            } else if (sunPathForDay.getFirstSunriseAboveHorizon() == null) {
//                builder.append("The sun doesn't rise above the horizon today");
//            }
//            if (sunPathForDay.sunNeverSets() && sunPathForDay.getLastSunsetBelowHorizon() == null) {
//                builder.append("The sun doesn't set today");
//                return;
//            }
            // show lines to rise & set locations
            if (sunPathForDay.getFirstSunriseAboveHorizon() != null) {
                final IGeoCoordinate sunRiseLoc = sunPathForDay.getSunriseAboveHorizon().get(sunPathForDay.getSunriseAboveHorizon().firstKey()).getValue();
                execScript("setSunrise(" + transformToJavascriptArray(Arrays.asList(curLocation, sunRiseLoc)) + ");");

//                final ZonedDateTime sunRise = sunPathForDay.getFirstSunriseAboveHorizon().toZonedDateTime();
//                System.out.println("Sun rises " + TIME_FORMATTER.format(sunRise) + " over " + sunRiseLoc);
//                builder.append("The sun rises ").append(TIME_FORMATTER.format(sunRise)).append("<br />&nbsp;&nbsp;&nbsp;over ").append(sunRiseLoc);
            }
            if (sunPathForDay.getLastSunsetBelowHorizon() != null) {
                final IGeoCoordinate sunSetLoc = sunPathForDay.getSunsetBelowHorizon().get(sunPathForDay.getSunsetBelowHorizon().lastKey()).getValue();
                execScript("setSunset(" + transformToJavascriptArray(Arrays.asList(curLocation, sunSetLoc)) + ");");

//                final ZonedDateTime sunSet = sunPathForDay.getLastSunsetBelowHorizon().toZonedDateTime();
//                System.out.println("Sun sets " + TIME_FORMATTER.format(sunSet) + " below " + sunSetLoc);
//                if (!builder.equals(time)) {
//                    builder.append("<br />");
//                }
//                builder.append("The sun sets ").append(TIME_FORMATTER.format(sunSet)).append("<br />&nbsp;&nbsp;&nbsp;below ").append(sunSetLoc);
            }
//            execScript("setSunriseSunsetPopup(\'" + 
//                    StringEscapeUtils.escapeEcmaScript(builder.toString()).
//                            replace("'", "u0027").
//                            replace("\"", "u0022") + 
//                    "\');");

            // let our central class handle the output cases...
            SunPathForSpecialsDates.TODAY.setDate(time);
            SunPathForSpecialsDates.TODAY.setPath(sunPathForDay); 
            final String tooltip = SunPathForSpecialsDates.TODAY.toString().replace("\n", "<br />").replace("\t", " ");
            execScript("setSunriseSunsetPopup(\'" + StringEscapeUtils.escapeEcmaScript(tooltip) + "\');");
        });

        final MenuItem editWaypoint = new MenuItem("Edit Waypoint");
        editWaypoint.setOnAction((event) -> {
            final GPXWaypoint curWaypoint = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.WAYPOINT));
            if (curWaypoint != null) {
                myGPXEditor.editGPXWaypoints(Arrays.asList(curWaypoint));
            }
        });

        final MenuItem addWaypoint = new MenuItem("Add Waypoint");
        addWaypoint.setOnAction((event) -> {
            final GPXWaypoint curWaypoint = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.WAYPOINT));
            // check if a waypoint is under the cursor in leaflet - if yes, use its values
            if (curWaypoint == null) {
                if (!CollectionUtils.isEmpty(myGPXLineItems)) {
                    // we might be routing...
                    execScript("stopRouting(false);");

                    assert (contextMenu.getProperties().get(KnowProperties.LATLON) != null);
                    LatLonElev curLocation = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.LATLON));

                    // check if a marker is under the cursor in leaflet - if yes, use its values
                    final CurrentMarker curMarker = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.MARKER));
                    if (curMarker != null) {
                        curLocation = curMarker.latlong;
                    }

                    final GPXWaypoint newGPXWaypoint = new GPXWaypoint(myGPXLineItems.get(0).getGPXFile(), curLocation.getLatitude(), curLocation.getLongitude());

                    if (curMarker != null) {
                        // set name / description / comment from search cmdString marker options (if any)
                        if (curMarker.markerOptions.containsKey(MarkerOptions.Name.name())) {
                            newGPXWaypoint.setName(curMarker.markerOptions.get(MarkerOptions.Name.name()));
                        }

                        String description = "";
                        if (curMarker.markerOptions.containsKey(MarkerOptions.Description.name())) {
                            description = description + curMarker.markerOptions.get(MarkerOptions.Description.name());
                        } else {
                            // lets see if we have other values from the marker in leaflet...
                            if (curMarker.markerOptions.containsKey(MarkerOptions.Cousine.name())) {
                                description = description + "Cousine: " + curMarker.markerOptions.get(MarkerOptions.Cousine.name());
                            }
                            if (curMarker.markerOptions.containsKey(MarkerOptions.Phone.name())) {
                                if (!description.isEmpty()) {
                                    description += "; ";
                                }
                                description = description + "Phone: " + curMarker.markerOptions.get(MarkerOptions.Phone.name());
                            }
                            if (curMarker.markerOptions.containsKey(MarkerOptions.Email.name())) {
                                if (!description.isEmpty()) {
                                    description += "; ";
                                }
                                description = description + "Email: " + curMarker.markerOptions.get(MarkerOptions.Email.name());
                            }
                            if (curMarker.markerOptions.containsKey(MarkerOptions.Website.name())) {
                                if (!description.isEmpty()) {
                                    description += "; ";
                                }
                                description = description + "Website: " + curMarker.markerOptions.get(MarkerOptions.Website.name());
                            }
                        }
                        if (!description.isEmpty()) {
                            newGPXWaypoint.setDescription(description);
                        }

                        newGPXWaypoint.setSym(curMarker.searchItem.getResultMarker().getMarkerName());

                        // remove marker from leaflet search results to avoid double markers
                        execScript("removeSearchResult(\"" + curMarker.markerCount + "\");");
                    }

                    // TFE, 20261228: before the waypoint is added - so its height is part of the same undo step (plan 5b)
                    if (GPXEditorPreferences.AUTO_ASSIGN_HEIGHT.getAsType()) {
                        AssignElevation.getInstance().assignElevations(List.of(newGPXWaypoint));
                    }

                    final String waypoint = addMarkerAndCallback(
                                    newGPXWaypoint,
                                    "",
                                    MarkerManager.pngIcon(MarkerManager.getInstance().getMarkerForWaypoint(newGPXWaypoint), MarkerManager.DEFAULT_ICON_SIZE),
                                    0,
                                    true);
                    fileWaypoints.put(waypoint, newGPXWaypoint);
                    flushMarkers();

                    myGPXEditor.insertWaypointsAtPosition(myGPXLineItems.get(0).getGPXFile(), Arrays.asList(newGPXWaypoint), GPXEditor.RelativePosition.BELOW);

                }
            } else {
                myGPXEditor.deleteWaypoints(Arrays.asList(curWaypoint));
            }
        });

        final MenuItem addRoute = new MenuItem("Add Route");
        addRoute.setOnAction((event) -> {
            final GPXRoute curRoute = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.ROUTE));
            // check if a gpxRoute is under the cursor in leaflet - if yes, use its values
            if (curRoute == null) {
                // we might be routing...
                execScript("stopRouting(false);");
            
                // start new editable gpxRoute
                final String routeName = nextId("route");

                final GPXRoute gpxRoute = new GPXRoute(myGPXLineItems.get(0).getGPXFile());
                gpxRoute.setName("New route" + (routes.size() + 1));

                // TFE, 20261226: with undo - one step until drawing ends (plan 5)
                // a route that is still drawn ends here - its last changes belong to its own step
                execScript("myMap.editTools.stopDrawing();");
                final GPXFile gpxFile = myGPXLineItems.get(0).getGPXFile();
                startRouteStep(routeName, true, gpxFile, () -> gpxFile.getGPXRoutes().add(gpxRoute));

                // TFE, 20261202: the new line is a track of GeoHelper - removed with the others (plan 3b)
                execScript("startNewRoute(\"" + routeName + "\");");

                shownTracks.add(routeName);
                shownLinePoints.put(routeName, new ArrayList<>());
                shownRoutePositions.put(routeName, new ArrayList<>());
                routes.put(routeName, gpxRoute);

                // refresh fileWaypointsCount list without refreshing map...
                myGPXEditor.refresh();
            } else {
                // start autorouting on current gpxRoute
                execScript("startRouting(\"" + 
                        routes.getKey(curRoute) + "\", \"" + 
                        ((TrackMap.RoutingProfile) GPXEditorPreferences.ROUTING_PROFILE.getAsType())
                                .getProfileName() + "\");");
            }
        });
        
        final MenuItem separator = new SeparatorMenuItem();
        
        final Menu searchPoints = new Menu("Search...");
        // iterate over all search items and add submenu to search
        for (SearchItem item : SearchItem.values()) {
            if (item.showInContextMenu) {
                final MenuItem search = new MenuItem(item.name());
                search.setOnAction((event) -> {
                    // we might be routing...
                    execScript("stopRouting(false);");
            
                    assert (contextMenu.getProperties().get(KnowProperties.LATLON) != null);
                    final LatLonElev curLocation = ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.LATLON));

                    searchItems(item, curLocation);
                });

                searchPoints.getItems().add(search);
            }
        }
        
        // TFE, 20220814: add goto menu item
        final MenuItem gotoCoordinate = new MenuItem("Goto Coordinate");
        gotoCoordinate.setOnAction((event) -> {
            gotoCoordinate(true);
        });
        
        // TFE, 20260111: add info on coordinate
        final MenuItem infoForCoordinate = new MenuItem("What is here?");
        infoForCoordinate.setOnAction((event) -> {
            infoForCoordinate(ObjectsHelper.uncheckedCast(contextMenu.getProperties().get(KnowProperties.LATLON)));
        });
        
        contextMenu.getItems().addAll(showCord, editWaypoint, addWaypoint, addRoute, separator, searchPoints, gotoCoordinate, infoForCoordinate, showHorizon, showSunriseSunset);

//        // tricky: setOnShowing isn't useful here since its not called for two subsequent right mouse clicks...
        contextMenu.anchorXProperty().addListener((ObservableValue<? extends Number> observable, Number oldValue, Number newValue) -> {
            updateContextMenu("X", observable, oldValue, newValue, contextMenu, 
                    showCord, 
                    showHorizon, 
                    showSunriseSunset, 
                    editWaypoint, 
                    addWaypoint, 
                    addRoute);
        });
        contextMenu.anchorYProperty().addListener((ObservableValue<? extends Number> observable, Number oldValue, Number newValue) -> {
            updateContextMenu("Y", observable, oldValue, newValue, contextMenu, 
                    showCord, 
                    showHorizon, 
                    showSunriseSunset, 
                    editWaypoint, 
                    addWaypoint, 
                    addRoute);
        });

        getWebView().setOnMousePressed(e -> {
            if (e.getButton() == MouseButton.SECONDARY) {
                execScript("hideSunriseSunset()");
                contextMenu.show(getWebView(), e.getScreenX(), e.getScreenY());
            } else {
                contextMenu.hide();
            }
        });
    }
    // TFE, 20261210: Overpass instance from the preferences, own user agent, in the background; problems are shown to the
    // user instead of only logged (plan 3d)
    private void searchItems(final SearchItem searchItem, final LatLonElev latlong) {
        final String query = "[out:json];node(around:" +
                GPXEditorPreferences.SEARCH_RADIUS.getAsString() + ".0," +
                latlong.getLatitude() + "," + latlong.getLongitude() + ")" +
                searchItem.getSearchString() + ";out;";
        final String server = GPXEditorPreferences.OVERPASS_URL.getAsString();

        CompletableFuture.supplyAsync(() -> {
            try {
                // a server that can't be reached must not hold up the next one
                final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
                return OverpassSearch.search(server, client, query, latlong.getLatitude(), latlong.getLongitude());
            } catch (IOException ex) {
                throw new CompletionException(ex);
            }
        }).whenComplete((response, error) -> Platform.runLater(() -> {
            if (error == null) {
                execScript("showSearchResults(\"" + searchItem.name() + "\", \"" + StringEscapeUtils.escapeEcmaScript(response) + "\", \"" + searchItem.getResultMarker().getMarkerIcon().getIconJSName() + "\");");
            } else {
                final Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
                if (cause instanceof IOException) {
                    // expected (server down, wrong URL, ...): OverpassSearch's message says it all, no stack trace
                    Logger.getLogger(TrackMap.class.getName()).log(Level.WARNING, "Overpass search failed: {0}", cause.getMessage());
                } else {
                    Logger.getLogger(TrackMap.class.getName()).log(Level.WARNING, "Overpass search failed", cause);
                }
                final String message = cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
                ShowAlerts.getInstance().showAlert(Alert.AlertType.ERROR, "Search", "Overpass search failed",
                        message + "\n\n" + OverpassSearch.ownServer(server)
                                .map(own -> "Check \"'Search...' server (Overpass)\" in the preferences - currently: " + own)
                                .orElse("Please try again later - or set another one as \"'Search...' server (Overpass)\" in the preferences."),
                        new ButtonType("OK", ButtonBar.ButtonData.OK_DONE));
            }
        }));
    }
    private LatLonElev pointToLatLong(double x, double y) {
        final Point2D point = myMapPane.screenToLocal(x, y);
//        System.out.println("Point: x  : " + point.getX() + ", y  : " + point.getY());
        final JSObject latlng = (JSObject) execScript("getLatLngForPoint(" +
                point.getX() + ", " +
                point.getY() + ");");
        final Double pointlat = (Double) latlng.getSlot(0);
        final Double pointlng = (Double) latlng.getSlot(1);
        
//        // and now reverse for testing
//        final JSObject altpoint = (JSObject) execScript("getPointForLatLng(" +
//                pointlat + ", " +
//                pointlng + ");");
//        final Double pointx = (Double) altpoint.getSlot(0);
//        final Double pointy = (Double) altpoint.getSlot(1);
//        System.out.println("Point: x  : " + point.getX() + ", y  : " + point.getY());
//        System.out.println("JS   : lat: " + pointlat + ", lon: " + pointlng);
//        System.out.println("Inv. : x  : " + pointx + ", y  : " + pointy);
        
        // TFE, 20200316: attempt to calculate lat / lon from within Java - not working due to non-linear stuff somewhere, wrapping, ...
//        final Pane parent = (Pane) myMapPane.getParent();
//        final Point2D altpoint = parent.screenToLocal(x, y);
//        final double altlon = mapBounds.getMaxY() - mapBounds.getHeight() * altpoint.getY() / parent.getHeight();
//        final double altlat = mapBounds.getMinX() + mapBounds.getWidth()* altpoint.getX() / parent.getWidth();
//        System.out.println("Java: lat: " + altlat + ", lon: " + altlon);
        
        return new LatLonElev(pointlat, pointlng);
    }
    private void updateContextMenu(
            final String coord,
            final ObservableValue<? extends Number> observable, final Number oldValue, final Number newValue,
            final ContextMenu contextMenu, 
            final MenuItem showCord, 
            final MenuItem showHorizon, 
            final MenuItem showSunriseSunset, 
            final MenuItem editWaypoint, 
            final MenuItem addWaypoint, 
            final MenuItem addRoute) {
        // TFE, 20200316: first time not all values are set...
        if (newValue != null && !Double.isNaN(contextMenu.getAnchorX()) && !Double.isNaN(contextMenu.getAnchorY())) {
            LatLonElev latLon;
            if ("X".equals(coord)) {
                latLon = pointToLatLong(newValue.doubleValue(), contextMenu.getAnchorY());
            } else {
                latLon = pointToLatLong(contextMenu.getAnchorX(), newValue.doubleValue());
            }
            contextMenu.getProperties().put(KnowProperties.LATLON, latLon);

            // TFE, 20200121: show height with coordinate in context menu
            final Pair<Boolean, Double> elevation = getElevationForCoordinate(latLon);
            if (elevation.getLeft()) {
                latLon.setElevation(elevation.getRight());
                showCord.setText(latLon.toString());
            } else {
                latLon.setElevation(IElevationProvider.NO_ELEVATION);
                showCord.setText("No elevation found.");
            }

            contextMenu.getProperties().put(KnowProperties.WAYPOINT, currentGPXWaypoint);

            contextMenu.getProperties().put(KnowProperties.MARKER, currentMarker);

            contextMenu.getProperties().put(KnowProperties.ROUTE, currentGPXRoute);

            // TFE, 20210116: separate add & edit waypoint
            editWaypoint.setDisable((currentGPXWaypoint == null));
            editWaypoint.setVisible(!editWaypoint.isDisable());
            
            if (currentGPXWaypoint != null) {
                addWaypoint.setText("Delete Waypoint");
            } else {
                if (currentMarker != null) {
                    addWaypoint.setText("Add Waypoint from " + currentMarker.searchItem.name());
                } else {
                    addWaypoint.setText("Add Waypoint");
                }
            }
            // TFE, 20210116: don't show for nor items
            addWaypoint.setDisable(CollectionUtils.isEmpty(myGPXLineItems));
            addWaypoint.setVisible(!addWaypoint.isDisable());

            if (currentGPXRoute != null) {
                addRoute.setText("Start autorouting");
            } else {
                addRoute.setText("Add Route");
            }
            // TFE, 20210116: don't show for nor items
            addRoute.setDisable(CollectionUtils.isEmpty(myGPXLineItems));
            addRoute.setVisible(!addRoute.isDisable());
        }
    }

    public void setCallback(final GPXEditor gpxEditor) {
        myGPXEditor = gpxEditor;
    }
    
    public void setGPXWaypoints(final List<GPXMeasurable> lineItems, final boolean doFitBounds) {
//        System.out.println("setGPXWaypoints Start: " + Instant.now());
        myGPXLineItems = lineItems;
        final int drawing = ++drawingCount;

        // TFE, 20261228: ends drawing a route as well (plan 5b)
        if (isRouteStepOpen() && isDrawingRoute && routes.containsKey(openRoute) && routes.get(openRoute).getGPXWaypoints().size() < 2) {
            // later: this might be called while the selection of the file list changes
            final ChangeListsAction step = openRouteStep;
            Platform.runLater(() -> {
                if (step == openRouteStep && isRouteStepOpen()) {
                    removeUnfinishedRoute();
                }
            });
        }

        if (isDisabled()) {
            return;
        }

        // TFE, 20261202: before forgetting the past - the routes are needed to stop editing them (plan 3b)
        if (isLoaded) {
            setVisible(false);
            clearMarkersAndTracks();
        }

        // forget the past...
        fileWaypoints.clear();
        selectedWaypoints.clear();
        trackSegments.clear();
        trackWaypoints.clear();
        routes.clear();
        routeWaypoints.clear();
        // TFE, 20261204: start and end markers as well - they kept the waypoints of everything ever shown (review plan 3b)
        markers.clear();
        if (!isLoaded) {
            System.err.println("Mama, we need task handling!");
            return;
        }
        execScript("clearSearchResults();");
        execScript("stopRouting(false);");
        // for use with Leaflet.Draw
//        execScript("clearEditable();");
        execScript("destroyPlayback();");
        setVisible(true);

        // TFE, 20191230: avoid mess up when metadata is selected - nothing  todo after clearing
        if (CollectionUtils.isEmpty(myGPXLineItems) || myGPXLineItems.get(0).isGPXMetadata()) {
            // nothing more todo...
            fitBoundsWanted = false;
            return;
        }
        
        // TFE, 20250624: make sure this is done after all the other aspects of setting up charts / viwers / maps for new waypoints.
        fitBoundsWanted = fitBoundsWanted || doFitBounds;
        Platform.runLater(() -> {
            if (drawing != drawingCount) {
                // TFE, 20261226: something else is shown by now - otherwise everything is drawn twice (plan 5)
                return;
            }
            final boolean fitBounds = fitBoundsWanted;
            fitBoundsWanted = false;
            final List<List<GPXWaypoint>> masterList = new ArrayList<>();
            final boolean alwayShowFileWaypoints = GPXEditorPreferences.ALWAYS_SHOW_FILE_WAYPOINTS.getAsType();

            // TFE, 20200206: store number of filewaypoints for later use...
            int fileWaypointCount = 0;
            // TFE, 20221105: see if we also show a complete file - in that case we include the file waypoints in the bounds
            boolean fileIsShown = false;
            for (GPXLineItem lineItem : myGPXLineItems) {
    //            System.out.println("Processing item: " + lineItem);

                // only files can have file waypointsToShow
                if (lineItem.isGPXFile()) {
                    masterList.add(lineItem.getGPXWaypoints());
                    fileWaypointCount = masterList.get(0).size();
                    fileIsShown = true;
                } else if (alwayShowFileWaypoints && fileWaypointCount == 0) {
                    // TFE, 20220904: only add file waypoints once even if multiple line items are shown
                    // TFE, 20190818: add file waypointsToShow as well, even though file isn't selected
                    masterList.add(lineItem.getGPXFile().getGPXWaypoints());
                    fileWaypointCount = masterList.get(0).size();
                }

                // TFE, 20180508: getAsString waypointsToShow from trackSegments ONLY if you're no tracksegment...
                // otherwise, we never only show points from a single tracksegment!
                // files and trackSegments can have trackSegments
                if (lineItem.isGPXFile() || lineItem.isGPXTrack()) {
                    for (GPXTrack gpxTrack : lineItem.getGPXTracks()) {
                        // add track segments individually
                        for (GPXTrackSegment gpxTrackSegment : gpxTrack.getGPXTrackSegments()) {
                            masterList.add(gpxTrackSegment.getGPXWaypoints());
                        }
                    }
                }
                // track segments can have track segments
                if (lineItem.isGPXTrackSegment()) {
                    masterList.add(lineItem.getGPXWaypoints());
                }
                // files and routes can have routes
                if (lineItem.isGPXFile() || lineItem.isGPXRoute()) {
                    for (GPXRoute gpxRoute : lineItem.getGPXRoutes()) {
                        masterList.add(gpxRoute.getGPXWaypoints());
                    }
                }
            }

            int waypointCount = 0;
            for (List<GPXWaypoint> gpxWaypoints : masterList) {
                waypointCount += gpxWaypoints.size();
            }

            // TFE, 20200206: in case we have only file waypointsToShow we need to include them in calculation of bounds - e.g. for new, empty tracksegment
            // TFE, 20221105: if we click on a file we want to see the whole thing and not only the waypoints from trackes & routes
            final double[] bounds = showWaypoints(masterList, waypointCount, alwayShowFileWaypoints && !(fileWaypointCount == waypointCount) && !fileIsShown);
            flushMarkers();

            // TFE, 20190822: setMapBounds fails for no waypointsToShow...
            if (bounds[4] > 0d && waypointCount > 0) {
    //            setView(getCenter(), getZoom());

                // use map.fitBounds to avoid calculation of center and zoom
                execScript("setMapBounds(" + bounds[0] + ", " + bounds[1] + ", " + bounds[2] + ", " + bounds[3] + ", " + fitBounds + ");");
    //            System.out.println("setMapBounds done: " + (new Date()).getTime() + ", " + bounds[0] + ", " + bounds[2] + ", " + bounds[1] + ", " + bounds[3]);
            }
    //        System.out.println("setGPXWaypoints End:  " + Instant.now());
        });
    }
    private double[] showWaypoints(final List<List<GPXWaypoint>> masterList, final int waypointCount, final boolean ignoreFileWayPointsInBounds) {
        // TFE, 20180516: ignore fileWaypointsCount in count of wwaypoints to show. Otherwise no trackSegments getAsString shown if already enough waypointsToShow...
        // file fileWaypointsCount don't count into MAX_WAYPOINTS
        //final long fileWaypointsCount = lineItem.getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXFile).size();
        //final double ratio = (GPXTrackviewer.MAX_WAYPOINTS - fileWaypointsCount) / (lineItem.getCombinedGPXWaypoints(null).size() - fileWaypointsCount);
        // TFE, 20190819: make number of waypointsToShow to show a preference
        final double ratio = 
                (Integer) GPXEditorPreferences.MAX_WAYPOINTS_TO_SHOW.getAsType() / 
                // might have no waypointsToShow at all...
                Math.max(waypointCount * 1.0, 1.0);

        // keep track of bounding box
        // http://gamedev.stackexchange.com/questions/70077/how-to-calculate-a-bounding-rectangle-of-a-polygon
        // TODO: switch to standard Bounds3D
        double[] bounds = {Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, 0d};
        
        int count = 0, i = 0;
        for (List<GPXWaypoint> gpxWaypoints : masterList) {
            final List<LatLonElev> waypointsToShow = new ArrayList<>();
            // TFE, 20261202: the waypoints of the points of the line - same order (plan 3b)
            final List<GPXWaypoint> gpxWaypointsToShow = new ArrayList<>();
            LatLonElev firstLatLong = null;
            LatLonElev lastLatLong = null;
            GPXWaypoint firstGPXWaypoint = null;
            GPXWaypoint lastGPXWaypoint = null;

            for (GPXWaypoint gpxWaypoint : gpxWaypoints) {
                final LatLonElev latLong = new LatLonElev(gpxWaypoint.getLatitude(), gpxWaypoint.getLongitude());
                // TFE, 20180818: don't count file waypointsToShow in bounds if they're only shown "additionally"
                if (!gpxWaypoint.isGPXFileWaypoint() || !ignoreFileWayPointsInBounds) {
                    bounds = extendBounds(bounds, latLong);
                }

                if (gpxWaypoint.isGPXFileWaypoint()) {
                    // we show all file waypointsToShow
                    // TFE, 20180520 - with their correct marker!
                    // and description - if any
                    final String waypoint = addMarkerAndCallback(
                            gpxWaypoint,
                            gpxWaypoint.getTooltip(),
                            MarkerManager.pngIcon(MarkerManager.getInstance().getMarkerForWaypoint(gpxWaypoint), MarkerManager.DEFAULT_ICON_SIZE),
                            0,
                            true);
                    fileWaypoints.put(waypoint, gpxWaypoint);
                    
                    bounds[4] = 1d;
                } else {
                    // we only show a subset of other waypointsToShow - up to MAX_WAYPOINTS
                    i++;    
                    if (i * ratio >= count) {
                        waypointsToShow.add(latLong);
                        gpxWaypointsToShow.add(gpxWaypoint);
                        // set counter for markers as initial marker name
                        if (gpxWaypoint.isGPXTrackWaypoint()) {
                            gpxWaypoint.setMarker(TRACKPOINT_MARKER + i);
                            trackWaypoints.put(gpxWaypoint.getMarker(), gpxWaypoint);
                        } else if (gpxWaypoint.isGPXRouteWaypoint()) {
                            gpxWaypoint.setMarker(ROUTEPOINT_MARKER + i);
                            routeWaypoints.put(gpxWaypoint.getMarker(), gpxWaypoint);
                        }
                        count++;
                    }

                    if (firstLatLong == null) {
                        firstLatLong = latLong;
                        firstGPXWaypoint = gpxWaypoint;
                    }
                    lastLatLong = latLong;
                    lastGPXWaypoint = gpxWaypoint;
                }
            }

            // only relevant for non file waypointsToShow
            if (!waypointsToShow.isEmpty()) {
                // TFE, 20180402: always add first & last point to list
                if (!waypointsToShow.contains(firstLatLong)) {
                    waypointsToShow.add(0, firstLatLong);
                    gpxWaypointsToShow.add(0, firstGPXWaypoint);
                }
                if (!waypointsToShow.contains(lastLatLong)) {
                    waypointsToShow.add(lastLatLong);
                    gpxWaypointsToShow.add(lastGPXWaypoint);
                }

                showWaypointsOnMap(waypointsToShow, gpxWaypoints, gpxWaypointsToShow);
                bounds[4] = 1d;
            }
        }
                
        return bounds;
    }
    private double[] extendBounds(final double[] bounds, final LatLonElev latLong) {
        assert bounds.length == 5;
        
        bounds[0] = Math.min(bounds[0], latLong.getLatitude());
        bounds[1] = Math.max(bounds[1], latLong.getLatitude());
        bounds[2] = Math.min(bounds[2], latLong.getLongitude());
        bounds[3] = Math.max(bounds[3], latLong.getLongitude());
        
//        System.out.println("bounds[0]: " + bounds[0] + ", bounds[1]: " + bounds[1] + ", bounds[2]: " + bounds[2] + ", bounds[3]: " + bounds[3]);

        return bounds;
    }
    private void showWaypointsOnMap(final List<LatLonElev> waypoints, final List<GPXWaypoint> gpxWaypoints, final List<GPXWaypoint> linePoints) {
        if (!waypoints.isEmpty()) {

            LatLonElev point = waypoints.get(0);
            GPXWaypoint gpxpoint = gpxWaypoints.get(0);
            
            if (GPXEditorPreferences.SHOW_TRACK_SYMBOLS.getAsType()) {
                // show start & end markers
                String marker = addMarkerAndCallback(gpxpoint, "", MarkerColor.GREEN, 1000, false);
                markers.put(marker, gpxpoint);

                point = waypoints.get(waypoints.size()-1);
                gpxpoint = gpxWaypoints.get(gpxWaypoints.size()-1);
                marker = addMarkerAndCallback(gpxpoint, "", MarkerColor.RED, 2000, false);
                markers.put(marker, gpxpoint);
            }
            
            if (gpxpoint.isGPXTrackWaypoint()) {
                // show track
                final GPXTrackSegment gpxTrackSegment = (GPXTrackSegment) gpxpoint.getParent();
                final String track = addTrack(nextId("track"), waypoints, gpxTrackSegment.getParent().getLineStyle(), gpxTrackSegment.getParent().getName());
                shownLinePoints.put(track, linePoints);
                trackSegments.put(track, gpxTrackSegment);
            } else if (gpxpoint.isGPXRouteWaypoint()) {
                final GPXRoute gpxRoute = (GPXRoute) gpxpoint.getParent();
                final String route = addTrack(nextId("track"), waypoints, gpxRoute.getLineStyle(), gpxRoute.getName());
                shownLinePoints.put(route, linePoints);
                shownRoutePositions.put(route, positionsOf(linePoints));
                execScript("makeEditable(\"" + route + "\");");
                routes.put(route, gpxRoute);
            }
        }
    }
    
    public void updateGPXWaypoints(final List<GPXWaypoint> gpxWaypoints) {
        // TFE, 20190707: after edit of a waypoint its icon and other features might have changed
        // TFE, 20210115: only a short time later things get implemented - at least for file waypoints
        
        for (GPXWaypoint gpxWaypoint : gpxWaypoints) {
            if (gpxWaypoint.isGPXFileWaypoint() && fileWaypoints.containsValue(gpxWaypoint)) {
                // redraw it
                updateGPXWaypointMarker(
                        fileWaypoints.getKey(gpxWaypoint),
                        gpxWaypoint,
                        gpxWaypoint.getTooltip(),
                        MarkerManager.pngIcon(MarkerManager.getInstance().getMarkerForWaypoint(gpxWaypoint), MarkerManager.DEFAULT_ICON_SIZE));
            } else {
                // TFE, 20261226: position might have changed - drag, smooth, match to path and their undo (plan 5)
                relocateMarkerOf(trackWaypoints, gpxWaypoint);
                relocateMarkerOf(routeWaypoints, gpxWaypoint);
                relocateMarkerOf(markers, gpxWaypoint);
            }
        }
        redrawLinesOf(gpxWaypoints);
        flushMarkers();
    }
    private void relocateMarkerOf(final BidiMap<String, GPXWaypoint> waypoints, final GPXWaypoint gpxWaypoint) {
        final String marker = waypoints.getKey(gpxWaypoint);
        if (marker != null) {
            relocateMarker(marker, gpxWaypoint, "");
        }
    }

    public void setSelectedGPXWaypoints(final List<GPXWaypoint> gpxWaypoints, final Boolean highlightIfHidden, final Boolean useLineMarker, final boolean panTo) {
        if (isDisabled()) {
            return;
        }

//        System.out.println("Map Start:    " + Instant.now());
        // TFE, 20180606: don't throw away old selected waypointsToShow - set / unset only diff to improve performance
        //clearSelectedGPXWaypoints();
        
        // hashset over arraylist for improved performance
        final Set<GPXWaypoint> waypointSet = new LinkedHashSet<>(gpxWaypoints);

        // figure out which ones to clear first -> in selectedWaypoints but not in gpxWaypoints
        final BidiMap<String, GPXWaypoint> waypointsToUnselect = new DualHashBidiMap<>();
        for (String waypoint : selectedWaypoints.keySet()) {
            final GPXWaypoint gpxWaypoint = selectedWaypoints.get(waypoint);
            if (!waypointSet.contains(gpxWaypoint)) {
                waypointsToUnselect.put(waypoint, gpxWaypoint);
            }
        }
        for (String waypoint : waypointsToUnselect.keySet()) {
            selectedWaypoints.remove(waypoint);
        }
//        System.out.println("Map Unselect: " + Instant.now() + " " + waypointsToUnselect.size() + " waypointsToShow");
        clearSomeSelectedGPXWaypoints(waypointsToUnselect);
        
        // now figure out which ones to add
        final Set<GPXWaypoint> waypointsToSelect = new LinkedHashSet<>();
        for (GPXWaypoint gpxWaypoint : gpxWaypoints) {
            if (!selectedWaypoints.containsValue(gpxWaypoint)) {
                waypointsToSelect.add(gpxWaypoint);
            }
        }

        // now add only the new ones
        // TFE, 20180606: since list is not empty anymore, we need to find biggest notShownCount
        // int notShownCount = 0;
        int notShownCount = selectedWaypoints.keySet().stream().mapToInt((value) -> {
            if (value.startsWith(NOT_SHOWN)) {
                return Integer.valueOf(value.substring(NOT_SHOWN.length()));
            } else {
                return 0;
            }
        }).max().orElse(0);
        
//        System.out.println("Map Select:   " + Instant.now() + " " + waypointsToSelect.size() + " waypointsToShow " + notShownCount + " not shown");
        for (GPXWaypoint gpxWaypoint : waypointsToSelect) {
            final LatLonElev latLong = new LatLonElev(gpxWaypoint.getLatitude(), gpxWaypoint.getLongitude());
            String waypoint;

            if (gpxWaypoint.isGPXFileWaypoint()) {
                // updated current marker instead of adding new one on top of the old
                waypoint = fileWaypoints.getKey(gpxWaypoint);
                // TFE, 20261202: GeoHelper highlights the marker (plan 3b)
                setHighlighted(waypoint, true);
            } else if (trackWaypoints.containsValue(gpxWaypoint) || routeWaypoints.containsValue(gpxWaypoint) || highlightIfHidden) {
                // only show selected waypoint if already shown
                if (!useLineMarker) {
                    waypoint = addMarkerAndCallback(
                            gpxWaypoint,
                            "",
                            SELECTED_POINT_ICON,
                            0,
                            // TFE, 20190905: make draggable for track points
                            trackWaypoints.containsValue(gpxWaypoint));
                } else {
                    // use the fancy marker
                    waypoint = addMarkerAndCallback(
                            gpxWaypoint,
                            "",
                            MarkerManager.pngIcon(MarkerManager.getInstance().getSpecialMarker(MarkerManager.SpecialMarker.TrackPointLineIcon), MarkerManager.LONG_ICON_SIZE),
                            0,
                            false);
                }
                
                // TFE, 20190905: set marker name for waypoint
                if (trackWaypoints.containsValue(gpxWaypoint)) {
                    final String oldmarker = trackWaypoints.getKey(gpxWaypoint);
                    trackWaypoints.remove(oldmarker, gpxWaypoint);
                    trackWaypoints.put(waypoint, gpxWaypoint);
                } else {
                    final String oldmarker = routeWaypoints.getKey(gpxWaypoint);
                    routeWaypoints.remove(oldmarker, gpxWaypoint);
                    routeWaypoints.put(waypoint, gpxWaypoint);
                }
            } else {
                notShownCount++;
                waypoint = NOT_SHOWN + notShownCount;
            }
            selectedWaypoints.put(waypoint, gpxWaypoint);
        }
        flushMarkers();

        // TFE, 20210213: if only one waypoint selected, panTo it
        // TFE, 20250525: don't allways do that! let the caller decide about this behaviour
        if (selectedWaypoints.size() == 1 && panTo) {
            final Map.Entry<String, GPXWaypoint> entry = selectedWaypoints.entrySet().iterator().next();
            panTo(entry.getValue().getLatitude(), entry.getValue().getLongitude());
        }
//        System.out.println("Map End:      " + Instant.now() + ", " + notShownCount + " not shown");
    }
    
    public void updateLineStyle(final GPXLineItem lineItem) {
        if ((lineItem instanceof GPXTrack) || (lineItem instanceof GPXRoute)) {
            String layer = null;
            
            final LineStyle linestyle = lineItem.getLineStyle();
            
            if (lineItem instanceof GPXTrack) {
                // update for each segment
                for (GPXTrackSegment segment : ((GPXTrack) lineItem).getGPXTrackSegments()) {
                    layer = trackSegments.getKey(segment);

                    if (layer != null) {
                        setTrackStyle(layer, linestyle);
                    }
                }
            } else {
                layer = routes.getKey((GPXRoute) lineItem);

                if (layer != null) {
                    setTrackStyle(layer, linestyle);
                }
            }
        }
    }

    // TFE, 20261202: GeoHelper changes the style of the lines (plan 3b)
    private void setTrackStyle(final String id, final LineStyle linestyle) {
        setTrackStyle(id, ColorConverter.JavaFXtoCSS(linestyle.getColor()), linestyle.getWidth(), linestyle.getOpacity(), linestyle.getLinecap().toString());
    }

    public void clearSelectedGPXWaypoints() {
        if (isDisabled()) {
            return;
        }
        
        clearSomeSelectedGPXWaypoints(selectedWaypoints);
        flushMarkers();
    }
    private void clearSomeSelectedGPXWaypoints(final BidiMap<String, GPXWaypoint> waypoints) {
        for (String waypoint : waypoints.keySet()) {
            final GPXWaypoint gpxWaypoint = waypoints.get(waypoint);
            if (gpxWaypoint.isGPXFileWaypoint()) {
                setHighlighted(waypoint, false);
            } else {
                // TFE, 20180409: only remove waypointsToShow that have actually been added
                if (!waypoint.startsWith(NOT_SHOWN)) {
                    mapMarkers.remove(waypoint);

                    // TFE, 20190905: re-set marker name for waypoint
                    if (trackWaypoints.containsValue(gpxWaypoint)) {
                        trackWaypoints.remove(waypoint, gpxWaypoint);
                        trackWaypoints.put(gpxWaypoint.getMarker(), gpxWaypoint);
                    } else {
                        routeWaypoints.remove(waypoint, gpxWaypoint);
                        routeWaypoints.put(gpxWaypoint.getMarker(), gpxWaypoint);
                    }
                }
            }
        }
        waypoints.clear();
    }
    
    protected void selectGPXWaypointsInBoundingBox(final String marker, final BoundingBox boundingBox, final Boolean addToSelection) {
        // TFE, 20200104: for list of lineitems we need to collect waypointsToShow from all of them
        final Set<GPXWaypoint> waypoints = new LinkedHashSet<>();
        for (GPXLineItem lineItem : myGPXLineItems) {
            waypoints.addAll(GPXLineItemHelper.getGPXWaypointsInBoundingBox(lineItem, boundingBox));
        }
        addGPXWaypointsToSelection(waypoints, addToSelection);
    }
    
    protected void selectGPXWaypointFromMarker(final String marker, final LatLonElev newLatLong, final Boolean addToSelection) {
        GPXWaypoint waypoint = null;
                
        if (fileWaypoints.containsKey(marker)) {
            waypoint = fileWaypoints.get(marker);
        } else if (trackWaypoints.containsKey(marker)) {
            waypoint = trackWaypoints.get(marker);
        } else if (routeWaypoints.containsKey(marker)) {
            waypoint = routeWaypoints.get(marker);
        }
        
        if (waypoint == null) {
            // not show how this happened BUT better getAsString out of here!
            return;
        }
        
        //System.out.println("waypoint: " + waypoint);
        addGPXWaypointsToSelection(Stream.of(waypoint).collect(Collectors.toSet()), addToSelection);
    }
    
    private void addGPXWaypointsToSelection(final Set<GPXWaypoint> waypoints, final Boolean addToSelection) {
        if (addToSelection) {
            waypoints.addAll(selectedWaypoints.values());
        }
        myGPXEditor.selectGPXWaypoints(waypoints.stream().collect(Collectors.toList()), false, false, false);
    }
            
    public void moveGPXWaypoint(final String marker, final LatLonElev newLatLong) {
        GPXWaypoint waypoint = null;
                
        if (fileWaypoints.containsKey(marker)) {
            waypoint = fileWaypoints.get(marker);
        } else if (trackWaypoints.containsKey(marker)) {
            waypoint = trackWaypoints.get(marker);
        } else if (routeWaypoints.containsKey(marker)) {
            waypoint = routeWaypoints.get(marker);
        }
        
        if (waypoint == null) {
            // not sure how this happened BUT better get out of here!
            return;
        }
        
        // TFE, 20261226: with undo - marker, line and start / end markers follow in updateGPXWaypoints (plan 5)
        myGPXEditor.updateWaypointLatLonElev(List.of(waypoint), 
                List.of(new LatLonElev(newLatLong.getLatitude(), newLatLong.getLongitude(), waypoint.getElevation())));
    }

    // TFE, 20261202: the shown lines with these waypoints among their points are sent again - with the new positions (plan 3b)
    // TFE, 20261226: once per line, also if all points of a track have been changed (plan 5)
    private void redrawLinesOf(final List<GPXWaypoint> gpxWaypoints) {
        final Set<GPXLineItem> changedLines = gpxWaypoints.stream().map((t) -> t.<GPXLineItem>getParent()).collect(Collectors.toSet());
        for (Map.Entry<String, GPXTrackSegment> entry : trackSegments.entrySet()) {
            if (changedLines.contains(entry.getValue())) {
                final GPXTrack gpxTrack = entry.getValue().getParent();
                final List<LatLonElev> positions = shownLinePoints.get(entry.getKey()).stream().
                        map((t) -> new LatLonElev(t.getLatitude(), t.getLongitude())).toList();
                addTrack(entry.getKey(), positions, gpxTrack.getLineStyle(), gpxTrack.getName());
            }
        }
        // only if points have really moved: a route that is drawn right now would end there
        for (Map.Entry<String, GPXRoute> entry : routes.entrySet()) {
            final String route = entry.getKey();
            final GPXRoute gpxRoute = entry.getValue();
            if (changedLines.contains(gpxRoute) && !positionsOf(shownLinePoints.get(route)).equals(shownRoutePositions.get(route))) {
                execScript("makeUneditable(\"" + route + "\");");
                addTrack(route, shownLinePoints.get(route).stream().
                        map((t) -> new LatLonElev(t.getLatitude(), t.getLongitude())).toList(), gpxRoute.getLineStyle(), gpxRoute.getName());
                shownRoutePositions.put(route, positionsOf(shownLinePoints.get(route)));
                execScript("makeEditable(\"" + route + "\");");
            }
        }
    }

    /**
     * A route has been changed on the map - can be undone. Drawing a route is one step, inserting a point and moving it
     * without releasing the mouse as well; everything else is a step of its own.
     *
     * @param event event of Leaflet.Editable or "routing:routingend"
     * @param marker id of the route
     * @param latlongs all its points now
     */
    public void updateGPXRoute(final String event, final String marker, final List<LatLonElev> latlongs) {
        final GPXRoute gpxRoute = routes.get(marker);
        if (gpxRoute == null) {
            // TFE, 20261226: gone since undo (plan 5)
            return;
        }
        
        final boolean isOpen = isRouteStepOpen() && marker.equals(openRoute);
        final boolean isDrawing = isOpen && isDrawingRoute;
        
        if (isDrawing && DRAWING_END.equals(event) && latlongs.size() < 2) {
            removeUnfinishedRoute();
            return;
        }
        
        // the line on the map might have fewer points than the route
        if (!toPositions(latlongs).equals(shownRoutePositions.get(marker))) {
            if (isDrawing || (isOpen && VERTEX_DRAGEND.equals(event))) {
                setPointsOfRoute(marker, gpxRoute, latlongs);
                openRouteStep.setAfter(FileLists.of(gpxRoute.getGPXFile()));
            } else {
                startRouteStep(marker, false, gpxRoute.getGPXFile(), () -> setPointsOfRoute(marker, gpxRoute, latlongs));
            }

            //refresh fileWaypointsCount list without refreshing map...
            myGPXEditor.refillGPXWaypointList(false);
        }
        
        if (marker.equals(openRoute) && (isDrawing ? DRAWING_END.equals(event) : !VERTEX_NEW.equals(event))) {
            openRouteStep = null;
        }
    }
    
    // any other change, undo or redo closes the step
    private boolean isRouteStepOpen() {
        return openRouteStep != null && openRouteChangeCount == DoUndoManager.getInstance().changeCountProperty().get();
    }
    
    // TFE, 20261228: drawing has ended with less than two points - as if it had never been started (plan 5b)
    private void removeUnfinishedRoute() {
        final ChangeListsAction step = openRouteStep;
        openRouteStep = null;
        if (DoUndoManager.getInstance().removeLastDoneAction(step, step.getFile().getUndoKey())) {
            step.undoAction();
        }
    }
    
    // new undo step for the change - it stays open for what belongs to it as well
    private void startRouteStep(final String route, final boolean isDrawing, final GPXFile gpxFile, final Runnable change) {
        final List<ChangeListsAction> steps = myGPXEditor.changeLists(LineItemAction.CHANGE_ROUTE, 1, List.of(gpxFile), change);
        openRouteStep = steps.isEmpty() ? null : steps.get(0);
        openRoute = route;
        isDrawingRoute = isDrawing;
        openRouteChangeCount = DoUndoManager.getInstance().changeCountProperty().get();
    }
    
    private void setPointsOfRoute(final String marker, final GPXRoute gpxRoute, final List<LatLonElev> latlongs) {
        // TFE, 20261228: all other points stay as they are, also those that aren't drawn (plan 5b)
        final Set<GPXWaypoint> oldGPXWaypoints = new HashSet<>(gpxRoute.getGPXWaypoints());
        // points that have left the route aren't of any help - it is about to be drawn again
        final List<GPXWaypoint> drawnPoints = shownLinePoints.getOrDefault(marker, List.of());
        final List<GPXWaypoint> shown = oldGPXWaypoints.containsAll(drawnPoints) ? drawnPoints : List.of();
        final List<GPXWaypoint> newGPXWaypoints = mergeRoutePoints(gpxRoute, shown, latlongs);
        final List<GPXWaypoint> changedGPXWaypoints = newGPXWaypoints.stream().filter((t) -> !oldGPXWaypoints.contains(t)).toList();
        final Set<GPXWaypoint> onLine = new HashSet<>(shown);
        onLine.addAll(changedGPXWaypoints);
        final List<GPXWaypoint> linePoints = newGPXWaypoints.stream().filter(onLine::contains).toList();

        // remove old start / end markers and selected points
        removeMarkersOfRoute(gpxRoute);
        
        gpxRoute.setGPXWaypoints(newGPXWaypoints);
        // the line has these points already
        shownLinePoints.put(marker, linePoints);
        shownRoutePositions.put(marker, positionsOf(linePoints));
        registerPointsOfRoute(linePoints);
        
        // TFE, update only after setting new waypoints...
        if (GPXEditorPreferences.AUTO_ASSIGN_HEIGHT.getAsType()) {
            // assign height
            // TFE, 20261226: part of the undo step of the route (plan 5)
            AssignElevation.getInstance().assignElevations(changedGPXWaypoints);
        }

        if (!newGPXWaypoints.isEmpty()) {
            // add new start / end markers
            GPXWaypoint gpxWaypoint = newGPXWaypoints.get(0);
            String temp = addMarkerAndCallback(gpxWaypoint, "", MarkerColor.GREEN, 1000, false);
            markers.put(temp, gpxWaypoint);

            // we have start & end point
            if (newGPXWaypoints.size() > 1) {
                gpxWaypoint = newGPXWaypoints.get(newGPXWaypoints.size()-1);
                temp = addMarkerAndCallback(gpxWaypoint, "", MarkerColor.RED, 2000, false);
                markers.put(temp, gpxWaypoint);
            }
        }
        flushMarkers();
    }
    
    /**
     * Points of a route after its line has been changed on the map. Drawn points that are still at the same position from the
     * start and from the end of the line are kept, with the points in between that aren't drawn. If as many points as before
     * are left between them they have been moved: copies of the old ones with the new position. Otherwise there are new
     * points. Points that aren't drawn are dropped next to a change, the line runs somewhere else there.
     *
     * @param route route with its points before the change - it isn't changed
     * @param shown its points that were drawn
     * @param positions positions of the line now
     * @return all points after the change
     */
    static List<GPXWaypoint> mergeRoutePoints(final GPXRoute route, final List<GPXWaypoint> shown, final List<LatLonElev> positions) {
        final List<GPXWaypoint> routePoints = route.getGPXWaypoints();
        final List<Position> before = positionsOf(shown);
        final List<Position> after = toPositions(positions);
        final int count = Math.min(before.size(), after.size());
        
        int start = 0;
        while (start < count && before.get(start).equals(after.get(start))) {
            start++;
        }
        int end = 0;
        while (end < count - start && before.get(before.size() - 1 - end).equals(after.get(after.size() - 1 - end))) {
            end++;
        }

        final List<GPXWaypoint> result = new ArrayList<>();
        if (start > 0) {
            result.addAll(routePoints.subList(0, routePoints.indexOf(shown.get(start - 1)) + 1));
        }
        final boolean isMoved = before.size() == after.size();
        for (int i = start; i < after.size() - end; i++) {
            final Position position = after.get(i);
            if (isMoved) {
                final GPXWaypoint moved = shown.get(i).cloneMe(true);
                moved.setLatitude(position.latitude());
                moved.setLongitude(position.longitude());
                result.add(moved);
            } else {
                result.add(new GPXWaypoint(route, position.latitude(), position.longitude()));
            }
        }
        if (end > 0) {
            result.addAll(routePoints.subList(routePoints.indexOf(shown.get(shown.size() - end)), routePoints.size()));
        }
        return result;
    }
    
    private static List<Position> positionsOf(final List<GPXWaypoint> gpxWaypoints) {
        return gpxWaypoints.stream().map((t) -> new Position(t.getLatitude(), t.getLongitude())).toList();
    }
    private static List<Position> toPositions(final List<LatLonElev> latlongs) {
        return latlongs.stream().map((t) -> new Position(t.getLatitude(), t.getLongitude())).toList();
    }

    // at most this number of points (but always two), evenly distributed, with the first and the last one
    private static List<GPXWaypoint> thinnedOut(final List<GPXWaypoint> gpxWaypoints, final int maxPoints) {
        final int count = Math.max(maxPoints, 2);
        if (gpxWaypoints.size() <= count) {
            return gpxWaypoints;
        }
        final List<GPXWaypoint> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            result.add(gpxWaypoints.get((int) ((long) i * (gpxWaypoints.size() - 1) / (count - 1))));
        }
        return result;
    }

    // points that can be selected on the map
    private void registerPointsOfRoute(final List<GPXWaypoint> gpxWaypoints) {
        for (GPXWaypoint gpxWaypoint : gpxWaypoints) {
            // never one of the names given in showWaypoints
            gpxWaypoint.setMarker(nextId(ROUTEPOINT_MARKER + "-"));
            routeWaypoints.put(gpxWaypoint.getMarker(), gpxWaypoint);
        }
    }

    // start and end marker, selected points - the line stays
    private void removeMarkersOfRoute(final GPXRoute gpxRoute) {
        for (BidiMap<String, GPXWaypoint> waypoints : List.of(markers, selectedWaypoints, routeWaypoints)) {
            final List<String> ids = waypoints.entrySet().stream().
                    filter((t) -> t.getValue().<GPXLineItem>getParent() == gpxRoute).map(Map.Entry::getKey).toList();
            for (String id : ids) {
                waypoints.remove(id);
                mapMarkers.remove(id);
            }
        }
    }

    /**
     * Undo and redo of changes on the map: the routes are shown as they are now and can be edited - or are gone if they
     * aren't in their file any more. Ends drawing and routing.
     *
     * @param gpxRoutes changed, added or removed routes
     */
    public void redrawGPXRoutes(final List<GPXRoute> gpxRoutes) {
        if (isDisabled() || !isLoaded) {
            return;
        }
        
        // while routing its line isn't on the map
        execScript("stopRouting(false);");
        for (GPXRoute gpxRoute : gpxRoutes) {
            final String id = routes.getKey(gpxRoute);
            if (id != null) {
                execScript("makeUneditable(\"" + id + "\");");
                removeTrack(id);
                shownTracks.remove(id);
                shownLinePoints.remove(id);
                shownRoutePositions.remove(id);
                routes.remove(id);
            }
            removeMarkersOfRoute(gpxRoute);
            if (gpxRoute == currentGPXRoute) {
                currentGPXRoute = null;
            }
            
            final List<GPXWaypoint> gpxWaypoints = new ArrayList<>(gpxRoute.getGPXWaypoints());
            if (gpxRoute.getParent() != null && !gpxWaypoints.isEmpty()) {
                // each point of the line can be dragged - too many of them would block the map
                final List<GPXWaypoint> linePoints = thinnedOut(gpxWaypoints, GPXEditorPreferences.MAX_WAYPOINTS_TO_SHOW.getAsType());
                registerPointsOfRoute(linePoints);
                showWaypointsOnMap(linePoints.stream().map((t) -> new LatLonElev(t.getLatitude(), t.getLongitude())).toList(), gpxWaypoints, linePoints);
            }
        }
        flushMarkers();
    }
    
    public void playbackItem(final GPXMeasurable item) {
        if (!item.isGPXTrack() && !item.isGPXTrackSegment()) {
            // nothing to do...
            return;
        }
        
        // get shown waypoints for all track segments of track
        final List<GPXWaypoint> shownWaypoints = new ArrayList<>();
        shownWaypoints.addAll(trackWaypoints.values().stream().filter((t) -> {
                if (item.isGPXTrack()) {
                    return item.equals(t.getGPXTracks().get(0));
                } else {
                    return item.equals(t.getGPXTrackSegments().get(0));
                }
            }).sorted((o1, o2)->o1.getDate().compareTo(o2.getDate())).collect(Collectors.toList()));
//        System.out.println("Waypoints for playback: " + shownWaypoints.size());
        
        // create cmdString input for LeafletPlayback
        final String geojson = playbackJS(shownWaypoints);
//        System.out.println("geojson: " + geojson);
        
        // call LeafletPlayback
        // TODO: how to clear once done?
        // TODO: icons not shown - file missing?

        execScript("playbackGeoJSON(" + geojson + ");\n");
    }
    
    private String playbackJS(final List<GPXWaypoint> waypoints) {
        // see L.Playback.Util.ParseGPX on the structure that needs to be setup
//        var cmdString = {
//            type: 'Feature',
//            geometry: {
//                type: 'MultiPoint',
//                coordinates: []
//            },
//            properties: {
//                trk : {},
//                time: [],
//                speed: [],
//                altitude: [],
//                bbox: []
//            }
//        };

        // create variable frame
        final StringBuilder cmdString = new StringBuilder();
        cmdString.append("{\n");
        cmdString.append("    type: 'Feature',\n");
        cmdString.append("    geometry: {\n");
        cmdString.append("        type: 'MultiPoint',\n");
        cmdString.append("        coordinates: %s\n");
        cmdString.append("    },\n");
        cmdString.append("    properties: {\n");
        cmdString.append("        trk : {},\n");
        cmdString.append("        time: %s,\n");
        cmdString.append("        speed: [],\n");
        cmdString.append("        altitude: %s,\n");
        cmdString.append("        bbox: []\n");
        cmdString.append("    }\n");
        cmdString.append("}\n");
        
        String geojson = cmdString.toString();
        
        // create js strings for coordinates, time, altitude
        final List<IGeoCoordinate> coordinates = new ArrayList<>();
        final List<String> time = new ArrayList<>();
        final List<String> altitude = new ArrayList<>();
        for (GPXWaypoint waypoint : waypoints) {
            coordinates.add(new LatLonElev(waypoint.getLatitude(), waypoint.getLongitude()));
            time.add(String.valueOf(waypoint.getDate().toInstant().toEpochMilli()));
            altitude.add(String.valueOf(waypoint.getElevation()));
        }
//        System.out.println("geojson with starttime = " + time.get(0) + ", endtime = " + time.get(time.size()-1));
        geojson = String.format(Locale.US, geojson, 
                transformToJavascriptArray(coordinates), 
                transformToJavascriptArray(time, false), 
                transformToJavascriptArray(altitude, false));

        return geojson;
    }
    
    /**
     * Adds a marker for a waypoint to the markers sent to GeoHelper with {@link #flushMarkers()}.
     *
     * @param gpxWaypoint the waypoint
     * @param pointTitle first line of the title - e.g. the tooltip of a file waypoint; may be empty
     * @param icon icon of the marker
     * @param zIndex z index offset of the marker (higher number means on top)
     * @param interactive whether the marker can be clicked and dragged
     * @return the id of the marker
     */
    private String addMarkerAndCallback(
            final GPXWaypoint gpxWaypoint, 
            final String pointTitle, 
            final MapIcon icon, 
            final int zIndex, 
            final boolean interactive) {
        // TFE, 20191125: use CircleMarker for selected waypoints
        final String id = nextId(icon instanceof CircleIcon ? "circleMarker" : "marker");

        tf.geo.map.MarkerOptions options = tf.geo.map.MarkerOptions.FIXED.withZIndexOffset(zIndex).withLabel(markerLabel(gpxWaypoint));
        if (interactive) {
            options = options.withClickable(true).withDraggable(true);

            // TFE, 20190905: a dragged track point drags the point of its line as well
            final LinePoint linePoint = linePoint(gpxWaypoint);
            if (linePoint != null) {
                options = options.withLinePoint(linePoint);
            }
        }

        mapMarkers.put(id, new MapMarker(id, new LatLon(gpxWaypoint.getLatitude(), gpxWaypoint.getLongitude()), 
                markerTitle(gpxWaypoint, pointTitle), icon, options));
        return id;
    }

    // TFE, 20180513: if waypoint has a name, add it to the pop-up
    // TFE; 20210115: show elevation as well - like in context menu
    private String markerTitle(final GPXWaypoint gpxWaypoint, final String pointTitle) {
        String markerTitle = "";
        if ((pointTitle != null) && !pointTitle.isEmpty()) {
            markerTitle = pointTitle + "\n";
        }
        final LatLonElev point = new LatLonElev(gpxWaypoint.getLatitude(), gpxWaypoint.getLongitude());
        return markerTitle + LatLonHelper.LatLongToString(point) + ", " + GPXLineItem.DOUBLE_FORMAT_2.format(gpxWaypoint.getElevation()) + " m";
    }

    // name as permanent label - if wanted
    private String markerLabel(final GPXWaypoint gpxWaypoint) {
        if (((boolean) GPXEditorPreferences.SHOW_WAYPOINT_NAMES.getAsType()) && 
                gpxWaypoint.getName() != null && !gpxWaypoint.getName().isEmpty()) {
            return gpxWaypoint.getName();
        }
        return null;
    }

    // the point of a shown line that is the waypoint - null if the waypoint isn't a point of a shown line
    private LinePoint linePoint(final GPXWaypoint gpxWaypoint) {
        for (Map.Entry<String, List<GPXWaypoint>> entry : shownLinePoints.entrySet()) {
            final List<GPXWaypoint> points = entry.getValue();
            for (int i = 0; i < points.size(); i++) {
                // same waypoint, not an equal one
                if (points.get(i) == gpxWaypoint) {
                    return new LinePoint(entry.getKey(), 0, i);
                }
            }
        }
        return null;
    }

    /**
     * Next id for a marker, track or route - e.g. "track17".
     *
     * @param prefix start of the id
     * @return the prefix with a number that wasn't used so far
     */
    private String nextId(final String prefix) {
        return prefix + idCounter++;
    }

    /**
     * Draws a line via GeoHelper - one track with one line.
     *
     * @param id id of the track
     * @param positions points of the line
     * @param linestyle colour, width, opacity and line cap
     * @param tooltip shown while the mouse is over the line - the name of the track or route
     * @return the id
     */
    private String addTrack(final String id, final List<LatLonElev> positions, final LineStyle linestyle, final String tooltip) {
        final List<LatLon> points = positions.stream().map((t) -> new LatLon(t.getLatitude(), t.getLongitude())).toList();
        showTrack(id, List.of(new TrackLine(points, ColorConverter.JavaFXtoCSS(linestyle.getColor()), linestyle.getWidth(), linestyle.getOpacity(),
                linestyle.getLinecap().toString(), tooltip)));
        shownTracks.add(id);
        return id;
    }

    // TFE, 20261202: icon, position and title of a shown marker changed - e.g. after editing a file waypoint (plan 3b)
    private void updateGPXWaypointMarker(
            final String id,
            final GPXWaypoint gpxWaypoint, 
            final String pointTitle, 
            final MapIcon icon) {
        final MapMarker marker = mapMarkers.get(id);
        if (marker == null) {
            return;
        }
        mapMarkers.put(id, new MapMarker(id, new LatLon(gpxWaypoint.getLatitude(), gpxWaypoint.getLongitude()), 
                markerTitle(gpxWaypoint, pointTitle), icon, marker.options().withLabel(markerLabel(gpxWaypoint))));
    }

    // TFE, 20261202: a shown marker follows its moved waypoint - title with the new coordinates (plan 3b)
    private void relocateMarker(final String id, final GPXWaypoint gpxWaypoint, final String pointTitle) {
        final MapMarker marker = mapMarkers.get(id);
        if (marker == null) {
            return;
        }
        mapMarkers.put(id, new MapMarker(id, new LatLon(gpxWaypoint.getLatitude(), gpxWaypoint.getLongitude()), 
                markerTitle(gpxWaypoint, pointTitle), marker.icon(), marker.options()));
    }

    // TFE, 20261202: a selected file waypoint is highlighted by GeoHelper (plan 3b)
    private void setHighlighted(final String id, final boolean highlighted) {
        mapMarkers.computeIfPresent(id, (key, marker) -> 
                new MapMarker(marker.id(), marker.position(), marker.title(), marker.icon(), marker.options().withHighlighted(highlighted)));
    }

    // TFE, 20261202: GeoHelper shows exactly the markers of mapMarkers - only the changes go to the page (plan 3b)
    private void flushMarkers() {
        showMarkers(new ArrayList<>(mapMarkers.values()));
    }

    /**
     * Remove all markers and lines shown by TrackMap from the map - other layers (e.g. a ruler measurement) stay.
     */
    private void clearMarkersAndTracks() {
        // TFE, 20261202: lines and routes are GeoHelper's tracks - editing of routes stopped first (plan 3b)
        for (String track : shownTracks) {
            execScript("makeUneditable(\"" + track + "\");");
            removeTrack(track);
        }
        shownTracks.clear();
        shownLinePoints.clear();
        shownRoutePositions.clear();

        // TFE, 20261202: markers are GeoHelper's as well (plan 3b)
        mapMarkers.clear();
        flushMarkers();
    }

    /**
     * Pans the map to the specified geographical center position - animated.
     *
     * @param latitude map latitude position
     * @param longitude map longitude position
     */
    public void panTo(final double latitude, final double longitude) {
        final String cmdString = String.format(Locale.US, "myMap.panTo([%f, %f]);", latitude, longitude);
        execScript(cmdString);
    }

    // a script of GPXEditor from its resources, e.g. "/leaflet/MapHelper.min.js"
    private void addScriptFromPath(final String scriptpath) {
        runScript(TrackMap.class, scriptpath);
    }

    // a style sheet of GPXEditor from its resources, e.g. "/leaflet/leaflet.min.css"
    private void addStyleFromPath(final String stylepath) {
        addStyle(TrackMap.class, stylepath);
    }

    // the base layers given to the map - same order as in its layer control
    private List<MapLayer> getBaselayer() {
        return myBaselayer;
    }

    public IGeoCoordinate getMapCenter() {
        return new LatLonElev(mapBounds.getCenterX(), mapBounds.getCenterY());
    }
    
    public void setChartsPaneButtonState(final MapButtonState state) {
        execScript("setChartsPaneButtonState(\"" + state.toString() + "\");");
    }
    
    public void setHeatMapButtonState(final MapButtonState state) {
        execScript("setHeatMapButtonState(\"" + state.toString() + "\");");
    }
    private void updateHeatMapPane() {
//        System.out.println("trackWaypoints: " + trackWaypoints.size());
        final List<IGeoCoordinate> trackLatLongs = trackWaypoints.values().stream().map((t) -> {
            return new LatLonElev(t.getLatitude(), t.getLongitude());
        }).collect(Collectors.toList());

        final String points = (String) execScript("getPointsForLatLngs(" + transformToJavascriptArray(trackLatLongs) + ");");
        final List<Point2D> point2Ds = new ArrayList<>();
        // parse point string back into Point2Ds
        int i = 0;
        for (String pointsstring : points.split(" - ")) {
            final String[] temp = pointsstring.split(", ");
            assert temp.length == 2;

            final Double x = Double.parseDouble(temp[0].substring(2));
            final Double y = Double.parseDouble(temp[1].substring(2));
            // only add visible points
            if (x >= 0 && y >= 0 && x <= myMapPane.getWidth() && y <= myMapPane.getHeight()) {
//                System.out.println("Point added: " + x + ", " + y + ", latlon: " + trackLatLongs.get(i));
                point2Ds.add(new Point2D(x, y));
            } else {
//                System.out.println("Point skipped: " + x + ", " + y + ", latlon: " + trackLatLongs.get(i));
            }
            i++;
        }

        HeatMapPane.getInstance().clearHeatMap();
        HeatMapPane.getInstance().addEvents(point2Ds);
    }
    
    public void initPictureIcons() {
        // set things based on current state of preference

        // clear image list in any case to have a clean slate
        mapImages.clear();
        execScript("clearPictureIcons();");
        
        setPictureIconsButtonState(GPXEditorPreferences.SHOW_IMAGES_ON_MAP.getAsType());
        if (GPXEditorPreferences.SHOW_IMAGES_ON_MAP.getAsType()) {
            // show all images for current bounding box
            getPicturesInBoundingBox();
        }
    }

    private void getPicturesInBoundingBox() {
        if (GPXEditorPreferences.SHOW_IMAGES_ON_MAP.getAsType()) {
//            System.out.println("getPicturesInBoundingBox START: " + Instant.now());
            final List<MapImage> images = ImageProvider.getInstance().getImagesInBoundingBoxDegree(mapBounds);
//            System.out.println("  images loaded: " + Instant.now());
            
            final List<MapImage> newImages = new ArrayList<>();
            for (MapImage image : images) {
                if (!mapImages.contains(image)) {
                    newImages.add(image);
                }
            }
            if (!newImages.isEmpty()) {
                mapImages.addAll(newImages);
                
//                System.out.println("  addAndShowPictureIcons: " + pictureIconsJS(newImages));
                // now build cmd string for javascript to add to pictureIconList
                execScript("addAndShowPictureIcons(" + pictureIconsJS(newImages) + ");");
//            System.out.println("  images shown: " + Instant.now());
            } else {
//                System.out.println("No new images for this bounding box");
//                execScript("showPictureIcons();");
            }
            
//            System.out.println("getPicturesInBoundingBox END: " + Instant.now());
        }
    }
    
    private String pictureIconsJS(final List<MapImage> newImages) {
        // create variable frame
        final StringBuilder cmdString = new StringBuilder();
        cmdString.append("{\n");
        cmdString.append("    coordinates: %s,\n");
        cmdString.append("    titles: %s,\n");
        cmdString.append("    ids: %s\n");
        cmdString.append("}\n");
        
        String geojson = cmdString.toString();
        
        // create js strings for coordinates, titles, ids
        final List<IGeoCoordinate> coordinates = new ArrayList<>();
        final List<String> title = new ArrayList<>();
        final List<String> id = new ArrayList<>();
        for (MapImage image : newImages) {
            coordinates.add(image.getCoordinate());
            title.add(image.getDescription());
            id.add(String.valueOf(mapImages.indexOf(image)));
        }
        geojson = String.format(Locale.US, geojson, 
                transformToJavascriptArray(coordinates),
                transformToJavascriptArray(title, true), 
                transformToJavascriptArray(id, false));

        return geojson;
    }
    
    // TFE, 20200622: store & load of preferences has been moved to MapLayerUsage
    // we only have the methods to access the leafletview
    // TFE, 20261205: by name instead of index - the layer control may be a tree with groups (plan 3c)
    public String getCurrentBaselayer() {
        final Object name = execScript("getCurrentBaselayer();");
        return getBaselayer().stream()
                .filter(layer -> layer.getName().equals(name))
                .findFirst().orElse(getBaselayer().get(0)).getKey();
    }
    /**
     * TFE, 20261129: the elevation shown in the context menu of the map (plan 2a).
     *
     * @param coordinate a coordinate
     * @return true and the elevation if one was found
     */
    public Pair<Boolean, Double> getElevationForCoordinate(final IGeoCoordinate coordinate) {
        // built for each request: the SRTM folder, interpolation and API key of the preferences of now - they may have
        // changed since the start (final review of plan 2a); a single click doesn't need the tile cache
        return new ElevationProviderBuilder(new ElevationProviderOptions(ElevationProviderOptions.LookUpMode.SRTM_FIRST)).build()
                .getElevationForCoordinate(coordinate);
    }

    /**
     * TFE, 20261129: e.g. for the UI tests - before that the map can't be asked for its layers (plan 1).
     *
     * @return true once the map page and its scripts are loaded and the layers are set
     */
    public boolean isInitialized() {
        return isInitialized;
    }
    /**
     * TFE, 20261205: by key; the layer control shows the base layer with this name (plan 3c).
     *
     * @param layerKey key of an enabled base layer - the first one if unknown
     */
    public void setCurrentBaselayer(final String layerKey) {
        if (isInitialized) {
            // name from layer key - the first one if the key isn't known (any more)
            final MapLayer mapLayer = getBaselayer().stream()
                    .filter(layer -> layer.getKey().equals(layerKey))
                    .findFirst().orElse(getBaselayer().get(0));
            execScript("setCurrentBaselayer(" + Js.string(mapLayer.getName()) + ");");
        }
    }
    public Map<String, Boolean> getOverlaysForBaselayer(final MapLayer base) {
        if (!getBaselayer().contains(base)) {
            // base layer not enabled - doesn't have overlay configuration
            return new HashMap<>();
        }
        
        // TODO: get rid of to improve performance once we can strip LayerControl.js down
        final List<String> overlayNames = new ArrayList<>();
        transformToJavaList("getKnownOverlayNames();", overlayNames, false);
        
        final List<String> overlayValues = new ArrayList<>();
        // getAsString current values as default - bootstrap for no preferences set...
        transformToJavaList("getOverlayValues(\"" + base.getName() + "\");", overlayValues, false);
//        System.out.println("getOverlayValues " + base.getName() + " gives " + overlayValues.toString());
        
        final Map<String, Boolean> result = new HashMap<>();
        for (int i = 0; i < overlayNames.size(); i++) {
            result.put(overlayNames.get(i), Boolean.valueOf(overlayValues.get(i)));
        }
        return result;
    }
    private void setOverlaysForBaselayer() {
        for (MapLayer base : getBaselayer()) {
            final Map<MapLayer, Boolean> enabledOverlays = MapLayerUsage.getInstance().getOverlayConfiguration(base);
            
            final List<String> preferenceValues = new ArrayList<>();
            for (Entry<MapLayer, Boolean> overlayEntry : enabledOverlays.entrySet()) {
                preferenceValues.add(overlayEntry.getValue().toString());
            }
            
//            System.out.println("setOverlaysForBaselayer " + base.getName() + " to " + transformToJavascriptArray(preferenceValues, false));
            execScript("setOverlayValues(\"" + base.getName() + "\", " + transformToJavascriptArray(preferenceValues, false) + ");");
        }
    }
    
    public void gotoCoordinate(final boolean asSearchResult) {
        EnterLatLon.getInstance().show(myGPXEditor.getHostServices());
        if (EnterLatLon.getInstance().wasActionButtonPressed()) {
            final LatLonElev latLon = EnterLatLon.getInstance().getLatLon();
            if (latLon != null) {
                if (asSearchResult) {
                    // mark this on the map
                    // show as search result with same icon
                    execScript("clearSearchResults();");
                    final String result = 
                            "{ \"elements\": [ { \"type\": \"node\", \"lat\": " + latLon.getLatitude() + 
                            ", \"lon\": " + latLon.getLongitude() + "} ] }";
                    execScript("showSearchResults(\"" + SearchItem.SearchResult.name() + "\", \"" + StringEscapeUtils.escapeEcmaScript(result) + "\", \"" + SearchItem.SearchResult.getResultMarker().getMarkerIcon().getIconJSName() + "\");");
                }

                // pan to it
                panTo(latLon.getLatitude(), latLon.getLongitude());
            }
        }
    }
    
    public void infoForCoordinate(final LatLonElev latlon) {
        LatLonInfoViewer.getInstance().show(myGPXEditor.getHostServices(), latlon);
    }

    // TFE, 20190901: support to store & load overlay settings per baselayer
    // TFE, 20200623: now done in MapLayerUsage

    private void transformToJavaList(final String jsScript, final List<String> result, final boolean appendTo) {
        if (!appendTo) {
            result.clear();
        }
        
        JSObject jsValue = (JSObject) execScript(jsScript);
        Object slotVal;
        for (int i = 0; i < 999; i++) {
            slotVal = jsValue.getSlot(i);
            if ("undefined".equals(slotVal.toString())) {
                break;
            }
            result.add(slotVal.toString());
        }
    }
    // https://stackoverflow.com/a/40715121
    private static String transformToJavascriptArray(final List<String> arr, final boolean quoteItems) {
        final StringBuilder sb = new StringBuilder();
        sb.append("[");

        for (String str : arr) {
            if (quoteItems) {
                // TFE, 20210821: and some other thing that wasn't covered in a test case :-)
                sb.append("\"").append(str).append("\"").append(",\n");
            } else {
                sb.append(str).append(",\n");
            }
        }

        if (sb.length() > 1) {
            sb.replace(sb.length() - 2, sb.length(), "");
        }

        sb.append("]");

        return sb.toString();
    }    
    private static String transformToJavascriptArray(final List<IGeoCoordinate> arr) {
        final StringBuilder sb = new StringBuilder();
        sb.append("[");

        for (IGeoCoordinate latlong : arr) {
            sb.append("[").append(latlong.getLatitude()).append(", ").append(latlong.getLongitude()).append("]").append(",\n");
        }
        if (sb.length() > 1) {
            sb.replace(sb.length() - 2, sb.length(), "");
        }
        sb.append("]");
        return sb.toString();
    }
    
    // callback functions for leaflet javascript

    protected void setCurrentMarker(final String options, final Double lat, final Double lng) {
        try {
            currentMarker = new CurrentMarker(new ObjectMapper().readValue(options, new TypeReference<HashMap<String,String>>(){}), new LatLonElev(lat, lng));
        } catch (IOException ex) {
            currentMarker = null;
        }
    }
    
    protected void removeCurrentMarker() {
        currentMarker = null;
    }

    protected void setCurrentWaypoint(final String waypoint, final Double lat, final Double lng) {
        currentGPXWaypoint = fileWaypoints.get(waypoint);
    }
    
    protected void removeCurrentWaypoint() {
        currentGPXWaypoint = null;
    }

    protected void setCurrentGPXRoute(final String route, final Double lat, final Double lng) {
        currentGPXRoute = routes.get(route);
    }

    protected void removeCurrentGPXRoute() {
        currentGPXRoute = null;
    }

    protected void mapViewChanged(final BoundingBox newBoundingBox) {
        mapBounds = newBoundingBox;
        HeatMapPane.getInstance().restore();
        if (HeatMapPane.getInstance().isVisible()) {
            updateHeatMapPane();
        }
        ChartsPane.getInstance().setViewLimits(mapBounds);
        
        // TFE, 20210820: look for new pictures in bounding box - and remove current popover - if visible
        hidePicturePopup(currentMapImageId);
        getPicturesInBoundingBox();
    }
    
    protected void mapViewChanging(final BoundingBox newBoundingBox) {
        HeatMapPane.getInstance().hide();
    }
    
    protected void toggleChartsPane(final Boolean visible) {
        ChartsPane.getInstance().doSetVisible(visible);
    }
    
    protected void toggleHeatMapPane(final Boolean visible) {
        if (visible) {
            updateHeatMapPane();
        } else {
            HeatMapPane.getInstance().clearHeatMap();
        }
        HeatMapPane.getInstance().setVisible(visible);
    }

    protected void setPictureIconsButtonState(final boolean state) {
        execScript("setPictureIconsButtonState(\"" + MapButtonState.fromBoolean(state).toString() + "\");");
    }

    protected void togglePictureIcons(final Boolean visible) {
        // save into preferences
        GPXEditorPreferences.SHOW_IMAGES_ON_MAP.put(visible);
        
        if (!visible) {
            hidePicturePopup(currentMapImageId);
        }
    }

    protected void showPicturePopup(final Integer id) {
        currentMapImageId = id;
        
        mapImagePopOver.setContentNode(new MapImageViewer(mapImages.get(id)));
        mapImagePopOver.setTitle(mapImages.get(id).getBasename());
        
        final Point2D mouseLocation = (new Robot()).getMousePosition();
        mapImagePopOver.setX(mouseLocation.getX());
        mapImagePopOver.setY(mouseLocation.getY());
        mapImagePopOver.show(myMapPane.getScene().getWindow());
    }

    protected void hidePicturePopup(final Integer id) {
        currentMapImageId = null;
        mapImagePopOver.hide();
    }
}
