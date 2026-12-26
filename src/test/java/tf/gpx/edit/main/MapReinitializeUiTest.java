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
package tf.gpx.edit.main;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;
import javafx.scene.Node;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.framework.junit5.Stop;
import org.testfx.util.WaitForAsyncUtils;
import tf.geo.map.Js;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.leafletmap.MapLayer;
import tf.gpx.edit.leafletmap.MapLayerUsage;
import tf.gpx.edit.viewer.TrackMap;
import tf.gpx.edit.viewer.charts.ChartsPane;

/**
 * Preferences -&gt; Import initializes the main window again - the map has to be loaded again with all its scripts
 * (user finding 29.11.2026 after plan 1: the map was empty and closing GPXEditor failed with a NullPointerException).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class MapReinitializeUiTest {
    private GPXEditorManager manager;

    @TempDir
    Path folder;

    @Start
    public void start(final Stage stage) {
        UiTestSupport.preparePreferences();
        manager = UiTestSupport.start(stage);
    }

    @Stop
    public void stop() {
        UiTestSupport.reset(manager);
    }

    @Test
    public void mapWorksAfterInitializeAgain(final FxRobot robot) throws TimeoutException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);

        // what PreferenceEditor.importPreferences does after the import
        robot.interact(() -> controller.initialize(null, null));
        UiTestSupport.waitUntilStarted(manager);

        // stop() asks the map page for its layers - without its scripts this failed with a NullPointerException
        Assertions.assertDoesNotThrow(() -> robot.interact(() -> controller.stop()));
        // the panes on top of the map are added only once
        final Node chartsPane = ChartsPane.getInstance();
        Assertions.assertEquals(1, chartsPane.getParent().getChildrenUnmodifiable().stream().filter(chartsPane::equals).count());
        Assertions.assertTrue(TrackMap.getInstance().isInitialized());
    }

    /**
     * The new page knows the PNG icons again: file waypoints shown after Preferences -&gt; Import have their symbols
     * (plan 3b - the flag "already loaded" of the icons stayed set for the new page before).
     */
    @Test
    public void iconsAfterNewPage(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "icons.gpx", """
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
                  <wpt lat="47.005" lon="10.995"><name>W1</name></wpt>
                  <wpt lat="47.015" lon="11.03"><name>W2</name></wpt>
                </gpx>
                """);
        MapTestSupport.show(robot, controller, file);

        robot.interact(() -> controller.initialize(null, null));
        UiTestSupport.waitUntilStarted(manager);
        MapTestSupport.show(robot, controller, file);

        MapTestSupport.waitFor("file waypoints on the new page", () -> "2".equals(MapTestSupport.jsString(
                "Object.keys(geoMarkers).filter(function(id) { var m = geoMarker(id); return m._icon && m._icon.src"
                + " && m._icon.src.indexOf('data:image/png') === 0; }).length")));
    }

    // what PreferenceEditor does after the import: a new main window with a new map page from the stored preferences
    private static void newPage(final FxRobot robot, final GPXEditor controller, final GPXEditorManager manager) throws TimeoutException {
        robot.interact(() -> controller.initialize(null, null));
        UiTestSupport.waitUntilStarted(manager);
    }

    /**
     * The new page has the tree with the groups again and starts on the stored base layer, its group open (plan 3c).
     */
    @Test
    public void treeAfterNewPage(final FxRobot robot) throws TimeoutException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final List<MapLayer> bases = MapLayerUsage.getInstance().getEnabledSortedBaselayer();
        final MapLayer other = bases.stream()
                .filter(layer -> !layer.getGroup().isEmpty() && !layer.getGroup().equals(bases.get(0).getGroup()))
                .findFirst().orElseThrow();
        final String before = GPXEditorPreferences.INITIAL_BASELAYER.getAsType();
        try {
            GPXEditorPreferences.INITIAL_BASELAYER.put(other.getKey());
            newPage(robot, controller, manager);

            Assertions.assertEquals(other.getKey(), MapTestSupport.fx(() -> TrackMap.getInstance().getCurrentBaselayer()));
            Assertions.assertTrue(MapTestSupport.groupOpen(other.getGroup()), other.getGroup() + " open");
            final List<String> names = MapTestSupport.treeNames();
            for (MapLayer layer : bases) {
                Assertions.assertTrue(names.contains(layer.getGroup()), layer.getGroup() + " in " + names);
            }
        } finally {
            GPXEditorPreferences.INITIAL_BASELAYER.put(before);
            newPage(robot, controller, manager);
        }
    }

    /**
     * A name with "&amp;": a tree sends the index as name and the label is HTML - the overlays of this base layer are
     * stored and come back with it (plan 3c, LayerControl.js finds the layer by object). Was "Hike &amp; Bike Map" -
     * gone with its dead service (plan 3d): a standard layer gets such a name for the test.
     */
    @Test
    public void ampersandLayerKeepsOverlays(final FxRobot robot) throws TimeoutException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final MapLayer hikeBike = MapLayer.ES_TOPOIGN;
        final String name = hikeBike.getName();
        final boolean wasEnabled = hikeBike.isEnabled();
        try {
            robot.interact(() -> {
                hikeBike.setName("Hike & Bike Map");
                hikeBike.setEnabled(true);
                MapLayerUsage.getInstance().savePreferences(GPXEditorPreferences.store());
            });
            newPage(robot, controller, manager);

            final List<MapLayer> overlays = MapLayerUsage.getInstance().getEnabledSortedOverlays();
            final String overlay = overlays.get(0).getName();
            final MapLayer other = MapLayerUsage.getInstance().getEnabledSortedBaselayer().stream()
                    .filter(layer -> !layer.equals(hikeBike)).findFirst().orElseThrow();

            setBaselayer(hikeBike);
            MapTestSupport.js(MapTestSupport.layerInput("overlayMaps", overlay) + ".click();");
            Assertions.assertEquals(Boolean.TRUE, overlayShown(overlay), "overlay switched on");
            setBaselayer(other);
            Assertions.assertEquals(Boolean.FALSE, overlayShown(overlay), "not stored for the other base layer");
            setBaselayer(hikeBike);
            Assertions.assertEquals(Boolean.TRUE, overlayShown(overlay), "back with Hike & Bike Map");
            Assertions.assertEquals(Boolean.TRUE, MapTestSupport.fx(() -> TrackMap.getInstance().getOverlaysForBaselayer(hikeBike).get(overlay)));

            MapTestSupport.js(MapTestSupport.layerInput("overlayMaps", overlay) + ".click();");
            setBaselayer(other);
        } finally {
            robot.interact(() -> {
                hikeBike.setName(name);
                hikeBike.setEnabled(wasEnabled);
                MapLayerUsage.getInstance().savePreferences(GPXEditorPreferences.store());
            });
            newPage(robot, controller, manager);
        }
    }

    /**
     * After the import a selection is shown once and a key works once - each new main window added its handlers to the
     * ones of the window before (found with plan 5).
     */
    @Test
    public void handlersWorkOnceAfterNewPage(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        newPage(robot, controller, manager);
        final GPXFile file = loadTrack(robot, controller);
        UndoTestSupport.select(robot, file.getGPXTracks().get(0));
        MapTestSupport.waitFor("track on the map", () -> MapTestSupport.polylines() > 0);
        Assertions.assertEquals(1, MapTestSupport.polylines());

        press(robot, KeyCode.C);
        press(robot, KeyCode.V);
        Assertions.assertEquals(2, file.getGPXTracks().size(), "ctrl+v");
        press(robot, KeyCode.V);
        Assertions.assertEquals(3, file.getGPXTracks().size(), "ctrl+v");
        press(robot, KeyCode.Z);
        Assertions.assertEquals(2, file.getGPXTracks().size(), "ctrl+z");
        press(robot, KeyCode.Y);
        Assertions.assertEquals(3, file.getGPXTracks().size(), "ctrl+y");
    }

    /**
     * Shown twice before the map has drawn it: on the map once (found with plan 5).
     */
    @Test
    public void shownTwiceIsDrawnOnce(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadTrack(robot, controller);
        robot.interact(() -> {
            controller.showGPXWaypoints(new ArrayList<>(List.of(file)), true, true);
            controller.showGPXWaypoints(new ArrayList<>(List.of(file)), true, false);
        });
        WaitForAsyncUtils.waitForFxEvents();
        MapTestSupport.waitFor("track on the map", () -> MapTestSupport.polylines() > 0);
        Assertions.assertEquals(1, MapTestSupport.polylines());
    }

    private GPXFile loadTrack(final FxRobot robot, final GPXEditor controller) throws IOException {
        return MapTestSupport.loadGpx(robot, controller, folder, "keys.gpx", """
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
                  <trk><name>T</name><trkseg><trkpt lat="47.0" lon="11.0"/><trkpt lat="47.1" lon="11.0"/><trkpt lat="47.2" lon="11.0"/></trkseg></trk>
                </gpx>
                """);
    }

    // ctrl + key in the list of files - GPXEditor copies instead of moving only while ctrl itself is pressed
    private static void press(final FxRobot robot, final KeyCode key) {
        robot.interact(() -> {
            fire(robot, KeyEvent.KEY_PRESSED, KeyCode.CONTROL);
            fire(robot, KeyEvent.KEY_PRESSED, key);
            fire(robot, KeyEvent.KEY_RELEASED, KeyCode.CONTROL);
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void fire(final FxRobot robot, final EventType<KeyEvent> type, final KeyCode key) {
        Event.fireEvent(UndoTestSupport.fileList(robot), new KeyEvent(type, "", "", key, false, true, false, false));
    }

    /**
     * Groups the user opened or closed are stored and the new page shows them so - also the group of the shown base
     * layer stays closed if it was closed (plan 3d).
     */
    @Test
    public void expandedGroupsStoredAndRestored(final FxRobot robot) throws TimeoutException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final MapLayer shown = MapLayerUsage.getInstance().getEnabledSortedBaselayer().get(0);
        final String baseGroup = shown.getGroup();
        Assertions.assertTrue(MapTestSupport.groupOpen(baseGroup), "nothing stored: group of the base layer open");
        Assertions.assertFalse(MapTestSupport.groupOpen("Satellite"));
        try {
            MapTestSupport.toggleGroup("Satellite");
            MapTestSupport.toggleGroup(baseGroup);
            robot.interact(() -> MapLayerUsage.getInstance().savePreferences(GPXEditorPreferences.store()));
            Assertions.assertEquals("[ Satellite ]", GPXEditorPreferences.MAP_EXPANDED_GROUPS.getAsString());

            newPage(robot, controller, manager);
            Assertions.assertEquals(shown.getKey(), MapTestSupport.fx(() -> TrackMap.getInstance().getCurrentBaselayer()));
            Assertions.assertTrue(MapTestSupport.groupOpen("Satellite"), "Satellite open");
            Assertions.assertFalse(MapTestSupport.groupOpen(baseGroup), baseGroup + " closed as stored");
        } finally {
            GPXEditorPreferences.MAP_EXPANDED_GROUPS.put("");
            newPage(robot, controller, manager);
        }
    }

    private static void setBaselayer(final MapLayer layer) {
        MapTestSupport.fx(() -> {
            TrackMap.getInstance().setCurrentBaselayer(layer.getKey());
            return null;
        });
    }

    private static Object overlayShown(final String overlay) {
        return MapTestSupport.js("myMap.hasLayer(overlayMaps[" + Js.string(overlay) + "])");
    }
}
