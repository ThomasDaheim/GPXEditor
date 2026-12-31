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

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Control;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.stage.Window;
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
import tf.gpx.edit.items.GPXFile;

/**
 * Shortcuts of the lists and of the menu don't get in each other's way (plan 7).
 */
@Tag("UI")
@ExtendWith(ApplicationExtension.class)
public class ShortcutUiTest {
    private static final String TRACK = """
              <trk><name>T</name><trkseg>
                <trkpt lat="46.50" lon="11.5"/>
                <trkpt lat="46.51" lon="11.5"/>
                <trkpt lat="46.52" lon="11.5"/>
              </trkseg></trk>
            """;
    private static final String GPX = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<gpx version=\"1.1\" creator=\"test\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n" + TRACK + TRACK + "</gpx>\n";

    private GPXEditorManager manager;

    @TempDir
    Path folder;

    @Start
    public void start(final Stage stage) {
        UiTestSupport.preparePreferences();
        manager = UiTestSupport.start(stage);
    }

    @Stop
    public void stop() {
        UiTestSupport.reset(manager);
    }

    private static MenuItem menuItem(final FxRobot robot, final String text) {
        return robot.lookup((node) -> node instanceof MenuBar).queryAllAs(MenuBar.class).stream()
                .flatMap((bar) -> bar.getMenus().stream()).map(Menu::getItems).flatMap(List::stream)
                .filter((item) -> Objects.equals(text, item.getText())).findFirst().orElseThrow();
    }

    private static void confirmDialogs() {
        List.copyOf(Window.getWindows()).stream().map(Window::getScene).filter(Objects::nonNull).map(Scene::getRoot)
                .filter(DialogPane.class::isInstance).map(DialogPane.class::cast)
                .forEach((dialog) -> ((Button) dialog.lookupButton(dialog.getButtonTypes().get(0))).fire());
    }

    /**
     * Presses ctrl (and shift) and a key in a list - the menu entries only note that they were called.
     */
    private static List<String> calledMenus(final FxRobot robot, final Control list, final KeyCode key, final boolean shift, final String... menus) throws TimeoutException {
        final List<String> called = new ArrayList<>();
        final List<MenuItem> items = List.of(menus).stream().map((menu) -> menuItem(robot, menu)).toList();
        final List<EventHandler<ActionEvent>> handlers = items.stream().map(MenuItem::getOnAction).toList();
        robot.interact(() -> items.forEach((item) -> item.setOnAction((event) -> called.add(item.getText()))));
        try {
            final AtomicBoolean done = new AtomicBoolean();
            // not with interact: the file list asks before it deletes
            Platform.runLater(() -> {
                Event.fireEvent(list, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, shift, true, false, false));
                done.set(true);
            });
            WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, () -> {
                robot.interact(ShortcutUiTest::confirmDialogs);
                return done.get();
            });
            WaitForAsyncUtils.waitForFxEvents();
        } finally {
            robot.interact(() -> {
                for (int i = 0; i < items.size(); i++) {
                    items.get(i).setOnAction(handlers.get(i));
                }
            });
        }
        return called;
    }

    @Test
    public void cutInFileListDoesNotExit(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "cut.gpx", GPX);
        UndoTestSupport.select(robot, file.getGPXTracks().get(0));

        Assertions.assertEquals(List.of(), calledMenus(robot, UndoTestSupport.fileList(robot), KeyCode.X, false, "Exit"));
        Assertions.assertEquals(1, file.getGPXTracks().size());
    }

    @Test
    public void cutInWaypointListDoesNotExit(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "cut.gpx", GPX);
        UndoTestSupport.select(robot, file.getGPXTracks().get(0));
        final TableView<?> waypoints = robot.lookup("#gpxTrackList").queryAs(TableView.class);
        robot.interact(() -> waypoints.getSelectionModel().clearAndSelect(0));
        WaitForAsyncUtils.waitForFxEvents();

        Assertions.assertEquals(List.of(), calledMenus(robot, waypoints, KeyCode.X, false, "Exit"));
        Assertions.assertEquals(2, file.getGPXTracks().get(0).getGPXTrackSegments().get(0).getGPXWaypoints().size());
    }

    @Test
    public void mergeAndMatchHaveOwnShortcuts(final FxRobot robot) throws TimeoutException, IOException {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        final GPXFile file = MapTestSupport.loadGpx(robot, controller, folder, "merge.gpx", GPX);
        UndoTestSupport.select(robot, file.getGPXTracks().get(0), file.getGPXTracks().get(1));

        Assertions.assertEquals(List.of("Merge Items"), calledMenus(robot, UndoTestSupport.fileList(robot), KeyCode.M, false, "Merge Items", "Match to path"));
        Assertions.assertEquals(List.of("Match to path"), calledMenus(robot, UndoTestSupport.fileList(robot), KeyCode.M, true, "Merge Items", "Match to path"));
    }
}
