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

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Labeled;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TablePosition;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableRow;
import javafx.scene.control.TreeTableView;
import me.himanshusoni.gpxparser.modal.Link;
import org.junit.jupiter.api.Assertions;
import org.testfx.api.FxRobot;
import org.testfx.util.WaitForAsyncUtils;
import tf.gpx.edit.algorithms.ExecuteAlgorithm;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.values.LinkTable;
import tf.helper.general.ObjectsHelper;

/**
 * Helpers for the UI tests of undo and redo (plan 5): selecting items of the file list, undo and redo as with ctrl+z and ctrl+y.
 */
final class UndoTestSupport {
    private UndoTestSupport() {
    }

    /**
     * @param robot robot of TestFX
     * @return the list of files with their tracks and routes
     */
    static TreeTableView<GPXMeasurable> fileList(final FxRobot robot) {
        return robot.lookup("#gpxFileListXML").query();
    }

    /**
     * Selects exactly these items in the file list - their parents are expanded.
     *
     * @param robot robot of TestFX
     * @param items items to select in this order
     */
    static void select(final FxRobot robot, final GPXMeasurable... items) {
        robot.interact(() -> {
            final TreeTableView<GPXMeasurable> fileList = fileList(robot);
            final List<TreeItem<GPXMeasurable>> treeItems = List.of(items).stream().map((item) -> find(fileList.getRoot(), item)).toList();
            treeItems.forEach((treeItem) -> {
                for (TreeItem<GPXMeasurable> parent = treeItem.getParent(); parent != null; parent = parent.getParent()) {
                    parent.setExpanded(true);
                }
            });
            fileList.getSelectionModel().clearSelection();
            treeItems.forEach((treeItem) -> fileList.getSelectionModel().select(treeItem));
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static TreeItem<GPXMeasurable> find(final TreeItem<GPXMeasurable> root, final GPXMeasurable item) {
        final TreeItem<GPXMeasurable> result = findOrNull(root, item);
        Assertions.assertNotNull(result, "not in the file list: " + item);
        return result;
    }

    private static TreeItem<GPXMeasurable> findOrNull(final TreeItem<GPXMeasurable> root, final GPXMeasurable item) {
        if (root.getValue() == item) {
            return root;
        }
        for (TreeItem<GPXMeasurable> child : root.getChildren()) {
            final TreeItem<GPXMeasurable> result = findOrNull(child, item);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    /**
     * @param robot robot of TestFX
     * @return texts of all cells shown in the file list and in the list of waypoints
     */
    static List<String> shownTexts(final FxRobot robot) {
        return Stream.concat(robot.lookup(".tree-table-cell").queryAllAs(Labeled.class).stream(), robot.lookup(".table-cell").queryAllAs(Labeled.class).stream()).
                filter(Labeled::isVisible).map(Labeled::getText).filter(Objects::nonNull).toList();
    }

    /**
     * Runs an entry of the context menu of an item in the file list - it has to be shown there.
     *
     * @param robot robot of TestFX
     * @param item item in the file list
     * @param path texts of the menus and the entry
     */
    static void fireMenu(final FxRobot robot, final GPXMeasurable item, final String... path) {
        robot.interact(() -> {
            final TreeTableRow<?> row = robot.lookup((node) -> node instanceof TreeTableRow<?> t && t.getItem() == item).queryAs(TreeTableRow.class);
            List<MenuItem> entries = row.getContextMenu().getItems();
            MenuItem entry = null;
            for (String text : path) {
                entry = entries.stream().filter((t) -> text.equals(t.getText())).findFirst().orElseThrow();
                entries = entry instanceof Menu menu ? menu.getItems() : List.of();
            }
            entry.fire();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    /**
     * Runs an algorithm of the menu for the selected items with "Execute" in its dialog.
     *
     * @param robot robot of TestFX
     * @param menu text of the menu entry
     * @param findOnly true for "Find impacted only"
     * @throws TimeoutException if the dialog isn't shown or closed
     */
    static void runAlgorithm(final FxRobot robot, final String menu, final boolean findOnly) throws TimeoutException {
        final MenuItem entry = robot.lookup((node) -> node instanceof MenuBar).queryAllAs(MenuBar.class).stream()
                .map((bar) -> menuItem(List.copyOf(bar.getMenus()), menu)).filter(Objects::nonNull).findFirst().orElseThrow();
        // a stage - must be created on the JavaFX thread
        final ExecuteAlgorithm dialog = WaitForAsyncUtils.waitForAsyncFx(10000, ExecuteAlgorithm::getInstance);
        // returns only after the dialog is closed
        Platform.runLater(entry::fire);
        WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, dialog::isShowing);
        robot.interact(() -> {
            ((CheckBox) dialog.getScene().getRoot().lookup(".check-box")).setSelected(findOnly);
            dialog.getScene().getRoot().lookupAll(".button").stream()
                    .filter((node) -> node instanceof Button button && "Execute".equals(button.getText()))
                    .map(Button.class::cast).findFirst().orElseThrow().fire();
        });
        WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, () -> !dialog.isShowing());
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static MenuItem menuItem(final List<MenuItem> items, final String text) {
        for (MenuItem item : items) {
            final MenuItem found = text.equals(item.getText()) ? item : (item instanceof Menu menu ? menuItem(menu.getItems(), text) : null);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /**
     * Undo for the selected file - fails if there is nothing to undo.
     *
     * @param robot robot of TestFX
     * @param controller controller of the main window
     */
    static void undo(final FxRobot robot, final GPXEditor controller) {
        robot.interact(() -> Assertions.assertTrue(controller.undoAction(), "undo"));
        WaitForAsyncUtils.waitForFxEvents();
    }

    /**
     * Redo for the selected file - fails if there is nothing to redo.
     *
     * @param robot robot of TestFX
     * @param controller controller of the main window
     */
    static void redo(final FxRobot robot, final GPXEditor controller) {
        robot.interact(() -> Assertions.assertTrue(controller.redoAction(), "redo"));
        WaitForAsyncUtils.waitForFxEvents();
    }

    /**
     * @param parent pane with a table of links
     * @return the table
     */
    static LinkTable linkTable(final Parent parent) {
        return MapTestSupport.fx(() -> parent.lookupAll("*").stream().filter(LinkTable.class::isInstance).map(LinkTable.class::cast).findFirst().orElseThrow());
    }

    /**
     * Edits the text of the only link as the user does it in the table.
     *
     * @param robot robot of the test
     * @param table table with the link
     * @param text new text
     */
    static void editLinkText(final FxRobot robot, final LinkTable table, final String text) {
        robot.interact(() -> {
            final TableColumn<Link, String> column = ObjectsHelper.uncheckedCast(table.getColumns().get(1));
            column.getOnEditCommit().handle(new TableColumn.CellEditEvent<>(table, new TablePosition<>(table, 0, column), TableColumn.editCommitEvent(), text));
        });
    }

    /**
     * @param links links of metadata or a waypoint
     * @return their texts - without the link to GPXEditor that is added when metadata is saved, it has none
     */
    static List<String> texts(final Collection<Link> links) {
        return links.stream().map(Link::getText).filter(Objects::nonNull).toList();
    }
}
