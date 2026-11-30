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
import java.util.Objects;
import java.util.concurrent.Callable;
import javafx.application.HostServices;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.stage.Modality;
import jfxtras.styles.jmetro.JMetro;
import jfxtras.styles.jmetro.Style;
import tf.geo.LatLon;
import tf.geo.service.GeoServiceException;
import tf.geo.service.ReverseGeocoder;
import tf.gpx.edit.helper.LatLonElev;
import tf.helper.javafx.AbstractStage;

/**
 * Shows the info available for a latlon
 * based on reverse geocoding
 *
 * TFE, 20261130: via GeoHelper's reverse geocoder (Mapbox or GeoNames, as chosen in the preferences) - plan 2b
 *
 * @author thomas
 */
public class LatLonInfoViewer extends AbstractStage {
    // this is a singleton for everyones use
    // http://www.javaworld.com/article/2073352/core-java/simply-singleton.html
    private final static LatLonInfoViewer INSTANCE = new LatLonInfoViewer();

    // the service as chosen in the preferences - tests use a fake
    private Callable<ReverseGeocoder> geocoderFactory = PlaceServiceFactory::create;

    // host services from main application
    private HostServices myHostServices;

    private LatLonInfoViewer() {
        super();
        // Exists only to defeat instantiation.

        (new JMetro(Style.LIGHT)).setScene(getScene());
        getScene().getStylesheets().add(LatLonInfoViewer.class.getResource("/GPXEditor.min.css").toExternalForm());

        // create new scene
        setTitle("Info for coordinate");
        initModality(Modality.WINDOW_MODAL);

        initViewer(List.of());
    }

    public static LatLonInfoViewer getInstance() {
        return INSTANCE;
    }

    /**
     * @param factory builds the reverse geocoder for each lookup
     */
    void setGeocoderFactory(final Callable<ReverseGeocoder> factory) {
        geocoderFactory = Objects.requireNonNull(factory);
    }

    private void initViewer(final List<PlaceInfo.Row> rows) {
        // remove anything from previous calls
        getGridPane().getChildren().clear();

        int rowNum = 0;
        for (PlaceInfo.Row row : rows) {
            final Label label = new Label(row.label());
            getGridPane().add(label, 0, rowNum);
            GridPane.setMargin(label, INSET_TOP);

            final Label value = new Label(row.value());
            value.setWrapText(true);
            getGridPane().add(value, 1, rowNum);
            GridPane.setMargin(value, INSET_TOP);

            rowNum++;
        }

        // done here
        final Button OKButton = new Button("OK");
        OKButton.setOnAction((ActionEvent event) -> {
            close();
        });
        setActionAccelerator(OKButton);
        getGridPane().add(OKButton, 0, rowNum, 1, 1);
        GridPane.setMargin(OKButton, INSET_TOP_BOTTOM);

        // goto cancel
        final Button cancelBtn = new Button("Cancel");
        cancelBtn.setOnAction((ActionEvent arg0) -> {
            close();
        });
        getGridPane().add(cancelBtn, 1, rowNum, 1, 1);
        setCancelAccelerator(cancelBtn);
        GridPane.setMargin(cancelBtn, INSET_TOP_BOTTOM);
   }

    public void show(final HostServices hostServices, final LatLonElev latlonelev) {
        setLatLon(hostServices, latlonelev);

        showAndWait();
    }

    public void setLatLon(final HostServices hostServices, final LatLonElev latlonelev) {
        myHostServices = hostServices;

        if (latlonelev != null) {
            setTitle(latlonelev.toString());
        } else {
            setTitle("No waypoint given");
        }
        initViewer(lookUp(latlonelev));
    }

    // one request to the service - a problem becomes a row of the window
    private List<PlaceInfo.Row> lookUp(final LatLonElev latlonelev) {
        final LatLon position;
        try {
            position = new LatLon(latlonelev.getLatitude(), latlonelev.getLongitude());
        } catch (IllegalArgumentException | NullPointerException ex) {
            return PlaceInfo.invalidPosition();
        }
        try {
            return PlaceInfo.of(geocoderFactory.call().details(position));
        } catch (GeoServiceException ex) {
            return PlaceInfo.of(ex);
        } catch (Exception ex) {
            return PlaceInfo.of(new GeoServiceException(GeoServiceException.Kind.FAILED, String.valueOf(ex.getMessage()), ex));
        }
    }

    public static boolean isCompleteCode(final KeyCode code) {
        return isSaveCode(code) || isCancelCode(code);
    }

    public static boolean isSaveCode(final KeyCode code) {
        return KeyCode.ACCEPT.equals(code);
    }

    public static boolean isCancelCode(final KeyCode code) {
        return KeyCode.ESCAPE.equals(code);
    }
}
