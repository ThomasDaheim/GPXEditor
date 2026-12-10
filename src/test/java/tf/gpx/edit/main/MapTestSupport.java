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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javafx.scene.control.TreeTableView;
import javafx.scene.web.WebView;
import org.junit.jupiter.api.Assertions;
import org.testfx.api.FxRobot;
import org.testfx.util.WaitForAsyncUtils;
import tf.geo.map.Js;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.viewer.TrackMap;

/**
 * Helpers for the UI tests of the map (plan 3a, plan 3b): scripts in the map page, counting layers, loading and showing
 * a generated GPX file.
 */
final class MapTestSupport {
    private MapTestSupport() {
    }

    /**
     * @return the WebView of the map
     */
    static WebView webView() {
        return TrackMap.getInstance().getWebView();
    }

    /**
     * Runs on the JavaFX thread and waits for the result - not to be called on the JavaFX thread.
     *
     * @param <T> type of the result
     * @param call what to run
     * @return its result
     */
    static <T> T fx(final Callable<T> call) {
        try {
            return WaitForAsyncUtils.asyncFx(call).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException ex) {
            throw new AssertionError(ex);
        }
    }

    /**
     * @param script JavaScript for the page of the map
     * @return its result
     */
    static Object js(final String script) {
        return fx(() -> webView().getEngine().executeScript(script));
    }

    /**
     * @param script JavaScript for the page of the map with a number as result
     * @return the number as int
     */
    static int jsInt(final String script) {
        return ((Number) js(script)).intValue();
    }

    /**
     * @param script JavaScript for the page of the map
     * @return its result as string
     */
    static String jsString(final String script) {
        return String.valueOf(js(script));
    }

    /**
     * @param maps "baseMaps" or "overlayMaps"
     * @param name name of the layer
     * @return JavaScript expression: the input of the layer in the layer control - flat list or tree (plan 3c)
     */
    static String layerInput(final String maps, final String name) {
        return "Array.from(document.querySelectorAll('.leaflet-control-layers input')).filter(function(i) {"
                + " return i.layerId === L.Util.stamp(" + maps + "[" + Js.string(name) + "]); })[0]";
    }

    /**
     * @return names of the groups and layers in the tree of the layer control, in their order (plan 3c)
     */
    static List<String> treeNames() {
        return List.of(jsString("Array.from(document.querySelectorAll('.leaflet-control-layers .leaflet-layerstree-header-name'))"
                + ".map(function(e) { return e.textContent; }).filter(function(t) { return t.length > 0; }).join('\\n')").split("\n"));
    }

    /**
     * @param group name of a group in the tree of the layer control
     * @return true if its layers are shown (plan 3c)
     */
    static boolean groupOpen(final String group) {
        return Boolean.TRUE.equals(js("(function() { var n = Array.from(document.querySelectorAll('.leaflet-layerstree-header-name'))"
                + ".filter(function(e) { return e.textContent === " + Js.string(group) + "; })[0];"
                + " return !n.closest('.leaflet-layerstree-header').nextElementSibling.classList.contains('leaflet-layerstree-hide'); })()"));
    }

    /**
     * Opens or closes a group of the tree as the user does: a click on its header (plan 3d).
     *
     * @param group name of a group in the tree of the layer control
     */
    static void toggleGroup(final String group) {
        js("Array.from(document.querySelectorAll('.leaflet-layerstree-header-name'))"
                + ".filter(function(e) { return e.textContent === " + Js.string(group) + "; })[0]"
                + ".closest('.leaflet-layerstree-header').click();");
    }

    /**
     * @param condition JavaScript condition on a layer "l" of the map
     * @return number of layers of the map that fulfill it
     */
    static int countLayers(final String condition) {
        return jsInt("(function() { var n = 0; myMap.eachLayer(function(l) { if (" + condition + ") { n++; } }); return n; })()");
    }

    /**
     * @return number of lines on the map - without polygons
     */
    static int polylines() {
        return countLayers("l instanceof L.Polyline && !(l instanceof L.Polygon)");
    }

    /**
     * Writes a GPX file and opens it in GPXEditor.
     *
     * @param robot robot of TestFX
     * @param controller controller of the main window
     * @param folder where to write the file
     * @param name file name
     * @param content GPX content
     * @return the loaded file
     * @throws IOException if the file can't be written
     */
    static GPXFile loadGpx(final FxRobot robot, final GPXEditor controller, final Path folder, final String name, final String content)
            throws IOException {
        final Path gpx = folder.resolve(name);
        Files.writeString(gpx, content);
        robot.interact(() -> controller.parseAndAddFiles(List.of(gpx.toFile())));
        WaitForAsyncUtils.waitForFxEvents();
        final TreeTableView<GPXMeasurable> fileList = robot.lookup("#gpxFileListXML").query();
        return (GPXFile) fileList.getRoot().getChildren().get(fileList.getRoot().getChildren().size() - 1).getValue();
    }

    /**
     * Shows an item on the map as GPXEditor does when it is selected.
     *
     * @param robot robot of TestFX
     * @param controller controller of the main window
     * @param item item to show
     */
    static void show(final FxRobot robot, final GPXEditor controller, final GPXMeasurable item) {
        robot.interact(() -> controller.showGPXWaypoints(new ArrayList<>(List.of(item)), true, true));
        // TrackMap draws in a runLater
        WaitForAsyncUtils.waitForFxEvents();
        WaitForAsyncUtils.waitForFxEvents();
    }

    /**
     * @param what what is waited for - for the failure message
     * @param condition condition to wait for, at most 10 seconds
     */
    static void waitFor(final String what, final Callable<Boolean> condition) {
        try {
            WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, condition);
        } catch (TimeoutException ex) {
            Assertions.fail("timeout waiting for " + what);
        }
    }
}
