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
package tf.gpx.edit.mapbox;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Reading Mapbox' forward answer without the internet (plan 2b) - the online test stays for the request itself.
 */
public class TestMapboxForwardGeocoding {
    // the example of the Mapbox documentation, reduced to what is read
    private static final String LOS_ANGELES = """
            {"type": "FeatureCollection", "features": [{"type": "Feature", "properties": {
              "feature_type": "place", "name": "Los Angeles",
              "coordinates": {"longitude": -118.254187, "latitude": 34.048051},
              "bbox": [-118.521473, 33.900939, -118.126839, 34.161439]}}]}
            """;

    @Test
    public void readsCenterAndBoundingBox() {
        final ForwardGeocodingResult result = MapboxGeocodingService.getInstance().deserializeForwardResponse(LOS_ANGELES);

        Assertions.assertNotNull(result);
        Assertions.assertEquals(-118.254187, result.getLatLonElev().getLongitude(), 1e-9);
        Assertions.assertEquals(34.048051, result.getLatLonElev().getLatitude(), 1e-9);
        Assertions.assertEquals(-118.521473, result.getBoundingBox().getSouthwest().getLongitude(), 1e-9);
        Assertions.assertEquals(33.900939, result.getBoundingBox().getSouthwest().getLatitude(), 1e-9);
        Assertions.assertEquals(-118.126839, result.getBoundingBox().getNortheast().getLongitude(), 1e-9);
        Assertions.assertEquals(34.161439, result.getBoundingBox().getNortheast().getLatitude(), 1e-9);
    }
}
