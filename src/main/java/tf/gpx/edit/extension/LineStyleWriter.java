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
package tf.gpx.edit.extension;

import java.util.Locale;
import me.himanshusoni.gpxparser.modal.Extension;
import tf.gpx.edit.extension.KnownExtensionAttributes.KnownAttribute;

/**
 * Writes a line style into the extensions of a track or route: the only place that decides which attributes that are.
 * All values are written consistently for garmin (gpxx:DisplayColor), gpx_style:line and locus map (extensions of line).
 *
 * Widths are device independent pixels everywhere. That is not what gpx_style.xsd says (millimeters) but what locus map
 * and the others do.
 *
 * @author thomas
 */
class LineStyleWriter {
    private static final String NO_COLOR = "000000";
    private static final String LOCUS_TRANSPARENT = "#00000000";
    private static final String LOCUS_UNITS = "PIXELS";

    private final Extension myExtension;
    private final KnownAttribute myGarminColor;

    /**
     * @param extension track or route
     * @param garminColor attribute for the name of the garmin color, different for tracks and routes
     */
    LineStyleWriter(final Extension extension, final KnownAttribute garminColor) {
        myExtension = extension;
        myGarminColor = garminColor;
    }

    /**
     * An exact color in the file stays if the garmin color is the nearest one - it would be rounded otherwise.
     *
     * @param color new color
     * @param opacity opacity of the line, part of the color for locus map
     */
    void writeColor(final GarminColor color, final double opacity) {
        write(myGarminColor, color.name());

        final String fileColor = readColor(myExtension);
        if (GarminColor.Transparent.equals(color)) {
            write(KnownAttribute.color, NO_COLOR);
        } else if (fileColor == null || !color.equals(GarminColor.getGarminColorForHexColor(fileColor))) {
            write(KnownAttribute.color, color.getHexColor());
        }
        writeLocusColor(color, opacity);
    }

    /**
     * @param hexColor exact color as RRGGBB, with or without leading #
     * @param opacity opacity of the line, part of the color for locus map
     */
    void writeHexColor(final String hexColor, final double opacity) {
        final GarminColor color = GarminColor.getGarminColorForHexColor(hexColor);
        write(myGarminColor, color.name());
        write(KnownAttribute.color, hexColor.replace("#", "").substring(0, 6).toUpperCase(Locale.ROOT));
        writeLocusColor(color, opacity);
    }

    /**
     * @param opacity new opacity
     * @param color color of the line, for files without a readable exact color
     */
    void writeOpacity(final double opacity, final GarminColor color) {
        write(KnownAttribute.opacity, Double.toString(opacity));
        writeLocusColor(color, opacity);
    }

    /**
     * @param width new width in pixels
     */
    void writeWidth(final double width) {
        write(KnownAttribute.width, Double.toString(width));
        write(KnownAttribute.lsWidth, Double.toString(width));
        write(KnownAttribute.lsUnits, LOCUS_UNITS);
    }

    /**
     * @param linecap new shape of the ends
     */
    void writeLinecap(final LineStyle.Linecap linecap) {
        write(KnownAttribute.linecap, linecap.toString());
    }

    // #AARRGGBB
    private void writeLocusColor(final GarminColor color, final double opacity) {
        if (GarminColor.Transparent.equals(color)) {
            write(KnownAttribute.lsColorBase, LOCUS_TRANSPARENT);
            return;
        }

        final String fileColor = readColor(myExtension);
        write(KnownAttribute.lsColorBase, String.format(Locale.ROOT, "#%02X%s",
                Math.round(opacity * 255),
                fileColor == null ? color.getHexColor() : fileColor));
    }

    /**
     * @param extension track or route
     * @return exact color of the file as RRGGBB, null if there is none or it isn't readable
     */
    static String readColor(final Extension extension) {
        final String value = KnownExtensionAttributes.getValueForAttribute(extension, KnownAttribute.color);
        if (value == null) {
            return null;
        }
        final String result = value.trim().replaceFirst("^#", "").toUpperCase(Locale.ROOT);
        return result.matches("[0-9A-F]{6}") ? result : null;
    }
        private void write(final KnownAttribute attribute, final String value) {
        KnownExtensionAttributes.setValueForAttribute(myExtension, attribute, value);
    }
}
