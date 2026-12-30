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

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javafx.scene.control.TreeTableView;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.testfx.util.WaitForAsyncUtils;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.helper.PreferencesTestSupport;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.viewer.TrackMap;

/**
 * Helpers for the UI tests of GPXEditor - same approach as GeoTagger, see plan 1
 * (docs/superpowers/plans/2026-11-29-plan-1-fundament.md).
 */
final class UiTestSupport {
    // preferences node of the tests - set by the Gradle test tasks in build.gradle
    private static final String TEST_NODE = "tf/gpx/edit/test";
    // GPXEditor started by the first UI test of this JVM - see start()
    private static GPXEditorManager running;

    static {
        // uiTest without screen: test JVMs running at the same time need their own preferences - set before
        // GPXEditorPreferences reads the node
        if (Boolean.getBoolean("gpxeditor.preferences.perWorker") && TEST_NODE.equals(System.getProperty("gpxeditor.preferences"))) {
            System.setProperty("gpxeditor.preferences", TEST_NODE + "/worker" + System.getProperty("org.gradle.test.worker", "0"));
        }
    }

    private UiTestSupport() {
    }

    /**
     * Fresh preferences for each test - in the test node set by the Gradle test tasks, never the real one.
     *
     * @throws org.opentest4j.TestAbortedException if the test node isn't set - the test is skipped then
     */
    static void preparePreferences() {
        // started without the Gradle test tasks (e.g. another IDE runner) clear() would wipe the real settings - checks
        // the node the store is bound to, not the property (final review of plan 1)
        PreferencesTestSupport.assumeTestNode();
        GPXEditorPreferences.store().clear();
        // otherwise every start asks a public IP service where we are
        GPXEditorPreferences.PAN_TO_CURRENTLOCATION_ON_START.put(false);
    }

    /**
     * Starts GPXEditor in the stage of TestFX - must be called on the JavaFX thread, e.g. from {@code @Start}.
     * GPXEditor is started only once per test JVM and shown again for the following tests: its singletons (e.g.
     * TrackMap) can't be initialized a second time - a second start reloads the map page without its scripts.
     *
     * @param stage stage provided by TestFX - the same one for all tests of a JVM
     * @return the started application - call {@link #reset(GPXEditorManager)} in {@code @Stop}
     */
    static GPXEditorManager start(final Stage stage) {
        // TestFX reuses the stage for all tests - a dialog left open by the previous test would be modal for this stage
        for (Window window : List.copyOf(Window.getWindows())) {
            if (window != stage && window instanceof Stage dialog) {
                dialog.close();
            }
        }
        if (running == null) {
            running = new GPXEditorManager();
            running.start(stage);
        } else {
            // TestFX hides the stage after each test - the scene of GPXEditor is still in it
            stage.show();
        }
        // the robot clicks screen positions - the window must stay in front while the test runs
        stage.setAlwaysOnTop(true);
        return running;
    }

    /**
     * @return controller of the GPXEditor already started in this JVM, null if there is none - for tests that replace it as callback
     */
    static GPXEditor runningController() {
        return running != null ? running.getController() : null;
    }

    /**
     * Leaves the started GPXEditor as the next test expects it: no files loaded - call it in {@code @Stop}.
     *
     * @param manager the started application
     */
    static void reset(final GPXEditorManager manager) {
        if (manager != null && manager.getController() != null) {
            // a changed file would ask "save changes?" in a dialog - nothing of a test is saved (deferred minor of plan 1)
            for (Window window : List.copyOf(Window.getWindows())) {
                if (window.getScene() != null && window.getScene().lookup("#gpxFileListXML") instanceof TreeTableView<?> fileList
                        && fileList.getRoot() != null) {
                    fileList.getRoot().getChildren().forEach((item) -> {
                        if (item.getValue() instanceof GPXLineItem lineItem) {
                            lineItem.resetHasUnsavedChanges();
                        }
                    });
                }
            }
            manager.getController().closeAllFiles();
        }
    }

    /**
     * Waits until the main window of GPXEditor is shown and its map is loaded - the controller is created in a runLater
     * of start(), the map loads in its WebView afterwards.
     *
     * @param manager the started application
     * @return the controller of the main window
     * @throws TimeoutException if the window or the map isn't ready within 30 seconds each
     */
    static GPXEditor waitUntilStarted(final GPXEditorManager manager) throws TimeoutException {
        WaitForAsyncUtils.waitFor(30, TimeUnit.SECONDS, () -> manager.getController() != null);
        // the tests work with the loaded map - closing before it is loaded keeps the stored layers since plan 3a (K8)
        WaitForAsyncUtils.waitFor(30, TimeUnit.SECONDS, () -> TrackMap.getInstance().isInitialized());
        WaitForAsyncUtils.waitForFxEvents();
        return manager.getController();
    }
}
