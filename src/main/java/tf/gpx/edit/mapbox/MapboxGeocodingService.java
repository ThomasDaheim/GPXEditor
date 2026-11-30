/*
 *  Copyright (c) 2014ff Thomas Feuster
 *  All rights reserved.
 *  
 *  Redistribution and use in source and binary forms, with or without
 *  modification, are permitted provided that the following conditions
 *  1. Redistributions of source code must retain the above copyright
 *     notice, this list of conditions and the following disclaimer.
 *  2. Redistributions in binary form must reproduce the above copyright
 *     notice, this list of conditions and the following disclaimer in the
 *     documentation and/or other materials provided with the distribution.
 *  3. The name of the author may not be used to endorse or promote products
 *     derived from this software without specific prior written permission.
 *  
 *  THIS SOFTWARE IS PROVIDED BY THE AUTHOR ``AS IS'' AND ANY EXPRESS OR
 *  IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES
 *  OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 *  IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY DIRECT, INDIRECT,
 *  INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 *  NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
 *  DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
 *  THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 *  (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF
 *  THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package tf.gpx.edit.mapbox;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.util.logging.Level;
import java.util.logging.Logger;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.helper.LatLonElev;
import tf.gpx.edit.leafletmap.BoundingBox;

/**
 * Use MapboxGeocodingService for forward geocoding.
 * 
 * TFE, 20261130: reverse geocoding ("What is here?") is done via GeoHelper's reverse geocoders - plan 2b
 * 
 * See https://docs.mapbox.com/api/search/geocoding/
 * 
 * @author thomas
 */
public class MapboxGeocodingService {
    private final static MapboxGeocodingService INSTANCE = new MapboxGeocodingService();
    
    private final static String SERVICE_URL = "https://api.mapbox.com/search/geocode/v6";
    private final static String FORWARD_REQUEST_SUFFIX = "forward?q={search_text}&limit=1&access_token=";
    private final static String FORWARD_REQUEST_PARAM1 = "{search_text}";
    
    private final static String NODE_LATITUDE = "$.features[0].properties.coordinates.latitude";
    private final static String NODE_LONGITUDE = "$.features[0].properties.coordinates.longitude";
    private final static String NODE_BBOX = "$.features[0].properties.bbox";


    private static final HttpClient client = HttpClient.newHttpClient();
    private String API_KEY = GPXEditorPreferences.MATCHING_API_KEY.getAsType();

    private MapboxGeocodingService() {
//        Logger.getLogger("com.jayway.jsonpath.internal.path.CompiledPath").setLevel(Level.WARNING);
    }

    public static MapboxGeocodingService getInstance() {
        return INSTANCE;
    }

    public ForwardGeocodingResult forwardGeocoding(final String location) {
        API_KEY = GPXEditorPreferences.MATCHING_API_KEY.getAsType();
        
        if (!location.isEmpty()) {
            return deserializeForwardResponse(httpGetResponse(SERVICE_URL, buildForwardRequest(location)));
        } else {
            return null;
        }
    }
    
    private String buildForwardRequest(final String location) {
        return FORWARD_REQUEST_SUFFIX.replace(FORWARD_REQUEST_PARAM1, URLEncoder.encode(location, StandardCharsets.UTF_8)) + API_KEY;
    }
    
    // package visible for the offline test of the parser (plan 2b)
    ForwardGeocodingResult deserializeForwardResponse(final String response) {
        // initialize with existing values - in case response is empty / incorrect
        ForwardGeocodingResult result = null;
        
        if (!response.isEmpty()) {
            try {
                final DocumentContext jsonContext = JsonPath.parse(response);

                // lat & lon first
                Double latitude = jsonContext.read(NODE_LATITUDE);
                Double longitude = jsonContext.read(NODE_LONGITUDE);
                LatLonElev latlon = new LatLonElev(latitude, longitude);
                
                // and now the bounding box - first sw, then ne
                latitude = jsonContext.read(NODE_BBOX + "[1]");
                longitude = jsonContext.read(NODE_BBOX + "[0]");
                LatLonElev sw = new LatLonElev(latitude, longitude);

                latitude = jsonContext.read(NODE_BBOX + "[3]");
                longitude = jsonContext.read(NODE_BBOX + "[2]");
                LatLonElev ne = new LatLonElev(latitude, longitude);
                
                result = new ForwardGeocodingResult(latlon, new BoundingBox(sw, ne));
            } catch(InvalidPathException ex) {
                Logger.getLogger(MapboxGeocodingService.class.getName()).log(Level.SEVERE, null, ex);
            }
        }
        
        return result;
    }

    private String httpGetResponse(final String url, final String request) {
        String result = "";
        
        final HttpRequest requestGET = HttpRequest.newBuilder()
              .uri(URI.create(url + "/" + request))
              .build();
        
        try {
            final HttpResponse<String> response = client.send(requestGET, HttpResponse.BodyHandlers.ofString());
            if (200 == response.statusCode()) {
                result = response.body();
            } else {
                Logger.getLogger(MapboxGeocodingService.class.getName()).log(Level.SEVERE, 
                        "MapboxMatchingService returned: {0}, {1}", new Object[]{response.statusCode(), response.body()});
            }
        } catch (IOException | InterruptedException ex) {
            Logger.getLogger(MapboxGeocodingService.class.getName()).log(Level.SEVERE, null, ex);
        }
        
        return result;
    }

//    Example forward response    
//    {
//	"type": "FeatureCollection",
//	"features": [
//		{
//			"type": "Feature",
//			"id": "dXJuOm1ieHBsYzpDM2ZvN0E",
//			"geometry": {
//				"type": "Point",
//				"coordinates": [
//					-118.254187,
//					34.048051
//				]
//			},
//			"properties": {
//				"mapbox_id": "dXJuOm1ieHBsYzpDM2ZvN0E",
//				"feature_type": "place",
//				"full_address": "Los Angeles, California, United States",
//				"name": "Los Angeles",
//				"name_preferred": "Los Angeles",
//				"coordinates": {
//					"longitude": -118.254187,
//					"latitude": 34.048051
//				},
//				"place_formatted": "California, United States",
//				"bbox": [
//					-118.52144,
//					33.900939,
//					-118.126839,
//					34.161439
//				],
//				"context": {
//					"district": {
//						"mapbox_id": "dXJuOm1ieHBsYzoxbWJz",
//						"name": "Los Angeles County",
//						"wikidata_id": "Q104994"
//					},
//					"region": {
//						"mapbox_id": "dXJuOm1ieHBsYzpCbVRz",
//						"name": "California",
//						"wikidata_id": "Q99",
//						"region_code": "CA",
//						"region_code_full": "US-CA"
//					},
//					"country": {
//						"mapbox_id": "dXJuOm1ieHBsYzpJdXc",
//						"name": "United States",
//						"wikidata_id": "Q30",
//						"country_code": "US",
//						"country_code_alpha_3": "USA"
//					},
//					"place": {
//						"mapbox_id": "dXJuOm1ieHBsYzpDM2ZvN0E",
//						"name": "Los Angeles",
//						"wikidata_id": "Q65"
//					}
//				}
//			}
//		}
//	],
//	"attribution": "NOTICE: © 2026 Mapbox and its suppliers. All rights reserved. Use of this data is subject to the Mapbox Terms of Service (https://www.mapbox.com/about/maps/). This response and the information it contains may not be retained."
//}
    
}
