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
import java.util.concurrent.TimeoutException;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.paint.Color;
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
import tf.gpx.edit.extension.KnownExtensionAttributes;
import tf.gpx.edit.extension.LineStyle;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXTrack;
import static tf.gpx.edit.main.MapTestSupport.jsString;
import static tf.gpx.edit.main.MapTestSupport.loadGpx;
import static tf.gpx.edit.main.MapTestSupport.polylines;
import static tf.gpx.edit.main.MapTestSupport.waitFor;
import tf.gpx.edit.values.EditLineStyle;
import tf.helper.javafx.ColorConverter;

/**
 * "Line style..." can be undone, list and map show the old style again (plan 5, task 4).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class LineStyleUndoUiTest {
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><name>NAME</name><trkseg>
                <trkpt lat="47.000" lon="11.000"/>
                <trkpt lat="47.001" lon="11.000"/>
              </trkseg></trk>
            </gpx>
            """;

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

    // "color width" of the only line on the map
    private static String shownStyle() {
        return jsString("(function() { var r; myMap.eachLayer(function(l) { if (l instanceof L.Polyline && !(l instanceof L.Polygon)) { r = l; } });"
                + " return r.options.color + ' ' + r.options.weight; })()");
    }

    // what the dialog does: changes a copy of the style of the first item
    private static void changeStyle(final FxRobot robot, final GPXEditor controller, final GPXTrack track) {
        robot.interact(() -> {
            final LineStyle style = new LineStyle(track.getLineStyle());
            style.setColor(Color.BLUE);
            style.setWidth(7.0);
            controller.updateLineStyle(style);
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    public void undoRestoresLineOnMap(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = loadGpx(robot, controller, folder, "style.gpx", GPX);
        final GPXTrack track = file.getGPXTracks().get(0);
        UndoTestSupport.select(robot, track);
        waitFor("line on the map", () -> polylines() == 1);
        final String before = shownStyle();
        Assertions.assertEquals(ColorConverter.JavaFXtoCSS(Color.RED) + " 2", before);

        changeStyle(robot, controller, track);
        Assertions.assertEquals(ColorConverter.JavaFXtoCSS(Color.BLUE) + " 7", shownStyle());

        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(before, shownStyle());
        Assertions.assertEquals(Color.RED, track.getLineStyle().getColor());

        UndoTestSupport.redo(robot, controller);
        Assertions.assertEquals(ColorConverter.JavaFXtoCSS(Color.BLUE) + " 7", shownStyle());
    }

    // review of plan 6: the slider ended at 10, saving any other value cut the width - for locus map as well
    @Test
    public void dialogKeepsWideLines(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXTrack track = loadGpx(robot, controller, folder, "wide.gpx", GPX).getGPXTracks().get(0);
        robot.interact(() -> track.getLineStyle().setWidth(12.0));
        UndoTestSupport.select(robot, track);

        final EditLineStyle dialog = EditLineStyle.getInstance();
        Platform.runLater(() -> dialog.editLineStyle(track.getLineStyle()));
        waitFor("dialog", dialog::isShowing);
        robot.interact(() -> robot.from(dialog.getScene().getRoot()).lookup((Node t) -> t instanceof Button button && "Save LineStyle".equals(button.getText())).
                queryButton().fire());
        waitFor("dialog closed", () -> !dialog.isShowing());
        Assertions.assertEquals(12.0, track.getLineStyle().getWidth());
        Assertions.assertEquals("12.0", KnownExtensionAttributes.getValueForAttribute(track.getExtension(), KnownExtensionAttributes.KnownAttribute.lsWidth));
    }

    @Test
    public void oneStepPerFile(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXTrack first = loadGpx(robot, controller, folder, "a.gpx", GPX).getGPXTracks().get(0);
        final GPXTrack second = loadGpx(robot, controller, folder, "b.gpx", GPX).getGPXTracks().get(0);
        UndoTestSupport.select(robot, first, second);
        changeStyle(robot, controller, first);
        Assertions.assertEquals(Color.BLUE, second.getLineStyle().getColor());

        UndoTestSupport.select(robot, second);
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(Color.BLUE, first.getLineStyle().getColor());
        Assertions.assertEquals(Color.RED, second.getLineStyle().getColor());

        UndoTestSupport.select(robot, first);
        UndoTestSupport.undo(robot, controller);
        Assertions.assertEquals(Color.RED, first.getLineStyle().getColor());
    }
}