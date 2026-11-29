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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeoutException;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableView;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.framework.junit5.Stop;
import org.testfx.util.WaitForAsyncUtils;
import tf.gpx.edit.items.GPXMeasurable;

/**
 * First UI tests of GPXEditor: start of the main window and loading a file - see plan 1
 * (docs/superpowers/plans/2026-11-29-plan-1-fundament.md). Both tests run in the same JVM: the second one uses the
 * GPXEditor started by the first one (see UiTestSupport.start).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class GPXEditorStartUiTest {
    private GPXEditorManager manager;
    private Stage stage;

    @TempDir
    Path tempDir;

    @Start
    public void start(final Stage stage) throws IOException {
        this.stage = stage;
        UiTestSupport.preparePreferences();
        manager = UiTestSupport.start(stage);
    }

    @Stop
    public void stop() {
        UiTestSupport.reset(manager);
    }

    @Test
    public void windowShowsTitle() throws TimeoutException {
        UiTestSupport.waitUntilStarted(manager);

        Assertions.assertEquals("GPX Editor", stage.getTitle());
    }

    @Test
    public void loadedFileAppearsInFileList(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final Path copy = tempDir.resolve("testbasicediting.gpx");
        Files.copy(Path.of("src/test/resources/testbasicediting.gpx"), copy);

        robot.interact(() -> controller.parseAndAddFiles(List.<File>of(copy.toFile())));
        WaitForAsyncUtils.waitForFxEvents();

        final TreeTableView<GPXMeasurable> fileList = robot.lookup("#gpxFileListXML").query();
        final List<TreeItem<GPXMeasurable>> files = fileList.getRoot().getChildren();
        Assertions.assertEquals(1, files.size());
        Assertions.assertTrue(files.get(0).getValue().getName().contains("testbasicediting.gpx"), files.get(0).getValue().getName());
    }
}
