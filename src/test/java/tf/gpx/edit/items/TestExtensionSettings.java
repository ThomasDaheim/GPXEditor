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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.regex.Pattern;
import javafx.scene.paint.Color;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;
import tf.gpx.edit.actions.UpdateLineStyleAction;
import tf.gpx.edit.extension.KnownExtensionAttributes;
import tf.gpx.edit.extension.KnownExtensionAttributes.KnownAttribute;
import tf.gpx.edit.extension.LineStyle;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.main.GPXEditor;
import tf.helper.doundo.IDoUndoAction;

/**
 * What is written for garmin and locus map can be switched on and off (plan 6b) - reading doesn't depend on it.
 *
 * @author thomas
 */
public class TestExtensionSettings {
    private static final String GPXX = "http://www.garmin.com/xmlschemas/GpxExtensions/v3";
    private static final String GPXTPX = "http://www.garmin.com/xmlschemas/TrackPointExtension/v2";
    private static final String GPXTPX_OLD = "http://www.garmin.com/xmlschemas/TrackPointExtension/v1";
    private static final String GPXTRKX = "http://www.garmin.com/xmlschemas/TrackStatsExtension/v1";
    private static final String LOCUS = "https://www.locusmap.app";
    private static final String ALL_XMLNS = "xmlns:gpxx=\"" + GPXX + "\" xmlns:gpxtpx=\"" + GPXTPX + "\" xmlns:gpxtrkx=\"" + GPXTRKX + "\" xmlns:locus=\"" + LOCUS + "\"";

    private static final String GARMIN_COLOR = "<gpxx:%1$s><gpxx:DisplayColor>Cyan</gpxx:DisplayColor></gpxx:%1$s>";
    private static final String LOCUS_STYLE = "<line xmlns=\"http://www.topografix.com/GPX/gpx_style/0/2\"><color>0000FF</color><opacity>0.70</opacity><width>6.0</width>"
            + "<extensions><locus:lsColorBase>#B30000FF</locus:lsColorBase><locus:lsWidth>6.0</locus:lsWidth><locus:lsUnits>PIXELS</locus:lsUnits></extensions></line>"
            + "<locus:activity>cycling</locus:activity>";
    private static final String HEART_RATE = "<extensions><gpxtpx:TrackPointExtension><gpxtpx:hr>120</gpxtpx:hr></gpxtpx:TrackPointExtension></extensions>";

    @TempDir
    Path folder;

    @AfterEach
    public void removeSettings() {
        GPXEditorPreferences.store().remove(GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.getKey());
        GPXEditorPreferences.store().remove(GPXEditorPreferences.WRITE_LOCUS_EXTENSIONS.getKey());
    }

    private static void write(final boolean garmin, final boolean locus) {
        GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.put(garmin);
        GPXEditorPreferences.WRITE_LOCUS_EXTENSIONS.put(locus);
    }

    // file with one route and one track that both have these extensions
    private GPXFile load(final String xmlns, final String extensions, final String pointExtensions) throws IOException {
        final Path gpx = folder.resolve("settings.gpx");
        final String node = extensions.isEmpty() ? "" : "<extensions>" + extensions + "</extensions>";
        Files.writeString(gpx, """
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1" %s>
                  <rte><name>Route</name>%s<rtept lat="47.000" lon="11.000"/><rtept lat="47.001" lon="11.000"/></rte>
                  <trk><name>Track</name>%s
                    <trkseg><trkpt lat="47.000" lon="11.000">%s</trkpt><trkpt lat="47.001" lon="11.000"/></trkseg>
                  </trk>
                </gpx>
                """.formatted(xmlns, node, node, pointExtensions));
        return new GPXFile(gpx.toFile());
    }

    private GPXFile load(final String extensions) throws IOException {
        return load(ALL_XMLNS, extensions, "");
    }

    private Path save(final GPXFile file) {
        final Path gpx = folder.resolve("saved.gpx");
        Assertions.assertTrue(file.writeToFile(gpx.toFile()));
        return gpx;
    }

    // throws an exception if a prefix isn't declared
    private Document parse(final GPXFile file) throws IOException, ParserConfigurationException, SAXException {
        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(save(file).toFile());
    }

    private static List<GPXMeasurable> items(final GPXFile file) {
        return List.of(file.getGPXRoutes().get(0), file.getGPXTracks().get(0));
    }

    private static void setOrange(final GPXFile file) {
        for (GPXMeasurable item : items(file)) {
            final LineStyle style = item.getLineStyle();
            style.setColor(Color.web("#FF8000"));
            style.setWidth(3.0);
            style.setOpacity(0.5);
            style.setLinecap(LineStyle.Linecap.Square);
        }
    }

    // text of route and track up to their points
    private List<String> savedItems(final GPXFile file) throws IOException {
        final String content = Files.readString(save(file));
        return List.of(content.substring(content.indexOf("<rte>"), content.indexOf("<rtept")), content.substring(content.indexOf("<trk>"), content.indexOf("<trkseg>")));
    }

    private static int count(final String content, final String text) {
        return content.split(Pattern.quote(text), -1).length - 1;
    }

    private static String value(final GPXMeasurable item, final KnownAttribute attribute) {
        return KnownExtensionAttributes.getValueForAttribute(item.getExtension(), attribute);
    }

    private static void assertOrange(final GPXFile file) {
        for (GPXMeasurable item : items(file)) {
            Assertions.assertEquals(Color.web("#FF8000"), item.getLineStyle().getColor());
            Assertions.assertEquals(3.0, item.getLineStyle().getWidth());
            Assertions.assertEquals(0.5, item.getLineStyle().getOpacity());
            Assertions.assertEquals(LineStyle.Linecap.Square, item.getLineStyle().getLinecap());
        }
    }

    @Test
    public void defaults() {
        Assertions.assertEquals(Boolean.FALSE, GPXEditorPreferences.WRITE_GARMIN_EXTENSIONS.getAsType());
        Assertions.assertEquals(Boolean.TRUE, GPXEditorPreferences.WRITE_LOCUS_EXTENSIONS.getAsType());
    }

    @Test
    public void onlyLocus() throws IOException {
        write(false, true);
        final GPXFile file = load("");
        setOrange(file);

        for (String item : savedItems(file)) {
            Assertions.assertFalse(item.contains("gpxx:"), item);
            Assertions.assertTrue(item.contains("<color>FF8000</color>"), item);
            Assertions.assertTrue(item.contains("<locus:lsColorBase>#80FF8000</locus:lsColorBase>"), item);
            Assertions.assertTrue(item.contains("<locus:lsWidth>3.0</locus:lsWidth>"), item);
            Assertions.assertTrue(item.contains("<locus:lsUnits>PIXELS</locus:lsUnits>"), item);
        }
        assertOrange(new GPXFile(save(file).toFile()));
    }

    @Test
    public void onlyGarmin() throws IOException {
        write(true, false);
        final GPXFile file = load("");
        setOrange(file);

        for (String item : savedItems(file)) {
            Assertions.assertFalse(item.contains("locus:"), item);
            Assertions.assertTrue(item.contains("<gpxx:DisplayColor>DarkYellow</gpxx:DisplayColor>"), item);
            Assertions.assertTrue(item.indexOf("<gpxx:DisplayColor>") < item.indexOf("<line"), item);
            Assertions.assertEquals(1, count(item, "<extensions"), item);
        }
        assertOrange(new GPXFile(save(file).toFile()));
    }

    @Test
    public void bothOff() throws IOException {
        write(false, false);
        final GPXFile file = load("");
        setOrange(file);

        for (String item : savedItems(file)) {
            Assertions.assertFalse(item.contains("gpxx:") || item.contains("locus:"), item);
            Assertions.assertEquals(1, count(item, "<extensions"), item);
        }
        assertOrange(new GPXFile(save(file).toFile()));
    }

    // "Convert" passes the extensions on: an item can have the color of the other type as well
    @Test
    public void oldGarminColorIsRemoved() throws IOException {
        write(false, true);
        final GPXFile file = load(LOCUS_STYLE + GARMIN_COLOR.formatted("RouteExtension")
                + "<gpxx:TrackExtension><gpxx:DisplayColor>Cyan</gpxx:DisplayColor><gpxx:Other>1</gpxx:Other></gpxx:TrackExtension>");
        setOrange(file);

        for (String item : savedItems(file)) {
            Assertions.assertFalse(item.contains("DisplayColor") || item.contains("gpxx:RouteExtension"), item);
            Assertions.assertTrue(item.replaceAll("\\s+", "").contains("<gpxx:TrackExtension><gpxx:Other>1</gpxx:Other></gpxx:TrackExtension>"), item);
        }
        assertOrange(new GPXFile(save(file).toFile()));
    }

    @Test
    public void oldLocusValuesAreRemoved() throws IOException {
        write(false, false);
        final GPXFile file = load(LOCUS_STYLE);
        setOrange(file);

        for (String item : savedItems(file)) {
            Assertions.assertFalse(item.contains("<locus:ls"), item);
            Assertions.assertTrue(item.contains("<locus:activity>cycling</locus:activity>"), item);
            Assertions.assertEquals(1, count(item, "<extensions"), item);
        }
        assertOrange(new GPXFile(save(file).toFile()));
    }

    // values must not end up in nodes that have been removed before
    @Test
    public void settingChangedBetweenSaves() throws IOException {
        final GPXFile file = load("");
        write(true, true);
        items(file).forEach((item) -> item.getLineStyle().setColor(Color.RED));
        save(file);
        write(false, false);
        items(file).forEach((item) -> item.getLineStyle().setColor(Color.BLUE));
        save(file);
        write(true, true);
        items(file).forEach((item) -> item.getLineStyle().setColor(Color.GREEN));

        final GPXFile saved = new GPXFile(save(file).toFile());
        for (GPXMeasurable item : items(saved)) {
            Assertions.assertEquals("008000", value(item, KnownAttribute.color));
            Assertions.assertEquals("#FF008000", value(item, KnownAttribute.lsColorBase));
            Assertions.assertEquals("Green", value(item, item.isGPXRoute() ? KnownAttribute.DisplayColor_Route : KnownAttribute.DisplayColor_Track));
        }
    }

    @Test
    public void undoBringsGarminColorBack() throws IOException {
        write(false, true);
        final GPXFile file = load(GARMIN_COLOR.formatted("TrackExtension"));
        final GPXTrack track = file.getGPXTracks().get(0);
        final List<String> before = savedItems(file);
        final LineStyle style = new LineStyle(track.getLineStyle());
        style.setColor(Color.RED);

        final IDoUndoAction action = new UpdateLineStyleAction(new GPXEditor(false) { }, List.of(track), style);
        Assertions.assertTrue(action.doAction());
        Assertions.assertNull(value(track, KnownAttribute.DisplayColor_Track));

        Assertions.assertTrue(action.undoAction());
        Assertions.assertEquals("Cyan", value(track, KnownAttribute.DisplayColor_Track));
        Assertions.assertEquals(before, savedItems(file));
    }

    @Test
    public void headerOfNewFile() {
        final HashMap<String, String> xmlns = new GPXFile().getGPX().getXmlns();
        Assertions.assertEquals(LOCUS, xmlns.get("xmlns:locus"));
        for (String prefix : List.of("gpxx", "gpxtpx", "gpxtrkx")) {
            Assertions.assertFalse(xmlns.containsKey("xmlns:" + prefix), prefix);
        }
        Assertions.assertEquals("http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd", xmlns.get("xsi:schemaLocation"));

        write(true, false);
        final HashMap<String, String> garminXmlns = new GPXFile().getGPX().getXmlns();
        Assertions.assertEquals(GPXX, garminXmlns.get("xmlns:gpxx"));
        Assertions.assertFalse(garminXmlns.containsKey("xmlns:locus"));
    }

    // not all ways of moving items between files extend the header
    @Test
    public void headerDeclaresWhatIsUsed() throws IOException, ParserConfigurationException, SAXException {
        write(false, false);
        final GPXFile source = load(ALL_XMLNS, LOCUS_STYLE + GARMIN_COLOR.formatted("TrackExtension")
                + "<gpxtrkx:TrackStatsExtension><gpxtrkx:Distance>1</gpxtrkx:Distance></gpxtrkx:TrackStatsExtension>", HEART_RATE);
        final GPXFile file = new GPXFile();
        file.setGPXTracks(List.of(source.getGPXTracks().get(0).<GPXTrack>cloneMe(true)));

        final Document document = parse(file);
        Assertions.assertEquals(1, document.getElementsByTagNameNS(GPXX, "DisplayColor").getLength());
        Assertions.assertEquals(1, document.getElementsByTagNameNS(GPXTRKX, "Distance").getLength());
        Assertions.assertEquals(1, document.getElementsByTagNameNS(GPXTPX, "hr").getLength());
        Assertions.assertEquals(1, document.getElementsByTagNameNS(LOCUS, "lsWidth").getLength());
        Assertions.assertTrue(document.getDocumentElement().getAttribute("xsi:schemaLocation").contains(GPXTPX + " "));
    }

    @Test
    public void headerFollowsSetting() throws IOException, ParserConfigurationException, SAXException {
        write(false, false);
        final GPXFile file = load("", "", "");
        write(true, true);
        setOrange(file);

        final Document document = parse(file);
        Assertions.assertEquals(2, document.getElementsByTagNameNS(GPXX, "DisplayColor").getLength());
        Assertions.assertEquals(2, document.getElementsByTagNameNS(LOCUS, "lsWidth").getLength());
    }

    @Test
    public void existingHeaderStays() throws IOException, ParserConfigurationException, SAXException {
        write(false, false);
        final String content = Files.readString(save(load(ALL_XMLNS, "", "")));
        for (String xmlns : ALL_XMLNS.split(" ")) {
            Assertions.assertTrue(content.contains(xmlns), xmlns);
        }

        // the older address isn't replaced
        final Document document = parse(load("xmlns:gpxtpx=\"" + GPXTPX_OLD + "\"", "", HEART_RATE));
        Assertions.assertEquals(1, document.getElementsByTagNameNS(GPXTPX_OLD, "hr").getLength());
    }
}
