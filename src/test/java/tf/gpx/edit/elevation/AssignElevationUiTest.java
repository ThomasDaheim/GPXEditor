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
package tf.gpx.edit.elevation;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import tf.geo.service.FileDownload;
import tf.geo.service.FileNotOnServerException;
import tf.geo.service.SrtmFormat;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.helper.PreferencesTestSupport;
import tf.gpx.edit.items.GPXFile;

/**
 * The "Assign SRTM height values" dialog: download into the folder of the dialog, all missing tiles, the result shown
 * in the dialog; texts of the interpolation (plan 2a).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class AssignElevationUiTest {
    // two waypoints in the tiles N46E011 and N47E012
    private static final String GPX = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <wpt lat="46.5" lon="11.5"><name>A</name></wpt>
              <wpt lat="47.5" lon="12.5"><name>B</name></wpt>
            </gpx>
            """;

    @TempDir
    Path tempDir;

    // the files the download was asked for
    private final List<URI> requested = Collections.synchronizedList(new ArrayList<>());

    // runs on the JavaFX thread and returns the result
    private static <T> T onFx(final Callable<T> callable) {
        return WaitForAsyncUtils.waitFor(WaitForAsyncUtils.asyncFx(callable));
    }

    // a zip like ESA's: N46E011.SRTMGL1.hgt with the size of an SRTM1 tile
    private static void writeEsaZip(final Path target, final String tile) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(target))) {
            zip.putNextEntry(new ZipEntry(tile + ".SRTMGL1.hgt"));
            zip.write(new byte[3601 * 3601 * 2]);
            zip.closeEntry();
        }
    }

    @Start
    public void start(final Stage stage) {
        stage.show();
    }

    @BeforeEach
    public void setUp() {
        PreferencesTestSupport.assumeTestNode();
        GPXEditorPreferences.store().clear();
        // SRTM1: one file per tile at ESA
        GPXEditorPreferences.SRTM_DOWNLOAD_FORMAT.put(SrtmFormat.SRTM1);
    }

    @Test
    public void downloadGoesToFolderOfTheDialogAndAllTiles(final FxRobot robot) throws IOException {
        final Path gpx = tempDir.resolve("two-tiles.gpx");
        Files.writeString(gpx, GPX);
        final Path srtmFolder = Files.createDirectory(tempDir.resolve("srtm"));
        // ESA has N46E011 but not N47E012
        final FileDownload download = (URI uri, Path target) -> {
            requested.add(uri);
            if (!uri.toString().contains("N46E011")) {
                throw new FileNotOnServerException(uri);
            }
            writeEsaZip(target, "N46E011");
        };

        final AssignElevation dialog = onFx(() -> {
            final AssignElevation result = AssignElevation.getInstance();
            result.setFileDownload(download);
            result.prepare(List.of(new GPXFile(new File(gpx.toString()))));
            return result;
        });
        // the folder is chosen in the dialog only - not saved in the preferences
        // (the content of the dialog is in a ScrollPane - it is part of the scene only once shown: look up in its grid)
        robot.interact(() -> ((TextField) dialog.getGridPane().lookup("#srtmPath")).setText(srtmFolder.toString()));
        robot.interact(() -> ((Button) dialog.getGridPane().lookup("#downloadMissing")).fire());

        // both tiles asked for - the failing one doesn't stop the other
        final Set<String> tiles = requested.stream().map(uri -> uri.getPath().substring(uri.getPath().lastIndexOf('/') + 1, uri.getPath().lastIndexOf('/') + 8))
                .collect(Collectors.toSet());
        Assertions.assertEquals(Set.of("N46E011", "N47E012"), tiles);
        // into the folder of the dialog
        Assertions.assertTrue(Files.isRegularFile(srtmFolder.resolve("N46E011.hgt")));
        final String message = onFx(() -> ((Label) dialog.getGridPane().lookup("#downloadResult")).getText());
        Assertions.assertTrue(message.contains("Downloaded: N46E011"), message);
        Assertions.assertTrue(message.contains("N47E012"), message);
    }

    @Test
    public void interpolationTexts(final FxRobot robot) {
        final AssignElevation dialog = onFx(AssignElevation::getInstance);

        final List<String> texts = onFx(() -> dialog.getGridPane().lookupAll(".radio-button").stream()
                .map(node -> ((RadioButton) node).getText()).toList());
        Assertions.assertTrue(texts.contains("Nearest grid point"), texts.toString());
        Assertions.assertTrue(texts.contains("Bilinear"), texts.toString());
        final List<String> labels = onFx(() -> dialog.getGridPane().lookupAll(".label").stream()
                .map(node -> ((Label) node).getText()).toList());
        Assertions.assertTrue(labels.contains("SRTM interpolation:"), labels.toString());
    }
}
