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
package tf.gpx.edit.elevation;

import java.io.File;
import java.util.List;
import java.util.concurrent.Callable;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

/**
 * Elevation -&gt; Show SRTM data opens the 3D view of the chosen tiles - user finding at the check of plan 2a: no window
 * since 2024-01 (the view stopped when there were no GPX lines to draw).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class SrtmViewerUiTest {
    @Start
    public void start(final Stage stage) {
        stage.show();
    }

    private static <T> T onFx(final Callable<T> callable) {
        return WaitForAsyncUtils.waitFor(WaitForAsyncUtils.asyncFx(callable));
    }

    @Test
    public void srtmFileWithoutGpxIsShown() {
        // the 3D view needs SCENE3D - Monocle (uiTest without screen) doesn't have it and blocks in the view: only on the
        // screen (uiTestScreen)
        Assumptions.assumeTrue(Platform.isSupported(ConditionalFeature.SCENE3D), "3D view needs a screen - run uiTestScreen");
        onFx(() -> {
            SRTMDataViewer_fxyz3d.getInstance().showSRTMData(List.of(new File("src/test/resources/N27E086.hgt")));
            return null;
        });
        WaitForAsyncUtils.waitForFxEvents();

        final List<Stage> viewers = onFx(() -> Window.getWindows().stream()
                .filter(window -> window instanceof Stage stage && stage.isShowing() && String.valueOf(stage.getTitle()).contains("N27E086.hgt"))
                .map(window -> (Stage) window).toList());
        Assertions.assertEquals(1, viewers.size());
        onFx(() -> {
            viewers.get(0).close();
            return null;
        });
    }
}
