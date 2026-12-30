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

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tf.gpx.edit.algorithms.reducer.WaypointReduction;

/**
 * Command line parameters as described in the wiki and in the README (plan 7).
 */
public class TestGPXEditorParameters {
    // a new instance for each test - init() doesn't reset the values of the previous call
    private static GPXEditorParameters parse(final String... args) {
        final GPXEditorParameters result = new GPXEditorParameters();
        result.init(args);
        return result;
    }

    @Test
    public void allFilesAfterGpxFilesAreUsed() {
        // java on windows replaces *.gpx by the list of files before GPXEditor sees it
        Assertions.assertEquals(List.of("a.gpx", "b.gpx"), parse("--gpxFiles", "a.gpx", "b.gpx").getGPXFiles());
    }

    @Test
    public void wildcardIsKept() {
        Assertions.assertEquals(List.of("x/*.gpx"), parse("--gpxFiles=x/*.gpx").getGPXFiles());
    }

    @Test
    public void optionsAfterTheFilesStillWork() {
        final GPXEditorParameters parameters = parse("--gpxFiles", "a.gpx", "b.gpx", "--mergeFiles");
        Assertions.assertEquals(List.of("a.gpx", "b.gpx"), parameters.getGPXFiles());
        Assertions.assertTrue(parameters.doMergeFiles());
    }

    @Test
    public void nameWithBlanksIsOneFile() {
        Assertions.assertEquals(List.of("my tour.gpx", "b.gpx"), parse("--gpxFiles", "my tour.gpx", "b.gpx").getGPXFiles());
    }

    @Test
    public void filesWithoutOption() {
        Assertions.assertEquals(List.of("a.gpx", "b.gpx"), parse("a.gpx", "b.gpx").getGPXFiles());
    }

    @Test
    public void visvalingamWhyattIsKnown() {
        final GPXEditorParameters parameters = parse("--reduceTracks", "--reduceAlgorithm=VisvalingamWhyatt", "--reduceEpsilon=5", "a.gpx");
        Assertions.assertTrue(parameters.doReduceTracks());
        Assertions.assertEquals(WaypointReduction.ReductionAlgorithm.VisvalingamWhyatt, parameters.getReduceAlgorithm());
    }

    @Test
    public void orderOfTheOptionsIsKept() {
        Assertions.assertEquals(List.of("mergeTracks", "mergeFiles"), parse("--mergeTracks", "--mergeFiles", "a.gpx").getOptsList());
    }
}
