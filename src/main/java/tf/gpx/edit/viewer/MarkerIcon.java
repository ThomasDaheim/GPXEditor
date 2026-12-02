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
package tf.gpx.edit.viewer;

/**
 * A PNG of GPXEditor's resources usable as icon of a marker.
 * TFE, 20261202: no IMarker anymore - colour markers are GeoHelper's MarkerColor (plan 3b).
 *
 * @author Unterwegs
 */
public class MarkerIcon {
    // name of the marker = name of the png file
    private final String markerName;
    // fulll path to the png file
    private final String markerPath;
    // js compatible name of the marker name
    private final String iconJSName;
    // lazy loading of actual base64 string upon access
    private String iconBase64 = "";
    // TFE, 20261202: "available in leaflet" is known by GeoHelper per map page (plan 3b)

    private MarkerIcon() {
        super();
        
        markerName = null;
        markerPath = null;
        iconJSName = null;
    }

    MarkerIcon(final String marker, final String path, final String icon) {
        markerName = marker;
        markerPath = path;
        iconJSName = icon;
    }

    public String getMarkerName() {
        return markerName;
    }   

    public String getMarkerPath() {
        return markerPath;
    }   

    public String getGroupName() {
        // this assumes that all path names are of the form "XXX-GroupName"
        return markerPath.split("-")[1];
    }   

    /**
     * @return JavaScript compatible name of the icon - same as {@link #getIconJSName()}
     */
    public String getIconName() {
        return iconJSName;
    }
    
    public String getIconJSName() {
        return iconJSName;
    }
    
    public String getIconBase64() {
        return iconBase64;
    }
    
    public void setIconBase64(final String base64) {
        iconBase64 = base64;
    }
}
