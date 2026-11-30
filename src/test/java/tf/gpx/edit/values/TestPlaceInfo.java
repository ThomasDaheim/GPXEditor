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

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tf.geo.service.GeoServiceException;
import tf.geo.service.Place;
import tf.geo.service.PlaceDetails;

/**
 * Rows of the "What is here?" window (plan 2b).
 */
public class TestPlaceInfo {
    @Test
    public void allPartsInOrder() {
        final PlaceDetails details = new PlaceDetails(new Place("IT", "Italien", "Trentino-Südtirol", "Meran", "Obermais"),
                "Laurinstraße 5, 39012 Meran Bozen, Italien", "39012", "Bozen");
        Assertions.assertEquals(List.of(
                new PlaceInfo.Row("Address:", "Laurinstraße 5, 39012 Meran Bozen, Italien"),
                new PlaceInfo.Row("Postcode:", "39012"),
                new PlaceInfo.Row("Locality:", "Obermais"),
                new PlaceInfo.Row("City:", "Meran"),
                new PlaceInfo.Row("District:", "Bozen"),
                new PlaceInfo.Row("Region:", "Trentino-Südtirol"),
                new PlaceInfo.Row("Country:", "Italien")),
                PlaceInfo.of(Optional.of(details)));
    }

    @Test
    public void missingPartsLeftOut() {
        final PlaceDetails details = PlaceDetails.of(new Place("US", "United States", "Utah", null, null));
        Assertions.assertEquals(List.of(new PlaceInfo.Row("Region:", "Utah"), new PlaceInfo.Row("Country:", "United States")),
                PlaceInfo.of(Optional.of(details)));
    }

    @Test
    public void nothingFound() {
        Assertions.assertEquals(List.of(new PlaceInfo.Row("Place:", "No place known at this position")),
                PlaceInfo.of(Optional.empty()));
    }

    @Test
    public void errorShowsMessage() {
        final GeoServiceException ex = new GeoServiceException(GeoServiceException.Kind.CONFIGURATION,
                "Please enter your Mapbox access token in the preferences");
        Assertions.assertEquals(List.of(new PlaceInfo.Row("Error:", "Please enter your Mapbox access token in the preferences")),
                PlaceInfo.of(ex));
        Assertions.assertEquals(List.of(new PlaceInfo.Row("Error:", "Not a valid position")), PlaceInfo.invalidPosition());
    }
}
