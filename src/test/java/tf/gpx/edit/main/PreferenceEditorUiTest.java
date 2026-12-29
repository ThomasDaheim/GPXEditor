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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static java.util.Map.entry;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import javafx.scene.control.CheckBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.framework.junit5.Stop;
import tf.gpx.edit.algorithms.smoother.WaypointSmoothing;
import tf.gpx.edit.helper.GPXEditorPreferences;

/**
 * The preferences dialog saves what it shows - finding of plan 4: each "Save" swapped count and duration of the
 * stationary search, set its radius to 0 and overwrote the order of Savitzky-Golay with the window of Hampel.
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class PreferenceEditorUiTest {
    // none of them is a default and no two are equal - otherwise a swap stays unnoticed
    private static final Map<GPXEditorPreferences, Number> NUMBERS = Map.ofEntries(
            entry(GPXEditorPreferences.CLUSTER_RADIUS, 25.5),
            entry(GPXEditorPreferences.CLUSTER_COUNT, 31),
            entry(GPXEditorPreferences.CLUSTER_DURATION, 16),
            entry(GPXEditorPreferences.HAMPEL_WINDOW, 4),
            entry(GPXEditorPreferences.HAMPEL_THRESHOLD, 2.5),
            entry(GPXEditorPreferences.SAVITZKYGOLAY_ORDER, 7),
            entry(GPXEditorPreferences.DOUBLEEXP_ALPHA, 0.3),
            entry(GPXEditorPreferences.DOUBLEEXP_GAMMA, 0.6),
            entry(GPXEditorPreferences.REDUCE_EPSILON, 12.5),
            entry(GPXEditorPreferences.FIX_DISTANCE, 900.5),
            entry(GPXEditorPreferences.HEATMAP_EVENTRADIUS, 21.5),
            entry(GPXEditorPreferences.MAX_WAYPOINTS_TO_SHOW, 1234),
            entry(GPXEditorPreferences.SEARCH_RADIUS, 4321),
            entry(GPXEditorPreferences.IMAGE_SIZE, 321),
            entry(GPXEditorPreferences.BREAK_DURATION, 8),
            entry(GPXEditorPreferences.WAYPOINT_ICON_SIZE, 19),
            entry(GPXEditorPreferences.WAYPOINT_LABEL_SIZE, 11),
            entry(GPXEditorPreferences.WAYPOINT_LABEL_ANGLE, 45),
            entry(GPXEditorPreferences.WAYPOINT_THRESHOLD, 17));

    private GPXEditorManager manager;

    @Start
    public void start(final Stage stage) {
        UiTestSupport.preparePreferences();
        manager = UiTestSupport.start(stage);
    }

    @Stop
    public void stop() {
        // the unit tests use the same node and need the defaults
        GPXEditorPreferences.store().remove(GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.getKey());
        GPXEditorPreferences.store().remove(GPXEditorPreferences.WRITE_LOCUS_EXTENSIONS.getKey());
        UiTestSupport.reset(manager);
    }

    @Test
    public void saveWithoutChangesKeepsAllNumbers(final FxRobot robot) throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        final List<Executable> checks = new ArrayList<>();
        for (WaypointSmoothing.SmoothingAlgorithm algorithm : WaypointSmoothing.SmoothingAlgorithm.values()) {
            NUMBERS.forEach(GPXEditorPreferences::put);
            GPXEditorPreferences.SMOOTHING_ALGORITHM.put(algorithm.name());

            robot.interact(() -> {
                final PreferenceEditor editor = PreferenceEditor.getInstance();
                editor.initPreferences();
                editor.savePreferences();
            });

            final Stream<Executable> results = NUMBERS.entrySet().stream().map((number) -> {
                // read now - the next algorithm sets the values again
                final Number saved = number.getKey().getAsType();
                return () -> Assertions.assertEquals(number.getValue(), saved, algorithm + ": " + number.getKey());
            });
            checks.addAll(results.toList());
        }
        Assertions.assertAll(checks);
    }

    @Test
    public void extensionSettings(final FxRobot robot) throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);
        final PreferenceEditor editor = PreferenceEditor.getInstance();
        // not the defaults
        GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.put(true);
        GPXEditorPreferences.WRITE_LOCUS_EXTENSIONS.put(false);
        robot.interact(() -> {
            editor.initPreferences();
            editor.savePreferences();
        });
        Assertions.assertEquals(Boolean.TRUE, GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.getAsType());
        Assertions.assertEquals(Boolean.FALSE, GPXEditorPreferences.WRITE_LOCUS_EXTENSIONS.getAsType());

        robot.interact(() -> {
            editor.initPreferences();
            checkBox(editor, "#writeGarminExtensions").setSelected(false);
            checkBox(editor, "#writeLocusExtensions").setSelected(true);
            editor.savePreferences();
        });
        Assertions.assertEquals(Boolean.FALSE, GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.getAsType());
        Assertions.assertEquals(Boolean.TRUE, GPXEditorPreferences.WRITE_LOCUS_EXTENSIONS.getAsType());
    }

    private static CheckBox checkBox(final PreferenceEditor editor, final String id) {
        return Assertions.assertInstanceOf(CheckBox.class, editor.getGridPane().lookup(id), id);
    }
}
