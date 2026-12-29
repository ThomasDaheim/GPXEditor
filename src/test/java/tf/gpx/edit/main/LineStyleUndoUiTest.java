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
import java.util.function.Consumer;
import java.util.function.Predicate;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Slider;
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
import tf.gpx.edit.extension.GarminColor;
import tf.gpx.edit.extension.KnownExtensionAttributes;
import tf.gpx.edit.extension.LineStyle;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXTrack;
import static tf.gpx.edit.main.MapTestSupport.jsString;
import static tf.gpx.edit.main.MapTestSupport.loadGpx;
import static tf.gpx.edit.main.MapTestSupport.polylines;
import static tf.gpx.edit.main.MapTestSupport.waitFor;
import tf.gpx.edit.values.EditLineStyle;
import tf.helper.general.ObjectsHelper;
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
        GPXEditorPreferences.store().remove(GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.getKey());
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

    // opens the dialog for the track, changes something in it and saves
    private static void saveDialog(final FxRobot robot, final GPXTrack track, final Consumer<EditLineStyle> changes) throws TimeoutException {
        UndoTestSupport.select(robot, track);
        final EditLineStyle dialog = EditLineStyle.getInstance();
        Platform.runLater(() -> dialog.editLineStyle(track.getLineStyle()));
        waitFor("dialog", dialog::isShowing);
        try {
            robot.interact(() -> changes.accept(dialog));
        } finally {
            robot.interact(() -> find(dialog, Button.class, (button) -> "Save LineStyle".equals(button.getText())).fire());
            waitFor("dialog closed", () -> !dialog.isShowing());
        }
    }

    private static <T extends Node> T find(final EditLineStyle dialog, final Class<T> type, final Predicate<T> filter) {
        return dialog.getScene().getRoot().lookupAll("*").stream().filter(type::isInstance).map(type::cast).filter(filter).findFirst().orElseThrow();
    }

    private static ColorPicker colorPicker(final EditLineStyle dialog) {
        return find(dialog, ColorPicker.class, (picker) -> true);
    }

    // the other list is the one of the line caps
    private static ComboBox<?> garminColors(final EditLineStyle dialog) {
        return ObjectsHelper.uncheckedCast(find(dialog, ComboBox.class, (list) -> list.getItems().size() == GarminColor.values().length));
    }

    private static Slider opacitySlider(final EditLineStyle dialog) {
        return find(dialog, Slider.class, (slider) -> slider.getMax() == 1.0);
    }

    private static void assertShown(final Node node, final boolean isShown) {
        Assertions.assertEquals(isShown, node.isVisible(), "visible " + node);
        Assertions.assertEquals(isShown, node.isManaged(), "managed " + node);
    }

    // what the color picker does after the user has chosen a color
    private static void choose(final ColorPicker picker, final Color color) {
        picker.setValue(color);
        picker.fireEvent(new ActionEvent());
    }

    private GPXTrack loadTrack(final FxRobot robot, final GPXEditor controller, final String extensions) throws TimeoutException, IOException {
        return loadGpx(robot, controller, folder, "dialog.gpx", GPX.replace("</name>", "</name>" + extensions)).getGPXTracks().get(0);
    }

    // review of plan 6: the slider ended at 10, saving any other value cut the width - for locus map as well
    @Test
    public void dialogKeepsWideLines(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXTrack track = loadTrack(robot, controller, "");
        robot.interact(() -> track.getLineStyle().setWidth(12.0));

        saveDialog(robot, track, (dialog) -> { });
        Assertions.assertEquals(12.0, track.getLineStyle().getWidth());
        Assertions.assertEquals("12.0", KnownExtensionAttributes.getValueForAttribute(track.getExtension(), KnownExtensionAttributes.KnownAttribute.lsWidth));
    }

    @Test
    public void dialogOffersAnyColor(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXTrack track = loadTrack(robot, controller, "");
        saveDialog(robot, track, (dialog) -> {
            assertShown(colorPicker(dialog), true);
            assertShown(garminColors(dialog), false);
            Assertions.assertEquals(Color.RED, colorPicker(dialog).getValue());
            // the visible ones of garmin
            Assertions.assertEquals(16, colorPicker(dialog).getCustomColors().size());
            Assertions.assertFalse(colorPicker(dialog).getCustomColors().contains(Color.TRANSPARENT));

            choose(colorPicker(dialog), Color.web("#FF8000"));
        });
        Assertions.assertEquals(Color.web("#FF8000"), track.getLineStyle().getColor());
        Assertions.assertEquals(1.0, track.getLineStyle().getOpacity());
        waitFor("line on the map", () -> polylines() == 1);
        Assertions.assertEquals("#FF8000 2", shownStyle());
    }

    @Test
    public void dialogKeepsExactColor(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXTrack track = loadTrack(robot, controller, "<extensions><line xmlns=\"http://www.topografix.com/GPX/gpx_style/0/2\"><color>483D8B</color></line></extensions>");
        saveDialog(robot, track, (dialog) -> find(dialog, Slider.class, (slider) -> slider.getMax() == 10.0).setValue(5.0));
        Assertions.assertEquals(Color.web("#483D8B"), track.getLineStyle().getColor());
        Assertions.assertEquals(5.0, track.getLineStyle().getWidth());
    }

    // "Custom Color" of the color picker has an own slider for it
    @Test
    public void dialogTakesOpacityOfColor(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXTrack track = loadTrack(robot, controller, "");
        saveDialog(robot, track, (dialog) -> {
            choose(colorPicker(dialog), Color.web("#FF8000", 0.5));
            Assertions.assertEquals(0.5, opacitySlider(dialog).getValue());
            Assertions.assertEquals(Color.web("#FF8000"), colorPicker(dialog).getValue());
        });
        Assertions.assertEquals(Color.web("#FF8000"), track.getLineStyle().getColor());
        Assertions.assertEquals(0.5, track.getLineStyle().getOpacity());
    }

    // review of plan 6b: "Custom Color" closed with esc leaves the color in the picker without any event
    @Test
    public void dialogNeverSavesTransparent(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXTrack track = loadTrack(robot, controller, "");
        saveDialog(robot, track, (dialog) -> colorPicker(dialog).setValue(Color.TRANSPARENT));
        Assertions.assertEquals(Color.BLACK, track.getLineStyle().getColor());
        Assertions.assertEquals("#FF000000", KnownExtensionAttributes.getValueForAttribute(track.getExtension(), KnownExtensionAttributes.KnownAttribute.lsColorBase));
    }

    // only garmin has such a color: saving without changes must not make the track visible
    @Test
    public void dialogOfTransparentTrack(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXTrack track = loadTrack(robot, controller, "<extensions><gpxx:TrackExtension xmlns:gpxx=\"http://www.garmin.com/xmlschemas/GpxExtensions/v3\">"
                + "<gpxx:DisplayColor>Transparent</gpxx:DisplayColor></gpxx:TrackExtension></extensions>");
        Assertions.assertEquals(Color.TRANSPARENT, track.getLineStyle().getColor());
        saveDialog(robot, track, (dialog) -> {
            Assertions.assertEquals(Color.BLACK, colorPicker(dialog).getValue());
            Assertions.assertEquals(0.0, opacitySlider(dialog).getValue());
        });
        Assertions.assertEquals(Color.BLACK, track.getLineStyle().getColor());
        Assertions.assertEquals(0.0, track.getLineStyle().getOpacity());
        Assertions.assertEquals("#00000000", KnownExtensionAttributes.getValueForAttribute(track.getExtension(), KnownExtensionAttributes.KnownAttribute.lsColorBase));
    }

    @Test
    public void dialogIsRestrictedWithGarmin(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXTrack track = loadTrack(robot, controller, "");
        GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.put(true);
        saveDialog(robot, track, (dialog) -> {
            assertShown(colorPicker(dialog), false);
            assertShown(garminColors(dialog), true);
            garminColors(dialog).getSelectionModel().select(GarminColor.Magenta.ordinal());
        });
        Assertions.assertEquals(Color.MAGENTA, track.getLineStyle().getColor());
        Assertions.assertEquals("Magenta", KnownExtensionAttributes.getValueForAttribute(track.getExtension(), KnownExtensionAttributes.KnownAttribute.DisplayColor_Track));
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