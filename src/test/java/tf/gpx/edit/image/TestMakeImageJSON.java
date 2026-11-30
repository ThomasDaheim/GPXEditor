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
package tf.gpx.edit.image;

import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.function.Function;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tf.exiftool.ExecResult;
import tf.exiftool.ExifToolException;

/**
 * MakeImageJSON with a fake ExifTool (plan 2b).
 */
public class TestMakeImageJSON {
    @TempDir
    Path tempDir;

    private final List<List<String>> calls = new ArrayList<>();
    private final ByteArrayOutputStream logBytes = new ByteArrayOutputStream();
    private final PrintStream log = new PrintStream(logBytes, true, StandardCharsets.UTF_8);

    // answers with the given lines and records the arguments of each call
    private Function<List<String>, ExecResult> exifTool(final List<String> stdout, final List<String> stderr) {
        return args -> {
            calls.add(args);
            return new ExecResult(stdout, stderr);
        };
    }

    private Path dir(final String name) throws IOException {
        return Files.createDirectories(tempDir.resolve(name));
    }

    @Test
    public void argsFindImagesWithCoordinates() {
        final Path images = tempDir.resolve("images");
        Assertions.assertEquals(List.of("-fast", "-m", "-n", "-ext", "jpg", "-ext", "gif", "-if", "$gpslatitude",
                "-p", "$gpslatitude;$gpslongitude;$dateTimeOriginal;$directory/$filename", "-r",
                "-i", "HDR", "-i", "GIF", "-i", "Stitch", "-i", "Collage", images.toString()),
                MakeImageJSON.exifToolArgs(images));
    }

    @Test
    public void linesGroupedByTile() {
        final SortedMap<String, List<MakeImageJSON.ImageEntry>> tiles = MakeImageJSON.byTile(List.of(
                "46.67;11.16;2024:05:01 10:00:00;D:/Bilder/a.jpg",
                ";11.1;;D:/Bilder/no-latitude.jpg",
                "abc;11.1;;D:/Bilder/x.jpg",
                "46.1;11.1;D:/Bilder/three-parts.jpg",
                "46.1;11.9;2024:05:02 10:00:00;D:/Bilder/b.jpg",
                "46.1;;;D:/Bilder/no-longitude.jpg",
                "95.0;11.1;;D:/Bilder/no-coordinate.jpg",
                "",
                "-32.5;-70.6;2023:01:01 00:00:00;D:/Bilder/c.jpg"));

        Assertions.assertEquals(List.of("N46E011", "S33W071"), List.copyOf(tiles.keySet()));
        Assertions.assertEquals(List.of(
                new MakeImageJSON.ImageEntry("D:/Bilder/a.jpg", "46.67", "11.16", "2024:05:01 10:00:00"),
                new MakeImageJSON.ImageEntry("D:/Bilder/b.jpg", "46.1", "11.9", "2024:05:02 10:00:00")),
                tiles.get("N46E011"));
        Assertions.assertEquals(List.of(new MakeImageJSON.ImageEntry("D:/Bilder/c.jpg", "-32.5", "-70.6", "2023:01:01 00:00:00")),
                tiles.get("S33W071"));
    }

    @Test
    public void imageWithoutDateHasEmptyDate() {
        Assertions.assertEquals(List.of(new MakeImageJSON.ImageEntry("D:/Bilder/a.jpg", "46.67", "11.16", "")),
                MakeImageJSON.byTile(List.of("46.67;11.16;;D:/Bilder/a.jpg")).get("N46E011"));
    }

    @Test
    public void tileN01E001Skipped() {
        // the images with empty coordinates end up there
        Assertions.assertTrue(MakeImageJSON.byTile(List.of("1.5;1.5;;D:/Bilder/a.jpg")).isEmpty());
    }

    @Test
    public void pathWithSemicolonKept() {
        Assertions.assertEquals("D:/Bilder/a;b/x.jpg",
                MakeImageJSON.byTile(List.of("46.67;11.16;;D:/Bilder/a;b/x.jpg")).get("N46E011").get(0).name());
    }

    @Test
    public void jsonEscapesQuotesAndBackslashes() {
        final String name = "D:/Bilder/\"x\"\\y.jpg";
        final String json = MakeImageJSON.toJson(List.of(new MakeImageJSON.ImageEntry(name, "46.67", "11.16", "")));
        Assertions.assertEquals(name, JsonPath.read(json, "$.images[0].name"));
        Assertions.assertEquals("46.67", JsonPath.read(json, "$.images[0].lat"));
        Assertions.assertEquals("", JsonPath.read(json, "$.images[0].desc"));
    }

    @Test
    public void runWritesUtf8AndBacksUpOldFiles() throws IOException {
        final Path images = dir("images");
        final Path json = dir("json");
        Files.writeString(json.resolve("N46E011.json"), "old");
        Files.writeString(json.resolve("notes.json"), "mine");

        final int exitCode = MakeImageJSON.run(images, json,
                exifTool(List.of("46.67;11.16;2024:05:01 10:00:00;D:/Säntis/ä.jpg"), List.of()), log);

        Assertions.assertEquals(0, exitCode);
        Assertions.assertEquals(images.toString(), calls.get(0).get(calls.get(0).size() - 1));
        Assertions.assertEquals("old", Files.readString(json.resolve("N46E011.json.bak")));
        Assertions.assertEquals("mine", Files.readString(json.resolve("notes.json")));
        final String written = Files.readString(json.resolve("N46E011.json"), StandardCharsets.UTF_8);
        Assertions.assertEquals("D:/Säntis/ä.jpg", JsonPath.read(written, "$.images[0].name"));
    }

    @Test
    public void writtenJsonIsReadByImageStore() throws IOException {
        final Path json = dir("json");
        MakeImageJSON.run(dir("images"), json, exifTool(List.of(
                "46.67;11.16;2024:05:01 10:00:00;D:/Bilder/a b/ä.jpg",
                "46.1;11.9;;D:/Bilder/b.jpg"), List.of()), log);

        final ImageData data = ImageDataReader.getInstance().readImageData("N46E011", json.toString());
        Assertions.assertNotNull(data);
        Assertions.assertEquals(2, data.size());
        Assertions.assertEquals("D:/Bilder/a b/ä.jpg", data.get(0).getFilename());
        Assertions.assertEquals(46.67, data.get(0).getCoordinate().getLatitude(), 1e-9);
        Assertions.assertEquals(11.16, data.get(0).getCoordinate().getLongitude(), 1e-9);
        Assertions.assertEquals("D:/Bilder/b.jpg", data.get(1).getFilename());
    }

    @Test
    public void missingImageDirGivesExitCode1() throws IOException {
        Assertions.assertEquals(1, MakeImageJSON.run(tempDir.resolve("missing"), dir("json"), exifTool(List.of(), List.of()), log));
        Assertions.assertEquals(1, MakeImageJSON.run(dir("images"), tempDir.resolve("missing"), exifTool(List.of(), List.of()), log));
        Assertions.assertTrue(calls.isEmpty());
    }

    @Test
    public void errorsOfExifToolAreLoggedNotFatal() throws IOException {
        final Path json = dir("json");
        final int exitCode = MakeImageJSON.run(dir("images"), json, exifTool(List.of("46.67;11.16;;D:/Bilder/a.jpg"),
                List.of("Error: File format error - D:/Bilder/broken.jpg", "Warning: [minor] Bad MakerNotes")), log);

        Assertions.assertEquals(0, exitCode);
        Assertions.assertTrue(Files.isRegularFile(json.resolve("N46E011.json")));
        Assertions.assertTrue(logBytes.toString(StandardCharsets.UTF_8).contains("Error: File format error - D:/Bilder/broken.jpg"));
    }

    @Test
    public void failingExifToolGivesExitCode1() throws IOException {
        final int exitCode = MakeImageJSON.run(dir("images"), dir("json"), args -> {
            throw new ExifToolException("ExifTool did not answer within PT4H");
        }, log);

        Assertions.assertEquals(1, exitCode);
        Assertions.assertTrue(logBytes.toString(StandardCharsets.UTF_8).contains("ExifTool did not answer within PT4H"));
    }
}
