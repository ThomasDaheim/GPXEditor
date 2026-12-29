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
package tf.gpx.edit.extension;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import me.himanshusoni.gpxparser.modal.Extension;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;
import tf.gpx.edit.extension.KnownExtensionAttributes.KnownAttribute;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXTrack;

/**
 * Reading and writing of the locus attributes - most of them are extensions of the extension "line".
 *
 * @author thomas
 */
public class TestLocusExtensions {
    private static final String LINE = "<line xmlns=\"http://www.topografix.com/GPX/gpx_style/0/2\">";

    @TempDir
    Path folder;

    // file with one track that has these extensions
    private GPXFile load(final String extensions) throws IOException {
        final Path gpx = folder.resolve("locus.gpx");
        Files.writeString(gpx, """
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1" xmlns:gpxx="http://www.garmin.com/xmlschemas/GpxExtensions/v3">
                  <trk><name>Track</name>%s
                    <trkseg><trkpt lat="47.000" lon="11.000"/><trkpt lat="47.001" lon="11.000"/></trkseg>
                  </trk>
                </gpx>
                """.formatted(extensions));
        return new GPXFile(gpx.toFile());
    }

    private Path save(final GPXFile file) {
        final Path gpx = folder.resolve("saved.gpx");
        Assertions.assertTrue(file.writeToFile(gpx.toFile()));
        return gpx;
    }

    private GPXFile reload(final GPXFile file) {
        return new GPXFile(save(file).toFile());
    }

    private static Extension extension(final GPXFile file) {
        return file.getGPXTracks().get(0).getExtension();
    }

    private static String value(final GPXFile file, final KnownAttribute attribute) {
        return KnownExtensionAttributes.getValueForAttribute(extension(file), attribute);
    }

    private static void set(final GPXFile file, final KnownAttribute attribute, final String value) {
        KnownExtensionAttributes.setValueForAttribute(extension(file), attribute, value);
    }

    private static int count(final String content, final String text) {
        return content.split(Pattern.quote(text), -1).length - 1;
    }

    private static void assertOrder(final String content, final String... texts) {
        int last = -1;
        for (String text : texts) {
            final int index = content.indexOf(text);
            Assertions.assertTrue(index > last, text + " in " + content);
            last = index;
        }
    }

    @Test
    public void testFileWithLocusExtensions() {
        final GPXFile gpxfile = new GPXFile(new File("src/test/resources/testxmnls.gpx"));
        
        final GPXTrack gpxTrack = gpxfile.getGPXTracks().get(0);
        final Extension extension = gpxTrack.getExtension();
        
        // locus extension values
        String nodeValue = KnownExtensionAttributes.getValueForAttribute(extension, KnownExtensionAttributes.KnownAttribute.activity);
        Assertions.assertEquals("walking", nodeValue);

        nodeValue = KnownExtensionAttributes.getValueForAttribute(extension, KnownExtensionAttributes.KnownAttribute.lsColorBase);
        Assertions.assertEquals("#96483D8B", nodeValue);

        nodeValue = KnownExtensionAttributes.getValueForAttribute(extension, KnownExtensionAttributes.KnownAttribute.lsWidth);
        Assertions.assertEquals("6.0", nodeValue);

        nodeValue = KnownExtensionAttributes.getValueForAttribute(extension, KnownExtensionAttributes.KnownAttribute.lsUnits);
        Assertions.assertEquals("PIXELS", nodeValue);
    }

    @Test
    public void extensionOfExtensionIsAdded() throws IOException {
        final String garmin = "<gpxx:TrackExtension><gpxx:DisplayColor>Cyan</gpxx:DisplayColor></gpxx:TrackExtension>";
        final String color = "<color>0000FF</color>";
        for (String extensions : List.of(
                "",
                "<extensions>" + garmin + "</extensions>",
                "<extensions>" + LINE + color + "</line></extensions>",
                "<extensions>" + garmin + LINE + color + "<extensions/></line></extensions>",
                "<extensions>" + LINE + color + "<extensions> </extensions></line></extensions>")) {
            final GPXFile file = load(extensions);
            final String oldColor = value(file, KnownAttribute.color);
            final String oldGarminColor = value(file, KnownAttribute.DisplayColor_Track);
            set(file, KnownAttribute.lsWidth, "3.0");
            Assertions.assertEquals("3.0", value(file, KnownAttribute.lsWidth), extensions);
            // the second value goes to the same place
            set(file, KnownAttribute.lsUnits, "PIXELS");
            set(file, KnownAttribute.lsWidth, "4.0");

            final GPXFile saved = reload(file);
            Assertions.assertEquals("4.0", value(saved, KnownAttribute.lsWidth), extensions);
            Assertions.assertEquals("PIXELS", value(saved, KnownAttribute.lsUnits), extensions);
            Assertions.assertEquals(oldColor, value(saved, KnownAttribute.color), extensions);
            Assertions.assertEquals(oldGarminColor, value(saved, KnownAttribute.DisplayColor_Track), extensions);

            final String content = Files.readString(save(file));
            Assertions.assertEquals(1, count(content, "<line "), extensions);
            Assertions.assertEquals(2, count(content, "<extensions>"), extensions);
            Assertions.assertEquals(1, count(content, "<locus:lsWidth>"), extensions);
        }
    }

    @Test
    public void attributesInSchemaOrder() throws IOException {
        final GPXFile file = load("");
        set(file, KnownAttribute.linecap, "round");
        set(file, KnownAttribute.width, "3.0");
        set(file, KnownAttribute.lsUnits, "PIXELS");
        set(file, KnownAttribute.color, "FF0000");
        set(file, KnownAttribute.lsColorBase, "#FFFF0000");
        final String content = Files.readString(save(file));
        assertOrder(content, "<line ", "<color>", "<width>", "<linecap>", "<locus:lsColorBase>", "<locus:lsUnits>", "</extensions>", "</line>");
    }

    @Test
    public void linecapBeforeExistingExtensions() throws IOException {
        final GPXFile file = load("<extensions>" + LINE + "<width>3.0</width><extensions><locus:lsWidth>3.0</locus:lsWidth></extensions></line></extensions>");
        set(file, KnownAttribute.linecap, "round");
        assertOrder(Files.readString(save(file)), "<width>", "<linecap>", "<locus:lsWidth>");
    }

    @Test
    public void laterChangeIsSaved() throws IOException {
        final GPXFile file = load("<extensions><gpxx:TrackExtension><gpxx:DisplayColor>Cyan</gpxx:DisplayColor></gpxx:TrackExtension></extensions>");
        Assertions.assertEquals("Cyan", value(file, KnownAttribute.DisplayColor_Track));
        // new node: the holder gets a new list of nodes
        set(file, KnownAttribute.width, "3.0");
        set(file, KnownAttribute.DisplayColor_Track, "Blue");

        Assertions.assertEquals("Blue", value(file, KnownAttribute.DisplayColor_Track));
        Assertions.assertEquals("Blue", value(reload(file), KnownAttribute.DisplayColor_Track));
    }

    // review of plan 6b: the second look found the extension of the other type
    @Test
    public void otherExtensionOfSameNamespaceIsNotUsed() throws IOException {
        final GPXFile file = load("<extensions><gpxx:TrackExtension><gpxx:DisplayColor>Cyan</gpxx:DisplayColor></gpxx:TrackExtension></extensions>");
        for (int i = 0; i < 2; i++) {
            Assertions.assertNull(value(file, KnownAttribute.DisplayColor_Route), "look " + i);
            Assertions.assertEquals("Cyan", value(file, KnownAttribute.DisplayColor_Track), "look " + i);
        }
    }

    @Test
    public void savedFileIsNamespaceAware() throws IOException, ParserConfigurationException, SAXException {
        final GPXFile file = load("");
        set(file, KnownAttribute.lsWidth, "3.0");

        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        final Document document = factory.newDocumentBuilder().parse(save(file).toFile());
        Assertions.assertEquals(1, document.getElementsByTagNameNS("https://www.locusmap.app", "lsWidth").getLength());
    }

    // older files of locus have a different url - it stays
    @Test
    public void namespaceOfFileStays() {
        final GPXFile file = new GPXFile(new File("src/test/resources/testxmnls.gpx"));
        Assertions.assertEquals("http://www.locusmap.eu", file.getGPX().getXmlns().get("xmlns:locus"));
        Assertions.assertEquals("https://www.locusmap.app", new GPXFile().getGPX().getXmlns().get("xmlns:locus"));
    }
}
