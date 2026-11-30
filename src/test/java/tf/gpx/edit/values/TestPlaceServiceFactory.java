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
package tf.gpx.edit.values;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tf.geo.service.GeoServiceException;
import tf.geo.service.PlaceService;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.helper.PreferencesTestSupport;

/**
 * Preferences -&gt; reverse geocoder of "What is here?" (plan 2b).
 */
public class TestPlaceServiceFactory {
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
    public void defaultIsMapboxWithMatchingKey() throws GeoServiceException {
        Assertions.assertEquals(PlaceService.MAPBOX, GPXEditorPreferences.PLACE_SERVICE.getAsType());
        GPXEditorPreferences.MATCHING_API_KEY.put("tok");
        Assertions.assertEquals("Mapbox", PlaceServiceFactory.create().name());
    }

    @Test
    public void missingKeyIsConfigurationProblem() {
        final GeoServiceException ex = Assertions.assertThrows(GeoServiceException.class, PlaceServiceFactory::create);
        Assertions.assertEquals(GeoServiceException.Kind.CONFIGURATION, ex.kind());
        Assertions.assertEquals("Please enter your Mapbox access token in the preferences", ex.getMessage());
    }

    @Test
    public void geoNamesWithUser() throws GeoServiceException {
        GPXEditorPreferences.PLACE_SERVICE.put(PlaceService.GEONAMES);
        GPXEditorPreferences.GEONAMES_USERNAME.put("demo");
        GPXEditorPreferences.PLACE_LANGUAGE.put("de");
        Assertions.assertEquals("GeoNames", PlaceServiceFactory.create().name());
        GPXEditorPreferences.GEONAMES_USERNAME.put(" ");
        Assertions.assertEquals(GeoServiceException.Kind.CONFIGURATION,
                Assertions.assertThrows(GeoServiceException.class, PlaceServiceFactory::create).kind());
    }
}
