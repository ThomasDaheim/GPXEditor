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
import tf.gpx.edit.elevation.ElevationProviderOptions;

/**
 * Preferences of GPXEditor on JavaHelper's NodePreferencesStore - see plan 1 (docs/superpowers/plans/2026-11-29-plan-1-fundament.md).
 */
public class TestGPXEditorPreferences {
    @BeforeEach
    public void setUp() {
        // the tests write into the store and clear it - never in the real settings (final review of plan 1)
        PreferencesTestSupport.assumeTestNode();
    }

    @AfterEach
    public void tearDown() {
        if (PreferencesTestSupport.isClearableTestNode(GPXEditorPreferences.store().node().absolutePath())) {
            GPXEditorPreferences.store().clear();
        }
    }

    @Test
    public void storeUsesTestNode() {
        // set by the Gradle test tasks - the real settings of the user stay untouched
        Assertions.assertEquals("/tf/gpx/edit/test", GPXEditorPreferences.store().node().absolutePath());
    }

    @Test
    public void enumIsStoredByName() {
        GPXEditorPreferences.HEIGHT_LOOKUP_MODE.put(ElevationProviderOptions.LookUpMode.SRTM_LAST);

        Assertions.assertEquals("SRTM_LAST", GPXEditorPreferences.store().get("heightLookUpMode", ""));
        Assertions.assertEquals(ElevationProviderOptions.LookUpMode.SRTM_LAST, GPXEditorPreferences.HEIGHT_LOOKUP_MODE.getAsType());
    }

    @Test
    public void oldValuesStillReadable() {
        // up to plan 1 the callers stored enums with name() (PreferenceEditor, AssignElevation) - every value of every
        // enum preference must still be read from that
        for (GPXEditorPreferences pref : GPXEditorPreferences.values()) {
            if (pref.getValueClass().isEnum()) {
                for (Object value : pref.getValueClass().getEnumConstants()) {
                    GPXEditorPreferences.store().put(pref.getKey(), ((Enum<?>) value).name());

                    Assertions.assertEquals(value, pref.getAsType(), pref.name() + " = " + value);
                }
            }
        }
    }

    @Test
    public void invalidValueFallsBackToDefault() {
        GPXEditorPreferences.store().put("searchRadius", "abc");

        Assertions.assertEquals(Integer.valueOf(5000), GPXEditorPreferences.SEARCH_RADIUS.getAsType());
    }
}
