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
import me.himanshusoni.gpxparser.modal.Extension;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tf.gpx.edit.extension.GarminColor;
import tf.gpx.edit.extension.KnownExtensionAttributes;
import tf.gpx.edit.extension.LineStyle;

/**
 *
 * @author thomas
 */
public class TestLineStyle {
    @TempDir
    Path folder;

    // finding of plan 4: the width was always written in pixels, but read in the unit of the file
    @Test
    public void widthSurvivesSaveInUnitOfFile() throws IOException {
        final String content = Files.readString(Path.of("src/test/resources/testxmnls.gpx"));
        for (String unit : List.of("PIXELS", "MILLIMETERS")) {
            final Path gpx = folder.resolve(unit + ".gpx");
            Files.writeString(gpx, content.replace("<locus:lsUnits>PIXELS<", "<locus:lsUnits>" + unit + "<"));
            final GPXFile gpxfile = new GPXFile(gpx.toFile());
            gpxfile.getGPXTracks().get(0).getLineStyle().setWidth(5.0);
            Assertions.assertTrue(gpxfile.writeToFile(gpx.toFile()));

            final GPXTrack saved = new GPXFile(gpx.toFile()).getGPXTracks().get(0);
            Assertions.assertEquals(5.0, saved.getLineStyle().getWidth(), 0.01, unit);
            if ("PIXELS".equals(unit)) {
                Assertions.assertEquals("5.0", KnownExtensionAttributes.getValueForAttribute(saved.getExtension(), KnownExtensionAttributes.KnownAttribute.width));
            }
        }
    }

    // review of plan 4: "Delete attribute(s)" removes the unit from the file - the width is in pixels again
    @Test
    public void widthInPixelsAfterDeletingExtensions() throws IOException {
        final Path gpx = folder.resolve("deleted.gpx");
        Files.writeString(gpx, Files.readString(Path.of("src/test/resources/testxmnls.gpx")).replace("<locus:lsUnits>PIXELS<", "<locus:lsUnits>MILLIMETERS<"));
        final GPXFile gpxfile = new GPXFile(gpx.toFile());
        final GPXTrack track = gpxfile.getGPXTracks().get(0);
        // the unit is known from drawing the track
        track.getLineStyle().getWidth();

        // what UpdateLineItemInformationAction does
        track.getExtension().setExtensionData(null);
        track.getLineStyle().reset();
        track.getLineStyle().setWidth(5.0);
        Assertions.assertTrue(gpxfile.writeToFile(gpx.toFile()));

        Assertions.assertEquals(5.0, new GPXFile(gpx.toFile()).getGPXTracks().get(0).getLineStyle().getWidth(), 0.01);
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
        
        LineStyle style = new LineStyle(extension, KnownExtensionAttributes.KnownAttribute.color, LineStyle.defaultColor(GPXLineItem.GPXLineItemType.GPXTrack));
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
