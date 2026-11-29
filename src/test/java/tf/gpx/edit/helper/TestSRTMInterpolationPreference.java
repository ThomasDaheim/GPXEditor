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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tf.geo.service.SrtmInterpolation;

/**
 * The SRTM interpolation of GeoHelper replaces the former "SRTM data average" - the old value is taken over (plan 2a).
 */
public class TestSRTMInterpolationPreference {
    @BeforeEach
    public void setUp() {
        PreferencesTestSupport.assumeTestNode();
        GPXEditorPreferences.store().clear();
    }

    @AfterEach
    public void tearDown() {
        if (PreferencesTestSupport.isClearableTestNode(GPXEditorPreferences.store().node().absolutePath())) {
            GPXEditorPreferences.store().clear();
        }
    }

    @Test
    public void newPreferenceWins() {
        GPXEditorPreferences.store().put("SRTMDataAverage", "AVERAGE_NEIGHBOURS");
        GPXEditorPreferences.SRTM_INTERPOLATION.put(SrtmInterpolation.NEAREST);

        Assertions.assertEquals(SrtmInterpolation.NEAREST, GPXEditorPreferences.srtmInterpolation());
    }

    @Test
    public void oldNearestBecomesNearest() {
        GPXEditorPreferences.store().put("SRTMDataAverage", "NEAREST_ONLY");

        Assertions.assertEquals(SrtmInterpolation.NEAREST, GPXEditorPreferences.srtmInterpolation());
    }

    @Test
    public void oldAverageBecomesBilinear() {
        GPXEditorPreferences.store().put("SRTMDataAverage", "AVERAGE_NEIGHBOURS");

        Assertions.assertEquals(SrtmInterpolation.BILINEAR, GPXEditorPreferences.srtmInterpolation());
    }

    @Test
    public void nothingStoredIsBilinear() {
        Assertions.assertEquals(SrtmInterpolation.BILINEAR, GPXEditorPreferences.srtmInterpolation());
    }
}
