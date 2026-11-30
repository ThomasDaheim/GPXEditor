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

import com.fasterxml.jackson.core.io.JsonStringEncoder;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tf.exiftool.ExecResult;
import tf.exiftool.ExifTool;
import tf.exiftool.ExifToolLocator;
import tf.geo.LatLon;
import tf.geo.service.SrtmTile;
import tf.gpx.edit.helper.GPXEditorPreferences;

/**
 * This scans a given directory and its subdirectories fpr jpg images that contain gps coordinates.
 * For all those an entry in the proper image JSON is created - to be used with the GPXEditor show image icons.
 *
 * Attention: New JSONs are created in the given location and any previously existing ones will be copied to ".bak" first.
 *
 * Parameters (separated with "*" character):
 * image path: where to search for jpgs with gps coordinates
 * JSON path: where to create the image JSON files - optional, preference will be used if not given
 *
 * TFE, 20261130: ExifTool via ExifToolHelper with the path of GPXEditor's preferences instead of im4java and the fixed
 * GeoSetter path; file names in UTF-8, JSON properly escaped, exit code 1 on errors (plan 2b).
 *
 * @author thomas
 */
public class MakeImageJSON {
    // a big image folder takes ExifTool a while - ExifToolHelper's default of 60 s is far too short
    private final static Duration EXIFTOOL_TIMEOUT = Duration.ofHours(4);

    private final static String JSON_EXT = ".json";
    private final static String BAK_EXT = ".bak";

    private final static String LINE_SEP = System.lineSeparator();
    private final static String JSON_START = "{" + LINE_SEP + "    \"images\": [" + LINE_SEP;
    private final static String JSON_END = LINE_SEP + "    ]" + LINE_SEP + "}";
    private final static String JSON_ENTRY = "        {\"name\": \"%s\", \"lat\": \"%s\", \"lon\": \"%s\", \"desc\": \"\", \"date\": \"%s\"}";

    private static final List<String> IGNORE_SUBDIRECTORIES = List.of("HDR", "GIF", "Stitch", "Collage");

    private final static String NO_COORDS_FILENAME = "N01E001";

    /**
     * One image with coordinates as ExifTool printed it.
     *
     * @param name path and file name of the image
     * @param latitude latitude as printed by ExifTool, e.g. "46.67"
     * @param longitude longitude as printed by ExifTool, e.g. "11.16"
     * @param date DateTimeOriginal as printed by ExifTool, empty if the image has none
     */
    record ImageEntry(String name, String latitude, String longitude, String date) {
    }

    /**
     * @param args image path and JSON path, separated by "*" - see the class description
     */
    public static void main(String[ ] args) {
        System.out.println("MakeImageJSON started");

        String imagePathArg;
        String JSONPathArg;
        if (args.length > 0) {
            // TFE, 20191218: path with spaces get messed up as arguments...
            // TFE, 20200513: but we migh want to pass 2 parameters - so we merge and split again by our separator :-)
            args = String.join(" ", args).split("\\*");

            imagePathArg = args[0];

            if (args.length > 1) {
                JSONPathArg = args[1];
            } else {
                JSONPathArg = GPXEditorPreferences.IMAGE_INFO_PATH.getAsString();
            }
        } else {
            imagePathArg = GPXEditorPreferences.DEFAULT_IMAGE_PATH.getAsString();
            JSONPathArg = GPXEditorPreferences.IMAGE_INFO_PATH.getAsString();
        }

        // TFE, 2020304: not sure how but sometimes a " sneaks into the path through the various calls between scrips...
        final Path imagePath = Path.of(imagePathArg.replaceAll("\"", "").trim());
        final Path JSONPath = Path.of(JSONPathArg.replaceAll("\"", "").trim());

        final Optional<Path> exifToolPath = GPXEditorPreferences.exifTool(ExifToolLocator::findOnPath);
        if (exifToolPath.isEmpty()) {
            System.err.println("ExifTool not found - set its path in GPXEditor's preferences");
            System.exit(1);
        }

        int exitCode;
        try (ExifTool exifTool = new ExifTool(exifToolPath.get(), EXIFTOOL_TIMEOUT)) {
            exitCode = run(imagePath, JSONPath, exifTool::execute, System.out);
        } catch (RuntimeException ex) {
            // ExifTool doesn't start, e.g. a wrong path in the preferences
            System.err.println("ExifTool failed: " + ex.getMessage());
            exitCode = 1;
        }

        System.out.println("MakeImageJSON completed.");
        System.exit(exitCode);
    }

    /**
     * @param imageDir directory to search recursively
     * @return the arguments for ExifTool: the path of all jpg / gif images with coordinates, without the folders
     *         HDR, GIF, Stitch, Collage - one line "latitude;longitude;date;path" per image (path last, it may contain ";")
     */
    static List<String> exifToolArgs(final Path imageDir) {
        final List<String> args = new ArrayList<>(List.of(
                "-fast",
                // ignore minor errors
                "-m",
                // lat / lon unformated as number with sign
                "-n",
                "-ext", "jpg",
                "-ext", "gif",
                // images with gps coordinates only
                "-if", "$gpslatitude",
                "-p", "$gpslatitude;$gpslongitude;$dateTimeOriginal;$directory/$filename",
                "-r"));
        // TFE, 20250101: exclude certain directories
        // https://exiftool.org/forum/index.php?topic=7467.0
        for (String ignore : IGNORE_SUBDIRECTORIES) {
            args.add("-i");
            args.add(ignore);
        }
        args.add(imageDir.toString());
        return List.copyOf(args);
    }

    /**
     * @param lines output of ExifTool for {@link #exifToolArgs(Path)}
     * @return the images per SRTM tile name (as used by the ImageStore), sorted by tile name - lines without a valid
     *         coordinate and the images in N01E001 (the ones with empty coordinates) are left out
     */
    static SortedMap<String, List<ImageEntry>> byTile(final List<String> lines) {
        final SortedMap<String, List<ImageEntry>> result = new TreeMap<>();
        for (String line : lines) {
            final String[] parts = line.split(";", 4);
            if (parts.length < 4) {
                continue;
            }
            final String latitude = parts[0].trim();
            final String longitude = parts[1].trim();
            // TFE, 20261129: tile names from GeoHelper, like ImageStore (plan 2a)
            final String tile;
            try {
                tile = SrtmTile.name(new LatLon(Double.parseDouble(latitude), Double.parseDouble(longitude)));
            } catch (IllegalArgumentException ex) {
                // empty, not a number or not a coordinate
                continue;
            }
            // TFE, 20240107: N01E001 are the ones with empty coordinates... lets skip them
            if (NO_COORDS_FILENAME.equals(tile)) {
                continue;
            }
            result.computeIfAbsent(tile, key -> new ArrayList<>()).add(new ImageEntry(parts[3], latitude, longitude, parts[2].trim()));
        }
        return result;
    }

    /**
     * @param entries images of one tile
     * @return the content of the image JSON of the tile
     */
    static String toJson(final List<ImageEntry> entries) {
        return entries.stream()
                .map(entry -> String.format(JSON_ENTRY, escape(entry.name()), escape(entry.latitude()),
                        escape(entry.longitude()), escape(entry.date())))
                .collect(Collectors.joining("," + LINE_SEP, JSON_START, JSON_END));
    }

    /**
     * Writes the image JSONs: moves the previous ones to .bak, asks ExifTool for the images with coordinates and
     * writes one JSON per tile in UTF-8.
     *
     * @param imageDir directory with the images, searched recursively
     * @param jsonDir directory for the JSON files
     * @param exifTool runs ExifTool with the given arguments
     * @param log where to report progress and problems
     * @return 0 if all went fine, 1 otherwise
     */
    static int run(final Path imageDir, final Path jsonDir, final Function<List<String>, ExecResult> exifTool, final PrintStream log) {
        if (!Files.isDirectory(imageDir)) {
            log.println("'" + imageDir + "' doesn't exist or isn't a directory.");
            return 1;
        }
        if (!Files.isDirectory(jsonDir)) {
            log.println("'" + jsonDir + "' doesn't exist or isn't a directory.");
            return 1;
        }
        log.println("  Using image directory '" + imageDir + "' and JSON directory '" + jsonDir + "'");

        // 1) keep the previous files as backup
        try (Stream<Path> files = Files.list(jsonDir)) {
            for (Path previous : files.filter(MakeImageJSON::isImageJson).toList()) {
                Files.move(previous, previous.resolveSibling(previous.getFileName() + BAK_EXT), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            log.println("  Can't move the previous JSON files: " + ex.getMessage());
            return 1;
        }

        // 2) find the images with coordinates
        final ExecResult result;
        try {
            result = exifTool.apply(exifToolArgs(imageDir));
        } catch (RuntimeException ex) {
            log.println("  ExifTool failed: " + ex.getMessage());
            return 1;
        }
        // single broken images don't stop the run
        result.errors().forEach(error -> log.println("  " + error));

        final SortedMap<String, List<ImageEntry>> tiles = byTile(result.stdout());
        log.println("  Found " + tiles.values().stream().mapToInt(List::size).sum() + " images with gps coordinates.");

        // 3) one JSON per tile
        log.println("  Creating " + tiles.size() + " JSON files.");
        for (Map.Entry<String, List<ImageEntry>> tile : tiles.entrySet()) {
            final Path file = jsonDir.resolve(tile.getKey() + JSON_EXT);
            log.println("    Creating file '" + file.getFileName() + "' with " + tile.getValue().size() + " images");
            try {
                Files.writeString(file, toJson(tile.getValue()), StandardCharsets.UTF_8);
            } catch (IOException ex) {
                log.println("  Can't write '" + file + "': " + ex.getMessage());
                return 1;
            }
        }
        return 0;
    }

    private static boolean isImageJson(final Path file) {
        final String name = file.getFileName().toString();
        return Files.isRegularFile(file) && name.matches("[NS]{1}[0-9]+[EW]{1}[0-9]+.*") && name.endsWith(JSON_EXT);
    }

    private static String escape(final String text) {
        return new String(JsonStringEncoder.getInstance().quoteAsString(text));
    }
}
