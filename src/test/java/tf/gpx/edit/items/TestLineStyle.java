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
package tf.gpx.edit.items;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import me.himanshusoni.gpxparser.modal.Extension;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tf.gpx.edit.extension.GarminColor;
import tf.gpx.edit.extension.KnownExtensionAttributes;
import tf.gpx.edit.extension.KnownExtensionAttributes.KnownAttribute;
import tf.gpx.edit.extension.LineStyle;

/**
 *
 * @author thomas
 */
public class TestLineStyle {
    @TempDir
    Path folder;

    private static final String LINE = "<line xmlns=\"http://www.topografix.com/GPX/gpx_style/0/2\">";
    private static final String LOCUS_STYLE = LINE + "<color>0000FF</color><opacity>0.70</opacity><width>6.0</width>"
            + "<extensions><locus:lsColorBase>#B30000FF</locus:lsColorBase><locus:lsWidth>6.0</locus:lsWidth><locus:lsUnits>PIXELS</locus:lsUnits></extensions></line>";

    // file with one track and one route that both have these extensions
    private GPXFile load(final String extensions) throws IOException {
        final Path gpx = folder.resolve("style.gpx");
        final String node = extensions.isEmpty() ? "" : "<extensions>" + extensions + "</extensions>";
        Files.writeString(gpx, """
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1" xmlns:gpxx="http://www.garmin.com/xmlschemas/GpxExtensions/v3" xmlns:locus="https://www.locusmap.app">
                  <rte><name>Route</name>%s<rtept lat="47.000" lon="11.000"/><rtept lat="47.001" lon="11.000"/></rte>
                  <trk><name>Track</name>%s
                    <trkseg><trkpt lat="47.000" lon="11.000"/><trkpt lat="47.001" lon="11.000"/></trkseg>
                  </trk>
                </gpx>
                """.formatted(node, node));
        return new GPXFile(gpx.toFile());
    }

    private GPXFile reload(final GPXFile file) {
        final Path gpx = folder.resolve("saved.gpx");
        Assertions.assertTrue(file.writeToFile(gpx.toFile()));
        return new GPXFile(gpx.toFile());
    }

    private static void setRed(final LineStyle style) {
        style.setColor(GarminColor.Red);
        style.setWidth(3.0);
        style.setOpacity(0.5);
        style.setLinecap(LineStyle.Linecap.Square);
    }

    private static String value(final GPXMeasurable item, final KnownAttribute attribute) {
        return KnownExtensionAttributes.getValueForAttribute(item.getExtension(), attribute);
    }

    // values of line, then those of locus map
    private static void assertValues(final GPXMeasurable item, final String color, final String opacity, final String width, final String locusColor) {
        Assertions.assertEquals(
                List.of(color, opacity, width, locusColor, width, "PIXELS"),
                Stream.of(KnownAttribute.color, KnownAttribute.opacity, KnownAttribute.width, KnownAttribute.lsColorBase, KnownAttribute.lsWidth, KnownAttribute.lsUnits).
                        map((attribute) -> String.valueOf(value(item, attribute))).toList());
    }

    @Test
    public void allValuesOfNewStyle() throws IOException {
        final GPXFile file = load("");
        setRed(file.getGPXTracks().get(0).getLineStyle());
        setRed(file.getGPXRoutes().get(0).getLineStyle());

        final GPXFile saved = reload(file);
        assertValues(saved.getGPXTracks().get(0), "FF0000", "0.5", "3.0", "#80FF0000");
        Assertions.assertEquals("Red", value(saved.getGPXTracks().get(0), KnownAttribute.DisplayColor_Track));
        Assertions.assertEquals("square", value(saved.getGPXTracks().get(0), KnownAttribute.linecap));
        assertValues(saved.getGPXRoutes().get(0), "FF0000", "0.5", "3.0", "#80FF0000");
        Assertions.assertEquals("Red", value(saved.getGPXRoutes().get(0), KnownAttribute.DisplayColor_Route));
    }

    @Test
    public void styleOfLocusTrack() throws IOException {
        final GPXFile file = load(LOCUS_STYLE);
        assertValues(reload(file).getGPXTracks().get(0), "0000FF", "0.70", "6.0", "#B30000FF");

        setRed(file.getGPXTracks().get(0).getLineStyle());
        assertValues(reload(file).getGPXTracks().get(0), "FF0000", "0.5", "3.0", "#80FF0000");
    }

    @Test
    public void exactColorStays() {
        final GPXFile file = new GPXFile(new File("src/test/resources/testxmnls.gpx"));
        final GPXTrack track = file.getGPXTracks().get(0);
        // the nearest garmin color is the one the dialog shows
        track.getLineStyle().setColor(GarminColor.DarkMagenta);
        track.getLineStyle().setWidth(4.0);
        assertValues(reload(file).getGPXTracks().get(0), "483D8B", "0.59", "4.0", "#96483D8B");

        track.getLineStyle().setOpacity(1.0);
        assertValues(reload(file).getGPXTracks().get(0), "483D8B", "1.0", "4.0", "#FF483D8B");

        track.getLineStyle().setColor(GarminColor.Red);
        assertValues(reload(file).getGPXTracks().get(0), "FF0000", "1.0", "4.0", "#FFFF0000");
    }

    // that is how the color was saved before plan 6
    @Test
    public void differentGarminColorIsRepaired() throws IOException {
        final GPXFile file = load(LOCUS_STYLE + "<gpxx:TrackExtension><gpxx:DisplayColor>Magenta</gpxx:DisplayColor></gpxx:TrackExtension>");
        final LineStyle style = file.getGPXTracks().get(0).getLineStyle();
        Assertions.assertEquals(GarminColor.Magenta, style.getColor());
        style.setColor(style.getColor());
        style.setWidth(6.0);
        assertValues(reload(file).getGPXTracks().get(0), "FF00FF", "0.70", "6.0", "#B3FF00FF");
    }

    @Test
    public void unreadableColorIsReplaced() throws IOException {
        for (String color : List.of("red", "", "F00", "GGGGGG")) {
            final GPXFile file = load(LINE + "<color>" + color + "</color></line>"
                    + "<gpxx:TrackExtension><gpxx:DisplayColor>Cyan</gpxx:DisplayColor></gpxx:TrackExtension>");
            final GPXTrack track = file.getGPXTracks().get(0);
            // only the opacity: the color of the track is the garmin color
            track.getLineStyle().setOpacity(0.5);
            Assertions.assertEquals("#8000FFFF", value(track, KnownAttribute.lsColorBase), color);

            track.getLineStyle().setColor(GarminColor.Blue);
            Assertions.assertEquals("0000FF", value(reload(file).getGPXTracks().get(0), KnownAttribute.color), color);
            Assertions.assertEquals("#800000FF", value(reload(file).getGPXTracks().get(0), KnownAttribute.lsColorBase), color);
        }
    }

    @Test
    public void transparentHasNoColor() throws IOException {
        final GPXFile file = load(LOCUS_STYLE);
        final LineStyle style = file.getGPXTracks().get(0).getLineStyle();
        style.setColor(GarminColor.Transparent);
        style.setOpacity(0.5);

        final GPXTrack saved = reload(file).getGPXTracks().get(0);
        assertValues(saved, "000000", "0.5", "6.0", "#00000000");
        Assertions.assertEquals(GarminColor.Transparent, saved.getLineStyle().getColor());
    }

    // widths are pixels everywhere: the same number after any number of saves, even without the values of locus map
    @Test
    public void widthStaysTheSameNumber() throws IOException {
        GPXFile file = load(LOCUS_STYLE);
        for (int i = 0; i < 3; i++) {
            final LineStyle style = file.getGPXTracks().get(0).getLineStyle();
            style.setWidth(style.getWidth());
            style.setColor(GarminColor.Blue);
            file = reload(file);
            assertValues(file.getGPXTracks().get(0), "0000FF", "0.70", "6.0", "#B30000FF");

            if (i == 1) {
                // what other programs might do
                final Path gpx = folder.resolve("saved.gpx");
                final String content = Files.readString(gpx);
                Files.writeString(gpx, content.replaceAll("(?s)(<width>6.0</width>[^<]*)<extensions>.*?</extensions>", "$1"));
                file = new GPXFile(gpx.toFile());
                Assertions.assertNull(value(file.getGPXTracks().get(0), KnownAttribute.lsWidth));
            }
        }
    }

    // review of plan 4: "Delete attribute(s)" removes all extensions
    @Test
    public void widthAfterDeletingExtensions() throws IOException {
        final GPXFile file = load(LOCUS_STYLE);
        final GPXTrack track = file.getGPXTracks().get(0);
        // known from drawing the track
        Assertions.assertEquals(6.0, track.getLineStyle().getWidth());

        // what UpdateLineItemInformationAction does
        track.getExtension().setExtensionData(null);
        track.getLineStyle().reset();
        Assertions.assertEquals(LineStyle.DEFAULT_WIDTH, track.getLineStyle().getWidth());
        track.getLineStyle().setWidth(5.0);

        Assertions.assertEquals(5.0, reload(file).getGPXTracks().get(0).getLineStyle().getWidth());
    }

    // finding of plan 5: the copy changed by the dialog wrote into the extension of the track before "Save LineStyle" was undoable
    @Test
    public void copyIsIndependentOfItem() {
        final GPXTrack track = new GPXFile(new File("src/test/resources/test2.gpx")).getGPXTracks().get(0);
        final LineStyle copy = new LineStyle(track.getLineStyle());
        Assertions.assertEquals(GarminColor.Cyan, copy.getColor());

        copy.setColor(GarminColor.Blue);
        copy.setWidth(7.0);

        Assertions.assertEquals(GarminColor.Blue, copy.getColor());
        Assertions.assertEquals(7.0, copy.getWidth());
        track.getLineStyle().reset();
        testIsDefaultExceptColor(track.getLineStyle(), GarminColor.Cyan);
    }

    @Test
    public void testDEFAULT_LINESTYLE() {
          testIsDefaultExceptColor(LineStyle.DEFAULT_LINESTYLE, LineStyle.DEFAULT_COLOR);
    }
    
    @Test
    public void testIsDifferentFromDefault() {
        final Extension extension = new Extension();
        
        LineStyle style = new LineStyle(extension, KnownExtensionAttributes.KnownAttribute.DisplayColor_Track, LineStyle.defaultColor(GPXLineItem.GPXLineItemType.GPXTrack));
        Assertions.assertFalse(LineStyle.isDifferentFromDefault(style, LineStyle.defaultColor(GPXLineItem.GPXLineItemType.GPXTrack)));
        Assertions.assertTrue(LineStyle.isDifferentFromDefault(style, GarminColor.Transparent));

        style.setColor(GarminColor.Transparent);
        Assertions.assertTrue(LineStyle.isDifferentFromDefault(style, LineStyle.defaultColor(GPXLineItem.GPXLineItemType.GPXTrack)));
        Assertions.assertFalse(LineStyle.isDifferentFromDefault(style, GarminColor.Transparent));
    }
    
    @Test
    public void testFileWithoutGarminColor() {
        final GPXFile gpxfile = new GPXFile(new File("src/test/resources/test1.gpx"));
        
        final GPXTrack gpxTrack = gpxfile.getGPXTracks().get(0);
        final LineStyle lineStyle = gpxTrack.getLineStyle();
        final Extension extension = gpxTrack.getExtension();
        
        // only track default changed initially
        testIsDefaultExceptColor(lineStyle, GarminColor.Red);
        
        gpxTrack.getLineStyle().setColor(GarminColor.Blue);
        // setter works :-)
        Assertions.assertEquals(lineStyle.getColor(), GarminColor.Blue);
        
        // we now have a gpx extension
        final String nodeValue = KnownExtensionAttributes.getValueForAttribute(extension, KnownExtensionAttributes.KnownAttribute.DisplayColor_Track);
        Assertions.assertEquals(nodeValue, GarminColor.Blue.name());
    }
    
    @Test
    public void testFileWithGarminColor() {
        final GPXFile gpxfile = new GPXFile(new File("src/test/resources/test2.gpx"));
        
        final GPXTrack gpxTrack = gpxfile.getGPXTracks().get(0);
        final LineStyle lineStyle = gpxTrack.getLineStyle();
        final Extension extension = gpxTrack.getExtension();
        
        // we now have a gpx extension
        testIsDefaultExceptColor(lineStyle, GarminColor.Cyan);
    }
    
    @Test
    public void testFileWithLineColor() {
        final GPXFile gpxfile = new GPXFile(new File("src/test/resources/testxmnls.gpx"));
        
        final GPXTrack gpxTrack = gpxfile.getGPXTracks().get(0);
        final LineStyle lineStyle = gpxTrack.getLineStyle();
        final Extension extension = gpxTrack.getExtension();
        
        // check directly on the extension before calling lineStyle.getColor() - that adds a garmin segment by default...
        
        // no garmin color extensions
        String nodeValue = KnownExtensionAttributes.getValueForAttribute(extension, KnownExtensionAttributes.KnownAttribute.DisplayColor_Track);
        Assertions.assertNull(nodeValue);
        
        // line extension values
        nodeValue = KnownExtensionAttributes.getValueForAttribute(extension, KnownExtensionAttributes.KnownAttribute.color);
        Assertions.assertEquals(nodeValue, "483D8B");

        nodeValue = KnownExtensionAttributes.getValueForAttribute(extension, KnownExtensionAttributes.KnownAttribute.opacity);
        Assertions.assertEquals(nodeValue, "0.59");

        nodeValue = KnownExtensionAttributes.getValueForAttribute(extension, KnownExtensionAttributes.KnownAttribute.width);
        Assertions.assertEquals(nodeValue, "6.0");
        
        // get as garmin color
        final GarminColor color = lineStyle.getColor();
        Assertions.assertEquals(color, GarminColor.DarkMagenta);

        nodeValue = KnownExtensionAttributes.getValueForAttribute(extension, KnownExtensionAttributes.KnownAttribute.DisplayColor_Track);
        Assertions.assertEquals(nodeValue, GarminColor.DarkMagenta.name());
    }
    
    private void testIsDefaultExceptColor(final LineStyle lineStyle, final GarminColor color) {
        Assertions.assertEquals(lineStyle.getColor(), color);
        Assertions.assertEquals(lineStyle.getOpacity(), LineStyle.DEFAULT_OPACITY);
        Assertions.assertEquals(lineStyle.getWidth(), LineStyle.DEFAULT_WIDTH);
        Assertions.assertEquals(lineStyle.getPattern(), LineStyle.DEFAULT_PATTERN);
        Assertions.assertEquals(lineStyle.getLinecap(), LineStyle.DEFAULT_LINECAP);
        Assertions.assertEquals(lineStyle.getDashes(), LineStyle.DEFAULT_DASHES);
    }
}
