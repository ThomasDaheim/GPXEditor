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
package tf.gpx.edit.leafletmap;

import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.helper.PreferencesTestSupport;

/**
 * Closing GPXEditor before its map is loaded keeps the stored layer settings (plan 3a, K8) - before, saving asked the
 * map and failed with a NullPointerException.
 */
public class TestMapLayerUsageSave {
    // the base layer and overlay of the stored settings
    private static final MapLayer BASE = MapLayer.OPENTOPOMAP;
    private static final MapLayer OVERLAY = MapLayer.RAILWAY_LINES;

    /**
     * Stored settings: OpenTopoMap shown last, with railways.
     */
    @BeforeEach
    public void storeSettings() {
        PreferencesTestSupport.assumeTestNode();
        GPXEditorPreferences.store().clear();
        GPXEditorPreferences.INITIAL_BASELAYER.put(BASE.getKey());
        GPXEditorPreferences.store().put(MapLayerUsage.prefKeyBaselayerOverlay(BASE, OVERLAY), "true");
        MapLayerUsage.getInstance().loadPreferences(GPXEditorPreferences.store());
    }

    /**
     * Back to the map of GPXEditor.
     */
    @AfterEach
    public void resetState() {
        MapLayerUsage.getInstance().setMapLayerState(null);
    }

    private static String storedOverlay() {
        return GPXEditorPreferences.store().get(MapLayerUsage.prefKeyBaselayerOverlay(BASE, OVERLAY), "");
    }

    /**
     * The map isn't loaded: it isn't asked, the stored values stay.
     */
    @Test
    public void notInitializedKeepsStoredValues() {
        MapLayerUsage.getInstance().setMapLayerState(new MapLayerState() {
            @Override
            public boolean isInitialized() {
                return false;
            }

            @Override
            public String getCurrentBaselayer() {
                throw new IllegalStateException("map not loaded");
            }

            @Override
            public Map<String, Boolean> getOverlaysForBaselayer(final MapLayer base) {
                throw new IllegalStateException("map not loaded");
            }
        });

        Assertions.assertDoesNotThrow(() -> MapLayerUsage.getInstance().savePreferences(GPXEditorPreferences.store()));
        Assertions.assertEquals(BASE.getKey(), GPXEditorPreferences.INITIAL_BASELAYER.getAsString());
        Assertions.assertEquals("true", storedOverlay());
    }

    /**
     * The map is loaded: its current base layer and overlays are stored.
     */
    @Test
    public void initializedTakesMapValues() {
        MapLayerUsage.getInstance().setMapLayerState(new MapLayerState() {
            @Override
            public boolean isInitialized() {
                return true;
            }

            @Override
            public String getCurrentBaselayer() {
                return MapLayer.OPENSTREETMAP.getKey();
            }

            @Override
            public Map<String, Boolean> getOverlaysForBaselayer(final MapLayer base) {
                return BASE.equals(base) ? Map.of(OVERLAY.getName(), false) : Map.of();
            }
        });

        MapLayerUsage.getInstance().savePreferences(GPXEditorPreferences.store());
        Assertions.assertEquals(MapLayer.OPENSTREETMAP.getKey(), GPXEditorPreferences.INITIAL_BASELAYER.getAsString());
        Assertions.assertEquals("false", storedOverlay());
    }
}
