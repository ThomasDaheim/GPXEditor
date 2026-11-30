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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import tf.geo.service.GeoServiceException;
import tf.geo.service.Place;
import tf.geo.service.PlaceDetails;

/**
 * Rows of the "What is here?" window: what the reverse geocoder found, or why it found nothing.
 */
final class PlaceInfo {
    /**
     * One row of the window.
     *
     * @param label label, e.g. "City:"
     * @param value value, e.g. "Meran"
     */
    record Row(String label, String value) {
    }

    private PlaceInfo() {
    }

    /**
     * @param details answer of the reverse geocoder
     * @return Address, Postcode, Locality, City, District, Region, Country in this order - unknown parts left out;
     *         a single "Place:" row if nothing was found
     */
    static List<Row> of(final Optional<PlaceDetails> details) {
        if (details.isEmpty()) {
            return List.of(new Row("Place:", "No place known at this position"));
        }
        final PlaceDetails found = details.get();
        final Place place = found.place();
        final List<Row> rows = new ArrayList<>();
        add(rows, "Address:", found.address());
        add(rows, "Postcode:", found.postcode());
        add(rows, "Locality:", place.sublocation());
        add(rows, "City:", place.city());
        add(rows, "District:", found.district());
        add(rows, "Region:", place.state());
        add(rows, "Country:", place.country());
        return List.copyOf(rows);
    }

    /**
     * @param ex problem of the reverse geocoder
     * @return a single "Error:" row with its message
     */
    static List<Row> of(final GeoServiceException ex) {
        return List.of(new Row("Error:", ex.getMessage()));
    }

    /**
     * @return a single "Error:" row for a position outside of -90..90 / -180..180
     */
    static List<Row> invalidPosition() {
        return List.of(new Row("Error:", "Not a valid position"));
    }

    private static void add(final List<Row> rows, final String label, final String value) {
        if (value != null) {
            rows.add(new Row(label, value));
        }
    }
}
