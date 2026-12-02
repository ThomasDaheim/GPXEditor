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
package tf.gpx.edit.main;

import java.lang.management.ManagementFactory;
import javafx.application.Platform;

/**
 * TFE, 20261202: measures the startup (plan 3a, K2) - with -Dgpxeditor.startupTiming=true a line
 * "STARTUP &lt;what&gt; &lt;millis since JVM start&gt;" is written to stdout for "window" (splash gone, main window usable)
 * and "map" (map loaded and initialized). With -Dgpxeditor.startupTiming.exit=true GPXEditor ends after "map" -
 * used by tools/measure-startup.ps1.
 *
 * @author thomas
 */
public final class StartupTiming {
    /**
     * System property that switches the timing on.
     */
    public static final String PROPERTY = "gpxeditor.startupTiming";
    /**
     * System property that ends GPXEditor after the map is loaded.
     */
    public static final String EXIT_PROPERTY = "gpxeditor.startupTiming.exit";
    /**
     * Name of the measuring point "map loaded" - after it GPXEditor might end.
     */
    public static final String MAP = "map";

    private StartupTiming() {
    }

    /**
     * Writes the timing line for a measuring point - only if the timing is switched on.
     *
     * @param what name of the measuring point
     */
    public static void mark(final String what) {
        if (!Boolean.getBoolean(PROPERTY)) {
            return;
        }
        System.out.println(line(what, ManagementFactory.getRuntimeMXBean().getStartTime(), System.currentTimeMillis()));
        if (MAP.equals(what) && Boolean.getBoolean(EXIT_PROPERTY)) {
            Platform.exit();
        }
    }

    /**
     * Formats the timing line.
     *
     * @param what name of the measuring point
     * @param jvmStart start of the JVM in millis
     * @param now current time in millis
     * @return the line "STARTUP &lt;what&gt; &lt;now - jvmStart&gt;"
     */
    static String line(final String what, final long jvmStart, final long now) {
        return "STARTUP " + what + " " + (now - jvmStart);
    }
}
