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
package tf.gpx.edit.elevation;

import tf.geo.service.SrtmInterpolation;
import tf.gpx.edit.helper.GPXEditorPreferences;

/**
 * Where the SRTM files are and how to read between their grid points - since plan 2a with GeoHelper's
 * SrtmInterpolation instead of the former SRTMDataAverage.
 *
 * @author thomas
 */
public class SRTMDataOptions {
    private SrtmInterpolation interpolation;
    private String dataPath;

    /**
     * Interpolation and folder from the preferences.
     */
    public SRTMDataOptions() {
        this(GPXEditorPreferences.srtmInterpolation(), GPXEditorPreferences.SRTM_DATA_PATH.getAsString());
    }

    /**
     * @param interpolation how to read between the grid points - the folder comes from the preferences
     */
    public SRTMDataOptions(final SrtmInterpolation interpolation) {
        this(interpolation, GPXEditorPreferences.SRTM_DATA_PATH.getAsString());
    }

    /**
     * @param interpolation how to read between the grid points
     * @param path folder of the SRTM files
     */
    public SRTMDataOptions(final SrtmInterpolation interpolation, final String path) {
        this.interpolation = interpolation;
        dataPath = path;
    }

    public SrtmInterpolation getSrtmInterpolation() {
        return interpolation;
    }

    public void setSrtmInterpolation(final SrtmInterpolation value) {
        interpolation = value;
    }

    public String getSRTMDataPath() {
        return dataPath;
    }

    public SRTMDataOptions setSRTMDataPath(final String path) {
        dataPath = path;
        return this;
    }
}