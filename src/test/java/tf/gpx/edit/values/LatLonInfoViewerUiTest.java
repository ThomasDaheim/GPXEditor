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

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import tf.geo.LatLon;
import tf.geo.service.GeoServiceException;
import tf.geo.service.Place;
import tf.geo.service.PlaceDetails;
import tf.geo.service.ReverseGeocoder;
import tf.gpx.edit.helper.LatLonElev;

/**
 * "What is here?" shows the rows of the place of GeoHelper's reverse geocoder - or the problem (plan 2b).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class LatLonInfoViewerUiTest {
    private static final PlaceDetails MERAN = new PlaceDetails(new Place("IT", "Italien", "Trentino-Südtirol", "Meran", "Obermais"),
            "Laurinstraße 5, 39012 Meran Bozen, Italien", "39012", null);

    @Start
    public void start(final Stage stage) {
        stage.show();
    }

    @AfterEach
    public void defaultFactory() {
        onFx(() -> {
            LatLonInfoViewer.getInstance().setGeocoderFactory(PlaceServiceFactory::create);
            return null;
        });
    }

    private static <T> T onFx(final Callable<T> callable) {
        return WaitForAsyncUtils.waitFor(WaitForAsyncUtils.asyncFx(callable));
    }

    private static ReverseGeocoder answering(final Optional<PlaceDetails> answer) {
        return new ReverseGeocoder() {
            @Override
            public Optional<Place> reverse(final LatLon position) {
                return answer.map(PlaceDetails::place);
            }

            @Override
            public Optional<PlaceDetails> details(final LatLon position) {
                return answer;
            }

            @Override
            public Duration minRequestInterval() {
                return Duration.ZERO;
            }

            @Override
            public String name() {
                return "Fake";
            }
        };
    }

    // texts of all labels of the window in the order they were added - label, value, label, value, ...
    private static List<String> shownTexts(final Callable<ReverseGeocoder> factory, final LatLonElev position) {
        return onFx(() -> {
            final LatLonInfoViewer viewer = LatLonInfoViewer.getInstance();
            viewer.setGeocoderFactory(factory);
            viewer.setLatLon(null, position);
            return viewer.getGridPane().getChildren().stream()
                    .filter(node -> node instanceof Label)
                    .map(node -> ((Label) node).getText())
                    .toList();
        });
    }

    @Test
    public void showsRowsOfThePlace() {
        Assertions.assertEquals(List.of(
                "Address:", "Laurinstraße 5, 39012 Meran Bozen, Italien",
                "Postcode:", "39012",
                "Locality:", "Obermais",
                "City:", "Meran",
                "Region:", "Trentino-Südtirol",
                "Country:", "Italien"),
                shownTexts(() -> answering(Optional.of(MERAN)), new LatLonElev(46.67, 11.16)));
    }

    @Test
    public void showsErrorOfTheService() {
        Assertions.assertEquals(List.of("Error:", "Please enter your Mapbox access token in the preferences"),
                shownTexts(() -> {
                    throw new GeoServiceException(GeoServiceException.Kind.CONFIGURATION,
                            "Please enter your Mapbox access token in the preferences");
                }, new LatLonElev(46.67, 11.16)));
    }

    @Test
    public void invalidPositionShowsError() {
        Assertions.assertEquals(List.of("Error:", "Not a valid position"),
                shownTexts(() -> answering(Optional.of(MERAN)), new LatLonElev(95.0, 11.16)));
    }

    @Test
    public void nothingFoundShowsIt() {
        Assertions.assertEquals(List.of("Place:", "No place known at this position"),
                shownTexts(() -> answering(Optional.empty()), new LatLonElev(0.0, -30.0)));
    }
}
