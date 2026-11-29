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

import java.util.concurrent.TimeoutException;
import javafx.scene.Node;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.framework.junit5.Stop;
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
}
