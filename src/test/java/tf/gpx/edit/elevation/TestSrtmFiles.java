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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Which tiles are missing in an SRTM folder - final review of plan 2a.
 */
public class TestSrtmFiles {
    @TempDir
    Path folder;

    @Test
    public void tilesAtTheEdgesDontThrow() {
        // the tiles of points on exactly 180 degrees longitude or 90 degrees latitude
        Assertions.assertEquals(List.of("N10E180", "N90E010"), SrtmFiles.missingTiles(List.of("N90E010", "N10E180"), folder.toString()));
    }

    @Test
    public void presentTilesAreNotMissing() throws IOException {
        Files.copy(Path.of("src/test/resources/N27E086.hgt"), folder.resolve("N27E086.hgt"));

        Assertions.assertEquals(List.of("S33W071"), SrtmFiles.missingTiles(List.of("N27E086", "S33W071"), folder.toString()));
    }

    @Test
    public void missingFolderMissesAll() {
        Assertions.assertEquals(List.of("N27E086"), SrtmFiles.missingTiles(List.of("N27E086"), folder.resolve("nothing").toString()));
    }
}
