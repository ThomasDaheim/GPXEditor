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

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TreeTableRow;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.PopupWindow;
import javafx.stage.Stage;
import javafx.stage.Window;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.opentest4j.MultipleFailuresError;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.framework.junit5.Stop;
import org.testfx.util.WaitForAsyncUtils;
import tf.gpx.edit.elevation.SRTMDataViewer;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.helper.LatLonElev;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.leafletmap.MapLayer;
import tf.helper.general.ObjectsHelper;

/**
 * Screenshots for the wiki (plan 7) - NOT a test: "gradlew wikiScreenshots" runs it on the screen. It opens a calculated tour
 * (no private track) and saves the main window, the menus and the dialogs as PNG under build/wiki-screenshots/images. The map
 * needs the internet for its tiles, no other service is called.
 */
@Tag("Screenshots")
@ExtendWith(ApplicationExtension.class)
class WikiScreenshots {
    private static final Path OUT = Path.of(System.getProperty("gpxeditor.wikiScreenshots.dir", "build/wiki-screenshots"));
    private static final Path IMAGES = OUT.resolve("images");
    private static final Path SRTM = OUT.resolve("srtm");
    private static final Path TOUR = OUT.resolve("Mount Rainier.gpx");
    private static final String TILE = "N46W122.hgt";
    private static final int WIDTH = 1600;
    private static final int HEIGHT = 950;

    // how to take the picture of a window
    @FunctionalInterface
    private interface Picture {
        BufferedImage of(Scene scene) throws Exception;
    }

    private final List<Throwable> failures = new ArrayList<>();

    private Stage stage;
    private GPXEditorManager manager;

    @BeforeAll
    static void createSample() throws IOException {
        if (Files.exists(OUT)) {
            try (Stream<Path> paths = Files.walk(OUT)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
        Files.createDirectories(IMAGES);
        Files.createDirectories(SRTM);
        Files.copy(Path.of("src", "test", "resources", TILE), SRTM.resolve(TILE));
        WikiSampleTour.write(TOUR, SRTM);
    }

    @Start
    void start(final Stage stage) {
        this.stage = stage;
        UiTestSupport.preparePreferences();
        GPXEditorPreferences.SRTM_DATA_PATH.put(SRTM.toString());
        GPXEditorPreferences.INITIAL_BASELAYER.put(MapLayer.OPENSTREETMAP.getKey());
        GPXEditorPreferences.RECENTWINDOWWIDTH.put(WIDTH);
        GPXEditorPreferences.RECENTWINDOWHEIGTH.put(HEIGHT);
        manager = UiTestSupport.start(stage);
        stage.setX(20);
        stage.setY(20);
        stage.setWidth(WIDTH);
        stage.setHeight(HEIGHT);
    }

    @Stop
    void stop() {
        UiTestSupport.reset(manager);
    }

    @Test
    void takeScreenshots(final FxRobot robot) throws Exception {
        final GPXEditor controller = UiTestSupport.waitUntilStarted(manager);
        robot.interact(() -> controller.parseAndAddFiles(List.of(TOUR.toFile())));
        WaitForAsyncUtils.waitForFxEvents();
        final GPXFile tour = (GPXFile) UndoTestSupport.fileList(robot).getRoot().getChildren().get(0).getValue();
        final GPXTrack[] days = tour.getGPXTracks().toArray(GPXTrack[]::new);
        final GPXWaypoint paradise = tour.getGPXWaypoints().get(0);

        UndoTestSupport.select(robot, days);
        MapTestSupport.js("document.querySelector('[title=\"Show Elevation\"]').click();");
        // no column header or button under the mouse
        robot.moveTo("#statusBox");
        waitForTiles();
        // the labels of the height axis are only complete with the second selection
        UndoTestSupport.select(robot, days[0]);
        pause(1000);
        UndoTestSupport.select(robot, days);
        waitForTiles();
        step(() -> {
            final BufferedImage window = snapshot(stage.getScene());
            save(window, "main-window");
            save(numbered(window, robot.lookup("#menuBar").query(), robot.lookup("#topAnchorPane").query(), robot.lookup("#bottomAnchorPane").query(),
                    robot.lookup("#mapAnchorPane").query(), robot.lookup("#statusBox").query()), "ui-overview");
        });

        // menus
        final MenuBar menuBar = robot.lookup("#menuBar").queryAs(MenuBar.class);
        final Node fileList = robot.lookup("#topAnchorPane").query();
        step(() -> {
            robot.interact(() -> menuBar.getMenus().get(0).show());
            saveWithPopups("file-menu", menuBar, fileList);
            robot.interact(() -> menuBar.getMenus().get(0).hide());
            // the menu bar still shows "File" as selected
            robot.interact(() -> UndoTestSupport.fileList(robot).requestFocus());
        });
        step(() -> {
            UndoTestSupport.select(robot, days[0]);
            final TreeTableRow<?> row = robot.lookup((node) -> node instanceof TreeTableRow<?> t && t.getItem() == days[0]).queryAs(TreeTableRow.class);
            showMenu(robot, row.getContextMenu(), row, 260);
            saveWithPopups("file-tree-menu", fileList);
            robot.interact(row.getContextMenu()::hide);
        });
        step(() -> {
            UndoTestSupport.select(robot, days[0]);
            final TableView<?> waypoints = robot.lookup("#gpxTrackList").queryTableView();
            robot.interact(() -> waypoints.getSelectionModel().selectIndices(3, 4, 5));
            pause(500);
            final TableRow<?> row = robot.lookup((node) -> node instanceof TableRow<?> t && t.getIndex() == 5 && t.isVisible() && t.getTableView() == waypoints)
                    .queryAs(TableRow.class);
            showMenu(robot, row.getContextMenu(), row, 260);
            // "Selected" opens when the mouse is over it
            final Node selected = fx(() -> row.getContextMenu().getScene().getRoot().lookup(".menu-item"));
            robot.interact(() -> Event.fireEvent(selected, new MouseEvent(MouseEvent.MOUSE_ENTERED, 0, 0, 0, 0, MouseButton.NONE, 0,
                    false, false, false, false, false, false, false, true, false, true, null)));
            saveWithPopups("waypoint-menu", robot.lookup("#bottomAnchorPane").query());
            robot.interact(row.getContextMenu()::hide);
            robot.interact(() -> waypoints.getSelectionModel().clearSelection());
        });

        // map
        final Node map = robot.lookup("#mapAnchorPane").query();
        step(() -> {
            UndoTestSupport.select(robot, days);
            waitForTiles();
            final Node webView = MapTestSupport.webView();
            final Point2D point = webView.localToScreen(webView.getBoundsInLocal().getWidth() * 0.35, 220);
            robot.interact(() -> Event.fireEvent(webView, new MouseEvent(MouseEvent.MOUSE_PRESSED, 0, 0, point.getX(), point.getY(), MouseButton.SECONDARY, 1,
                    false, false, false, false, false, false, true, true, false, true, null)));
            saveWithPopups("map-menu", map);
            popups().forEach((popup) -> robot.interact(popup::hide));
        });
        step(() -> {
            MapTestSupport.js("document.querySelector('.leaflet-control-layers').classList.add('leaflet-control-layers-expanded');");
            MapTestSupport.toggleGroup("Topo");
            pause(500);
            save(crop(snapshot(stage.getScene()), map), "map-layers");
            MapTestSupport.js("document.querySelector('.leaflet-control-layers').classList.remove('leaflet-control-layers-expanded');");
        });
        step(() -> {
            GPXEditorPreferences.HEIGHT_CHART_SHOW_SLOPE.put(true);
            GPXEditorPreferences.SHOW_SPEED_CHART.put(true);
            UndoTestSupport.select(robot, days[1]);
            waitForTiles();
            final Menu charts = robot.lookup((node) -> node instanceof MenuBar bar && bar != menuBar).queryAs(MenuBar.class).getMenus().get(0);
            robot.interact(charts::show);
            saveWithPopups("charts", map);
            robot.interact(charts::hide);
        });

        // metadata
        step(() -> {
            UndoTestSupport.select(robot, tour.getGPXMetadata());
            pause(500);
            // only the form, not the empty space below
            final BufferedImage form = crop(snapshot(stage.getScene()), map);
            final Node button = robot.lookup((node) -> node instanceof Button b && "Save Metadata".equals(b.getText())).query();
            final double bottom = fx(() -> button.localToScene(button.getBoundsInLocal()).getMaxY() - map.localToScene(map.getBoundsInLocal()).getMinY());
            save(form.getSubimage(0, 0, form.getWidth(), (int) bottom + 10), "metadata");
        });

        // dialogs
        step(() -> dialog("edit-waypoint", () -> controller.editGPXWaypoints(List.of(paradise)), 500));
        step(() -> {
            UndoTestSupport.select(robot, days[0]);
            final MenuItem lineStyle = item(robot, days[0], "Line style...");
            dialog("line-style", lineStyle::fire, 500);
        });
        step(() -> {
            UndoTestSupport.select(robot, days[1]);
            dialog("statistics", item(menuBar, "Statistics")::fire, 500);
        });
        step(() -> {
            // the break of day 2 would tower above everything else
            UndoTestSupport.select(robot, days[0]);
            dialog("distributions", item(menuBar, "Distributions")::fire, 1000, (scene) -> {
                fx(() -> {
                    final ChoiceBox<String> data = ObjectsHelper.uncheckedCast(scene.getRoot().lookup(".choice-box"));
                    data.setValue(GPXLineItem.GPXLineItemData.Elevation.getDescription());
                    return data;
                });
                pause(500);
                return snapshot(scene);
            });
        });
        step(() -> dialog("srtm-viewer", () -> SRTMDataViewer.getInstance().showGPXLineItemWithSRTMData(days[0]), 4000));
        step(() -> dialog("horizon", () -> controller.showHorizon(
                new LatLonElev(WikiSampleTour.PARADISE.latitude(), WikiSampleTour.PARADISE.longitude())), 6000));

        // preferences - all of it and without the paths of this computer
        GPXEditorPreferences.SRTM_DATA_PATH.put("C:\\Tools\\SRTM");
        GPXEditorPreferences.EXIFTOOL_PATH.put("C:\\Tools\\exiftool.exe");
        GPXEditorPreferences.IMAGE_INFO_PATH.put("C:\\Tools\\ImageInfo");
        GPXEditorPreferences.DEFAULT_IMAGE_PATH.put("C:\\Pictures");
        // as after the installation
        GPXEditorPreferences.HEIGHT_CHART_SHOW_SLOPE.put(false);
        GPXEditorPreferences.SHOW_SPEED_CHART.put(false);
        GPXEditorPreferences.PAN_TO_CURRENTLOCATION_ON_START.put(true);
        step(() -> dialog("preferences", () -> PreferenceEditor.getInstance().editPreferences(), 1000, WikiScreenshots::withoutScrolling));

        if (!failures.isEmpty()) {
            throw new MultipleFailuresError("screenshots", failures);
        }
    }

    // one failed screenshot doesn't stop the others
    private void step(final Executable screenshot) {
        try {
            screenshot.execute();
        } catch (Throwable ex) {
            failures.add(ex);
            Platform.runLater(() -> List.copyOf(Window.getWindows()).stream().filter((window) -> window != stage).forEach(Window::hide));
            WaitForAsyncUtils.waitForFxEvents();
        }
    }

    // opens a window, saves and closes it - "open" might return only after the window is closed
    private void dialog(final String name, final Runnable open, final long millis) throws Exception {
        dialog(name, open, millis, WikiScreenshots::snapshot);
    }

    private void dialog(final String name, final Runnable open, final long millis, final Picture picture) throws Exception {
        final Predicate<Window> isDialog = (window) -> window instanceof Stage && window != stage && window.isShowing();
        Platform.runLater(open);
        WaitForAsyncUtils.waitFor(60, TimeUnit.SECONDS, () -> fx(() -> Window.getWindows().stream().anyMatch(isDialog)));
        pause(millis);
        final Window window = fx(() -> Window.getWindows().stream().filter(isDialog).findFirst().orElseThrow());
        save(picture.of(window.getScene()), name);
        Platform.runLater(window::hide);
        WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, () -> !window.isShowing());
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static MenuItem item(final MenuBar menuBar, final String text) {
        return menuBar.getMenus().stream().flatMap((menu) -> menu.getItems().stream()).filter((item) -> text.equals(item.getText())).findFirst().orElseThrow();
    }

    private static MenuItem item(final FxRobot robot, final GPXMeasurable measurable, final String text) {
        return robot.lookup((node) -> node instanceof TreeTableRow<?> t && t.getItem() == measurable).queryAs(TreeTableRow.class)
                .getContextMenu().getItems().stream().map(MenuItem.class::cast).filter((item) -> text.equals(((MenuItem) item).getText())).findFirst().orElseThrow();
    }

    private static void showMenu(final FxRobot robot, final ContextMenu menu, final Node row, final double x) {
        robot.interact(() -> {
            final Point2D corner = row.localToScreen(x, row.getBoundsInLocal().getHeight());
            menu.show(row, corner.getX(), corner.getY());
        });
    }

    private static <T> T fx(final Callable<T> call) {
        return WaitForAsyncUtils.waitFor(WaitForAsyncUtils.asyncFx(call));
    }

    // until all tiles of the map are there - at most 30 seconds
    private static void waitForTiles() throws InterruptedException {
        pause(1000);
        try {
            WaitForAsyncUtils.waitFor(30, TimeUnit.SECONDS, () -> Boolean.TRUE.equals(MapTestSupport.js(
                    "document.querySelectorAll('.leaflet-tile').length > 0"
                    + " && document.querySelectorAll('.leaflet-tile:not(.leaflet-tile-loaded)').length == 0")));
        } catch (TimeoutException ex) {
            System.err.println("Not all map tiles loaded - the screenshots show the map as it is");
        }
        pause(1000);
    }

    private static void pause(final long millis) throws InterruptedException {
        Thread.sleep(millis);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static BufferedImage snapshot(final Scene scene) {
        return toImage(fx(() -> scene.snapshot(null)));
    }

    private static BufferedImage toImage(final WritableImage image) {
        final int width = (int) image.getWidth();
        final int height = (int) image.getHeight();
        final int[] pixels = new int[width * height];
        image.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        final BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }

    private static List<PopupWindow> popups() {
        return fx(() -> Window.getWindows().stream().filter((window) -> window instanceof PopupWindow && window.isShowing()).map(PopupWindow.class::cast).toList());
    }

    // all of the content of a window with a scroll pane, the buttons below it
    private static BufferedImage withoutScrolling(final Scene scene) {
        final BufferedImage window = snapshot(scene);
        final ScrollPane scrollPane = fx(() -> (ScrollPane) scene.getRoot().lookup(".scroll-pane"));
        final int end = (int) Math.round(fx(() -> scrollPane.localToScene(scrollPane.getBoundsInLocal()).getMaxY()));
        final BufferedImage content = toImage(fx(() -> {
            final SnapshotParameters parameters = new SnapshotParameters();
            parameters.setFill(javafx.scene.paint.Color.TRANSPARENT);
            return scrollPane.getContent().snapshot(parameters, null);
        }));
        final BufferedImage result = new BufferedImage(window.getWidth(), content.getHeight() + window.getHeight() - end, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = result.createGraphics();
        graphics.setColor(new Color(window.getRGB(2, window.getHeight() - 3)));
        graphics.fillRect(0, 0, result.getWidth(), result.getHeight());
        graphics.drawImage(content, 0, 0, null);
        graphics.drawImage(window.getSubimage(0, end, window.getWidth(), window.getHeight() - end), 0, content.getHeight(), null);
        graphics.dispose();
        return result;
    }

    // a menu with its shadow, transparent around it
    private static BufferedImage snapshot(final PopupWindow popup) {
        return toImage(fx(() -> {
            final SnapshotParameters parameters = new SnapshotParameters();
            parameters.setFill(javafx.scene.paint.Color.TRANSPARENT);
            parameters.setViewport(new Rectangle2D(0, 0, popup.getScene().getWidth(), popup.getScene().getHeight()));
            return popup.getScene().getRoot().snapshot(parameters, null);
        }));
    }

    // the part of the main window with these areas, the open menus drawn where they are on the screen - larger if a menu
    // reaches beyond the areas
    private void saveWithPopups(final String name, final Node... areas) throws IOException, InterruptedException {
        pause(500);
        final BufferedImage window = snapshot(stage.getScene());
        int left = window.getWidth();
        int top = window.getHeight();
        int right = 0;
        int bottom = 0;
        for (Node area : areas) {
            final Bounds part = fx(() -> area.localToScene(area.getBoundsInLocal()));
            left = Math.min(left, (int) part.getMinX());
            top = Math.min(top, (int) part.getMinY());
            // the menu bar is as wide as the window - the last area counts
            right = (int) part.getMaxX();
            bottom = Math.max(bottom, (int) part.getMaxY());
        }
        final List<PopupWindow> popups = popups();
        if (popups.isEmpty()) {
            throw new IllegalStateException("no menu open: " + name);
        }
        for (PopupWindow popup : popups) {
            right = Math.max(right, (int) Math.ceil(x(popup) + popup.getWidth()));
            bottom = Math.max(bottom, (int) Math.ceil(y(popup) + popup.getHeight()));
        }
        final BufferedImage result = new BufferedImage(right - left, bottom - top, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = result.createGraphics();
        graphics.drawImage(window, -left, -top, null);
        for (PopupWindow popup : popups) {
            graphics.drawImage(snapshot(popup), x(popup) - left, y(popup) - top, null);
        }
        graphics.dispose();
        save(result, name);
    }

    private int x(final Window popup) {
        return (int) Math.round(popup.getX() - stage.getX() - stage.getScene().getX());
    }

    private int y(final Window popup) {
        return (int) Math.round(popup.getY() - stage.getY() - stage.getScene().getY());
    }

    // a number in the middle of each area
    private static BufferedImage numbered(final BufferedImage image, final Node... areas) {
        final BufferedImage result = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = result.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        for (int i = 0; i < areas.length; i++) {
            final Node area = areas[i];
            final Bounds bounds = fx(() -> area.localToScene(area.getBoundsInLocal()));
            // menu bar and status bar are flat
            final int size = bounds.getHeight() < 60 ? 24 : 64;
            final int x = (int) (bounds.getMinX() + bounds.getWidth() / 2);
            final int y = (int) (bounds.getMinY() + bounds.getHeight() / 2);
            graphics.setColor(new Color(0xC62828));
            graphics.fillOval(x - size / 2, y - size / 2, size, size);
            graphics.setColor(Color.WHITE);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size * 2 / 3));
            final FontMetrics metrics = graphics.getFontMetrics();
            final String number = String.valueOf(i + 1);
            graphics.drawString(number, x - metrics.stringWidth(number) / 2, y + (metrics.getAscent() - metrics.getDescent()) / 2);
        }
        graphics.dispose();
        return result;
    }

    private static BufferedImage crop(final BufferedImage image, final Node area) {
        final Bounds bounds = fx(() -> area.localToScene(area.getBoundsInLocal()));
        final int left = Math.max(0, (int) bounds.getMinX());
        final int top = Math.max(0, (int) bounds.getMinY());
        return image.getSubimage(left, top, Math.min((int) bounds.getWidth(), image.getWidth() - left), Math.min((int) bounds.getHeight(), image.getHeight() - top));
    }

    private static void save(final BufferedImage image, final String name) throws IOException {
        ImageIO.write(image, "png", IMAGES.resolve(name + ".png").toFile());
    }
}
