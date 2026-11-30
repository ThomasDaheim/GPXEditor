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
package tf.gpx.edit.helper;

import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * ExifTool path of the preferences, searched on the PATH while empty (plan 2b).
 */
public class TestExifToolPreference {
    @BeforeEach
    public void freshPreferences() {
        PreferencesTestSupport.assumeTestNode();
        GPXEditorPreferences.store().clear();
    }

    @AfterEach
    public void clearPreferences() {
        GPXEditorPreferences.store().clear();
    }

    @Test
    public void storedPathWins() {
        GPXEditorPreferences.EXIFTOOL_PATH.put("C:\\Tools\\exiftool.exe");
        Assertions.assertEquals(Optional.of(Path.of("C:\\Tools\\exiftool.exe")), GPXEditorPreferences.exifTool(() -> {
            throw new AssertionError("must not search when a path is stored");
        }));
    }

    @Test
    public void emptyPathIsSearchedAndStored() {
        final Path found = Path.of("C:\\Programs\\ExifTool\\exiftool.exe");
        Assertions.assertEquals(Optional.of(found), GPXEditorPreferences.exifTool(() -> Optional.of(found)));
        Assertions.assertEquals(found.toString(), GPXEditorPreferences.EXIFTOOL_PATH.getAsString());
    }

    @Test
    public void quotedPathIsUnquoted() {
        // final review of plan 2b: Windows' "Copy as path" adds quotes - GPXEditor didn't start anymore
        GPXEditorPreferences.EXIFTOOL_PATH.put("\"C:\\Tools\\exiftool.exe\"");
        Assertions.assertEquals(Optional.of(Path.of("C:\\Tools\\exiftool.exe")), GPXEditorPreferences.exifTool(Optional::empty));
    }

    @Test
    public void invalidPathAsksTheFinder() {
        GPXEditorPreferences.EXIFTOOL_PATH.put("C:\\Tools\\exif<tool>.exe");
        final Path found = Path.of("C:\\Programs\\ExifTool\\exiftool.exe");
        Assertions.assertEquals(Optional.of(found), GPXEditorPreferences.exifTool(() -> Optional.of(found)));
        Assertions.assertEquals(found.toString(), GPXEditorPreferences.EXIFTOOL_PATH.getAsString());

        GPXEditorPreferences.EXIFTOOL_PATH.put("C:\\Tools\\exif|tool.exe");
        Assertions.assertEquals(Optional.empty(), GPXEditorPreferences.exifTool(Optional::empty));
    }

    @Test
    public void nothingFoundStoresNothing() {
        GPXEditorPreferences.EXIFTOOL_PATH.put("  ");
        Assertions.assertEquals(Optional.empty(), GPXEditorPreferences.exifTool(Optional::empty));
        Assertions.assertEquals("", GPXEditorPreferences.EXIFTOOL_PATH.getAsString().trim());
    }
}
