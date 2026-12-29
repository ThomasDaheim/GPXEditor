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
package tf.gpx.edit.actions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tf.gpx.edit.extension.KnownExtensionAttributes;
import tf.gpx.edit.extension.KnownExtensionAttributes.KnownAttribute;
import tf.gpx.edit.extension.LineStyle;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.main.GPXEditor;
import tf.helper.doundo.IDoUndoAction;

/**
 * Undo and redo of "Line style..." (plan 5, task 4).
 */
public class TestUpdateLineStyle extends GPXEditor {
    // the first track with colour and width, the second one without any extension
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1" xmlns:gpxx="http://www.garmin.com/xmlschemas/GpxExtensions/v3">
              <trk><name>Styled</name>
                <extensions>
                  <gpxx:TrackExtension><gpxx:DisplayColor>DarkGreen</gpxx:DisplayColor></gpxx:TrackExtension>
                  <line xmlns="http://www.topografix.com/GPX/gpx_style/0/2"><width>3.0</width></line>
                </extensions>
                <trkseg><trkpt lat="47.000" lon="11.000"/><trkpt lat="47.001" lon="11.000"/></trkseg>
              </trk>
              <trk><name>Plain</name>
                <trkseg><trkpt lat="47.000" lon="11.000"/><trkpt lat="47.001" lon="11.000"/></trkseg>
              </trk>
            </gpx>
            """;

    @TempDir
    Path folder;

    public TestUpdateLineStyle() {
        super(false);
    }

    @BeforeEach
    public void writeGarmin() {
        GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.put(true);
    }

    @AfterEach
    public void removeSetting() {
        GPXEditorPreferences.store().remove(GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.getKey());
    }

    private GPXFile load() throws IOException {
        final Path gpx = folder.resolve("style.gpx");
        Files.writeString(gpx, GPX);
        return new GPXFile(gpx.toFile());
    }

    // content of the saved file without the time of saving
    private String saved(final GPXFile file) throws IOException {
        final Path gpx = folder.resolve("saved.gpx");
        Assertions.assertTrue(file.writeToFile(gpx.toFile()));
        return Files.readString(gpx).replaceAll("<time>[^<]*</time>", "");
    }

    private static LineStyle blueStyle(final GPXTrack track) {
        final LineStyle style = new LineStyle(track.getLineStyle());
        style.setColor(Color.BLUE);
        style.setWidth(5.0);
        style.setOpacity(0.5);
        style.setLinecap(LineStyle.Linecap.Square);
        return style;
    }

    private static void assertStyle(final GPXTrack track, final Color color, final double width, final double opacity, final LineStyle.Linecap linecap) {
        Assertions.assertEquals(color, track.getLineStyle().getColor());
        Assertions.assertEquals(width, track.getLineStyle().getWidth());
        Assertions.assertEquals(opacity, track.getLineStyle().getOpacity());
        Assertions.assertEquals(linecap, track.getLineStyle().getLinecap());
    }

    private static void assertBlue(final GPXTrack track) {
        assertStyle(track, Color.BLUE, 5.0, 0.5, LineStyle.Linecap.Square);
    }

    @Test
    public void undoRestoresStyleAndFile() throws IOException {
        final GPXFile file = load();
        final GPXTrack track = file.getGPXTracks().get(0);
        assertStyle(track, Color.DARKGREEN, 3.0, 1.0, LineStyle.Linecap.Round);
        final String before = saved(file);

        final IDoUndoAction action = new UpdateLineStyleAction(this, List.of(track), blueStyle(track));
        Assertions.assertEquals("Update line style for 1 measurables", action.getDescription());
        Assertions.assertTrue(action.doAction());
        assertBlue(track);
        Assertions.assertNotEquals(before, saved(file));
        file.resetHasUnsavedChanges();

        Assertions.assertTrue(action.undoAction());
        assertStyle(track, Color.DARKGREEN, 3.0, 1.0, LineStyle.Linecap.Round);
        Assertions.assertTrue(file.hasUnsavedChanges());
        Assertions.assertEquals(before, saved(file));
    }

    @Test
    public void undoLeavesNoTraces() throws IOException {
        final GPXFile file = load();
        final GPXTrack track = file.getGPXTracks().get(1);
        final IDoUndoAction action = new UpdateLineStyleAction(this, List.of(track), blueStyle(track));
        action.doAction();
        Assertions.assertTrue(afterPlain(file).contains("<extensions>"));

        action.undoAction();
        Assertions.assertFalse(afterPlain(file).contains("extensions"), "extensions of the track");
        assertStyle(track, LineStyle.DEFAULT_TRACK_COLOR, LineStyle.DEFAULT_WIDTH, LineStyle.DEFAULT_OPACITY, LineStyle.DEFAULT_LINECAP);
    }
    private String afterPlain(final GPXFile file) throws IOException {
        final String content = saved(file);
        return content.substring(content.indexOf("<name>Plain</name>"));
    }

    @Test
    public void undoRedoTwice() throws IOException {
        final GPXFile file = load();
        final GPXTrack styled = file.getGPXTracks().get(0);
        final GPXTrack plain = file.getGPXTracks().get(1);
        final IDoUndoAction action = new UpdateLineStyleAction(this, List.of(styled, plain), blueStyle(styled));
        action.doAction();
        for (int i = 0; i < 2; i++) {
            Assertions.assertTrue(action.undoAction());
            assertStyle(styled, Color.DARKGREEN, 3.0, 1.0, LineStyle.Linecap.Round);
            assertStyle(plain, LineStyle.DEFAULT_TRACK_COLOR, LineStyle.DEFAULT_WIDTH, LineStyle.DEFAULT_OPACITY, LineStyle.DEFAULT_LINECAP);

            Assertions.assertTrue(action.doAction());
            assertBlue(styled);
            assertBlue(plain);
        }
    }

    // "Convert" gives the new item the same extension data - undo of both steps brings the old item back
    @Test
    public void itemWithSameExtensionDataStaysUnchanged() throws IOException {
        final GPXFile file = load();
        final GPXTrack original = file.getGPXTracks().get(0);
        final GPXTrack converted = file.getGPXTracks().get(1);
        final String before = saved(file);
        converted.getExtension().setExtensionData(original.getExtension().getExtensionData());
        converted.getLineStyle().reset();
        final IDoUndoAction action = new UpdateLineStyleAction(this, List.of(converted), blueStyle(converted));
        action.doAction();
        assertBlue(converted);
        original.getLineStyle().reset();
        assertStyle(original, Color.DARKGREEN, 3.0, 1.0, LineStyle.Linecap.Round);

        action.undoAction();
        assertStyle(converted, Color.DARKGREEN, 3.0, 1.0, LineStyle.Linecap.Round);
        converted.getExtension().setExtensionData(null);
        original.getLineStyle().reset();
        Assertions.assertEquals(before, saved(file));
    }

    @Test
    public void laterChangeOfDialogStyleIsIgnored() throws IOException {
        final GPXTrack track = load().getGPXTracks().get(0);
        final LineStyle style = blueStyle(track);
        final IDoUndoAction action = new UpdateLineStyleAction(this, List.of(track), style);
        action.doAction();
        style.setColor(Color.YELLOW);

        action.undoAction();
        action.doAction();
        assertBlue(track);
    }

    // two tracks of locus map with exact colors
    private GPXFile loadLocus() throws IOException {
        final String track = """
                  <trk><name>%s</name>
                    <extensions><line xmlns="http://www.topografix.com/GPX/gpx_style/0/2"><color>%s</color><opacity>0.70</opacity><width>6.0</width>
                      <extensions><locus:lsColorBase>#B3%s</locus:lsColorBase><locus:lsWidth>6.0</locus:lsWidth><locus:lsUnits>PIXELS</locus:lsUnits></extensions>
                    </line><locus:activity>cycling</locus:activity></extensions>
                    <trkseg><trkpt lat="47.000" lon="11.000"/><trkpt lat="47.001" lon="11.000"/></trkseg>
                  </trk>
                """;
        final Path gpx = folder.resolve("locus.gpx");
        Files.writeString(gpx, """
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1" xmlns:locus="https://www.locusmap.app">
                """ + track.formatted("First", "483D8B", "483D8B") + track.formatted("Second", "0000FF", "0000FF") + "</gpx>");
        final GPXFile file = new GPXFile(gpx.toFile());
        return file;
    }

    private static String value(final GPXTrack track, final KnownAttribute attribute) {
        return KnownExtensionAttributes.getValueForAttribute(track.getExtension(), attribute);
    }

    @Test
    public void undoRestoresLocusValues() throws IOException {
        final GPXFile file = loadLocus();
        final GPXTrack track = file.getGPXTracks().get(0);
        final String before = saved(file);

        final IDoUndoAction action = new UpdateLineStyleAction(this, List.of(track), blueStyle(track));
        for (int i = 0; i < 2; i++) {
            Assertions.assertTrue(action.doAction());
            Assertions.assertEquals("0000FF", value(track, KnownAttribute.color));
            Assertions.assertEquals("#800000FF", value(track, KnownAttribute.lsColorBase));
            Assertions.assertEquals("5.0", value(track, KnownAttribute.lsWidth));
            Assertions.assertEquals("cycling", value(track, KnownAttribute.activity));

            Assertions.assertTrue(action.undoAction());
            Assertions.assertEquals("#B3483D8B", value(track, KnownAttribute.lsColorBase));
            Assertions.assertEquals(before, saved(file));
        }
    }

    @Test
    public void exactColorPerTrack() throws IOException {
        final GPXFile file = loadLocus();
        final GPXTrack first = file.getGPXTracks().get(0);
        final GPXTrack second = file.getGPXTracks().get(1);
        final LineStyle style = new LineStyle(first.getLineStyle());
        Assertions.assertEquals(Color.web("#483D8B"), style.getColor());
        // what the dialog does if only garmin colors can be chosen
        style.setColor(Color.DARKMAGENTA);
        style.setWidth(4.0);

        final IDoUndoAction action = new UpdateLineStyleAction(this, List.of(first, second), style);
        Assertions.assertTrue(action.doAction());
        Assertions.assertEquals("483D8B", value(first, KnownAttribute.color));
        Assertions.assertEquals("#B3483D8B", value(first, KnownAttribute.lsColorBase));
        Assertions.assertEquals("8B008B", value(second, KnownAttribute.color));
        Assertions.assertEquals("#B38B008B", value(second, KnownAttribute.lsColorBase));
        Assertions.assertEquals("4.0", value(second, KnownAttribute.lsWidth));
    }
}
