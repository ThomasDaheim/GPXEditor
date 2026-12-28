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

import java.awt.image.RenderedImage;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javafx.application.HostServices;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.css.PseudoClass;
import javafx.embed.swing.SwingFXUtils;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.TreeTableView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.DragEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javax.imageio.ImageIO;
import me.himanshusoni.gpxparser.modal.Metadata;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.ArrayUtils;
import tf.exiftool.ExifToolLocator;
import tf.gpx.edit.actions.ChangeListsAction;
import tf.gpx.edit.actions.ChangeMetadataAction;
import tf.gpx.edit.actions.ChangeWaypointsAction;
import tf.gpx.edit.actions.ConvertMeasurableAction;
import tf.gpx.edit.actions.DeleteWaypointsAction;
import tf.gpx.edit.actions.FileLists;
import tf.gpx.edit.actions.GPXLineItemAction.LineItemAction;
import tf.gpx.edit.actions.InsertWaypointsAction;
import tf.gpx.edit.actions.InvertMeasurablesAction;
import tf.gpx.edit.actions.InvertSelectedWaypointsAction;
import tf.gpx.edit.actions.MergeFilesAction;
import tf.gpx.edit.actions.RenameAction;
import tf.gpx.edit.actions.UpdateInformation;
import tf.gpx.edit.actions.UpdateLineItemInformationAction;
import tf.gpx.edit.actions.UpdateLineStyleAction;
import tf.gpx.edit.actions.UpdateWaypointLatLonElevAction;
import tf.gpx.edit.algorithms.EarthGeometry;
import tf.gpx.edit.algorithms.ExecuteAlgorithm;
import tf.gpx.edit.algorithms.GarminCrapFilter;
import tf.gpx.edit.algorithms.InterpolationParameter;
import tf.gpx.edit.algorithms.WaypointClustering;
import tf.gpx.edit.algorithms.WaypointInterpolation;
import tf.gpx.edit.algorithms.reducer.WaypointReduction;
import tf.gpx.edit.elevation.AssignElevation;
import tf.gpx.edit.elevation.FindElevation;
import tf.gpx.edit.elevation.SRTMDataViewer;
import tf.gpx.edit.extension.LineStyle;
import tf.gpx.edit.helper.GPXEditorParameters;
import tf.gpx.edit.helper.GPXEditorPreferences;
import tf.gpx.edit.helper.GPXFileHelper;
import tf.gpx.edit.helper.GPXListHelper;
import tf.gpx.edit.helper.GPXMeasurableView;
import tf.gpx.edit.helper.GPXStructureHelper;
import tf.gpx.edit.helper.GPXWaypointNeighbours;
import tf.gpx.edit.helper.GPXWaypointView;
import tf.gpx.edit.helper.LatLonElev;
import tf.gpx.edit.helper.LocationHelper;
import tf.gpx.edit.helper.TaskExecutor;
import tf.gpx.edit.helper.TimeZoneProvider;
import tf.gpx.edit.helper.WaypointValues;
import tf.gpx.edit.image.ImageProvider;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.items.GPXLineItem.GPXLineItemType;
import tf.gpx.edit.items.GPXLineItemHelper;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXMetadata;
import tf.gpx.edit.items.GPXRoute;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXTrackSegment;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.leafletmap.IGeoCoordinate;
import tf.gpx.edit.leafletmap.MapLayerUsage;
import tf.gpx.edit.panorama.PanoramaViewer;
import tf.gpx.edit.values.DistributionViewer;
import tf.gpx.edit.values.EditGPXMetadata;
import tf.gpx.edit.values.EditGPXWaypoints;
import tf.gpx.edit.values.EditLineStyle;
import tf.gpx.edit.values.EditSplitValues;
import tf.gpx.edit.values.InterpolateGPXWaypoints;
import tf.gpx.edit.values.SplitValue;
import tf.gpx.edit.values.StatisticsViewer;
import tf.gpx.edit.viewer.GPXTrackviewer;
import tf.gpx.edit.viewer.TrackMap;
import tf.helper.doundo.DoUndoActionList;
import tf.helper.doundo.DoUndoManager;
import tf.helper.doundo.IDoUndoAction;
import tf.helper.general.ObjectsHelper;
import tf.helper.javafx.AboutMenu;
import tf.helper.javafx.ShowAlerts;
import tf.helper.javafx.UsefulKeyCodes;

/**
 *
 * @author Thomas
 */
public class GPXEditor implements Initializable {
    public static final Integer[] NO_INTS = new Integer[0];
    
    public final static double TINY_WIDTH = 35.0;
    public final static double SMALL_WIDTH = 50.0;
    public final static double NORMAL_WIDTH = 70.0;
    public final static double LARGE_WIDTH = 185.0;

    public static enum MergeDeleteItems {
        MERGE,
        DELETE
    }

    public static enum ProcessType {
        FIXING(null, true),
        SMOOTHING(null, false),
        REDUCING(null, true),
        MATCHING(null, false),
        FINDING(ExecuteAlgorithm.ExecutionLevel.ITEMS, false);
        
        private final ExecuteAlgorithm.ExecutionLevel execLevel;
        private final boolean withFindOption;
        
        private ProcessType(final ExecuteAlgorithm.ExecutionLevel level, final boolean opt) {
            execLevel = level;
            withFindOption = opt;
        }
        
        public ExecuteAlgorithm.ExecutionLevel getExecutionLevel() {
            return execLevel;
        }

        public boolean withFindOption() {
            return withFindOption;
        }
    }

    private static enum MoveUpDown {
        UP,
        DOWN
    }
    
    public static enum RelativePosition {
        ABOVE,
        BELOW
    }

    public static enum RelativePositionPseudoClass {
        ABOVE(PseudoClass.getPseudoClass("drop-target-above")),
        BELOW(PseudoClass.getPseudoClass("drop-target-below"));
        
        private final PseudoClass myPseudoClass;
        
        RelativePositionPseudoClass(final PseudoClass pseudoClass) {
            myPseudoClass = pseudoClass;
        }
        
        public PseudoClass getPseudoClass() {
            return myPseudoClass;
        }
        
        public static PseudoClass getPseudoClassForRelativePosition(final GPXEditor.RelativePosition relativePosition) {
            if (GPXEditor.RelativePosition.ABOVE.equals(relativePosition)) {
                return RelativePositionPseudoClass.ABOVE.getPseudoClass();
            } else {
                return RelativePositionPseudoClass.BELOW.getPseudoClass();
            }
        }
    }
    
    private ListChangeListener<GPXWaypoint> gpxWaypointSelectionListener;
//    private ChangeListener<TreeItem<GPXLineItem>> gpxFileListSelectedItemListener;
    private ListChangeListener<TreeItem<GPXMeasurable>> gpxFileListSelectionListener;

    private final SimpleBooleanProperty cntrlPressedProperty = new SimpleBooleanProperty(false);
    
    private boolean useTransactions = true;
    
    @FXML
    private MenuItem exportFileMenu;
    @FXML
    private MenuItem importFileMenu;
    @FXML
    private MenuItem newFileMenu;
    @FXML
    private MenuItem showSRTMDataMenu;
    @FXML
    private Menu assignElevationMenu;
    @FXML
    private MenuItem assignElevationTracksMenu;
    @FXML
    private MenuItem assignElevationFilesMenu;
    @FXML
    private Menu recentFilesMenu;
    @FXML
    private AnchorPane leftAnchorPane;
    @FXML
    private AnchorPane rightAnchorPane;
    @FXML
    private BorderPane borderPane;
    @FXML
    private MenuBar menuBar;
    @FXML
    private MenuItem closeFileMenu;
    @FXML
    private MenuItem exitFileMenu;
    @FXML
    private MenuItem fixMenu;
    @FXML
    private MenuItem reduceMenu;
    @FXML
    private MenuItem smoothenMenu;
    @FXML
    private MenuItem stationariesMenu;
    @FXML
    private MenuItem matchMenu;
    @FXML
    private MenuItem mergeItemsMenu;
    @FXML
    private MenuItem addFileMenu;
    @FXML
    private HBox statusBox;
    @FXML
    private MenuItem clearFileMenu;
    @FXML
    private MenuItem gotoCoordinate;
    @FXML
    private MenuItem saveMapMenu;
    @FXML
    private MenuItem switchMapMenu;
    @FXML
    private TreeTableView<GPXMeasurable> gpxFileListXML;
    private GPXMeasurableView gpxFileList = null;
    @FXML
    private TreeTableColumn<GPXMeasurable, String> idGPXCol;
    @FXML
    private TreeTableColumn<GPXMeasurable, String> typeGPXCol;
    @FXML
    private TreeTableColumn<GPXMeasurable, String> nameGPXCol;
    @FXML
    private TreeTableColumn<GPXMeasurable, Date> startGPXCol;
    @FXML
    private TreeTableColumn<GPXMeasurable, String> durationGPXCol;
    @FXML
    private TreeTableColumn<GPXMeasurable, String> lengthGPXCol;
    @FXML
    private TreeTableColumn<GPXMeasurable, String> speedGPXCol;
    @FXML
    private TreeTableColumn<GPXMeasurable, String> cumAccGPXCol;
    @FXML
    private TreeTableColumn<GPXMeasurable, String> cumDescGPXCol;
    @FXML
    private TableColumn<GPXWaypoint, String> idTrackCol;
    @FXML
    private TableColumn<GPXWaypoint, String> posTrackCol;
    @FXML
    private TableView<GPXWaypoint> gpxWaypointsXML;
    private GPXWaypointView gpxWaypoints = null;
    @FXML
    private SplitPane splitPane;
    @FXML
    private SplitPane trackSplitPane;
    @FXML
    private AnchorPane topAnchorPane;
    @FXML
    private AnchorPane bottomAnchorPane;
    @FXML
    private TableColumn<GPXWaypoint, String> typeTrackCol;
    @FXML
    private TableColumn<GPXWaypoint, Date> dateTrackCol;
    @FXML
    private TableColumn<GPXWaypoint, String> nameTrackCol;
    @FXML
    private TableColumn<GPXWaypoint, String> durationTrackCol;
    @FXML
    private TableColumn<GPXWaypoint, String> speedTrackCol;
    @FXML
    private TableColumn<GPXWaypoint, String> heightTrackCol;
    @FXML
    private TableColumn<GPXWaypoint, String> heightDiffTrackCol;
    @FXML
    private TableColumn<GPXWaypoint, String> slopeTrackCol;
    @FXML
    private TableColumn<?, ?> distTrackCol;
    @FXML
    private MenuItem preferencesMenu;
    @FXML
    private MenuItem saveAllFilesMenu;
    @FXML
    private MenuItem mergeFilesMenu;
    @FXML
    private TreeTableColumn<GPXLineItem, String> noItemsGPXCol;
    @FXML
    private MenuItem deleteItemsMenu;
    @FXML
    private AnchorPane mapAnchorPane;
    @FXML
    private MenuItem distributionsMenu;
    @FXML
    private MenuItem downloadSRTMDataMenu;
    @FXML
    private MenuItem invertItemsMenu;
    @FXML
    private MenuItem statisticsMenu;
    @FXML
    private TreeTableColumn<GPXLineItem, Boolean> extGPXCol;
    @FXML
    private TableColumn<GPXWaypoint, Boolean> extTrackCol;
    @FXML
    private Menu helpMenu;
    @FXML
    private MenuItem onlineHelpMenu;
    @FXML
    private MenuItem elevationForCoordinateMenu;
    @FXML
    private MenuItem showHorizonMenu;
    
    public GPXEditor() {
        super();
    }
    
    public GPXEditor(final boolean transactions) {
        super();
        
        useTransactions = transactions;
    }
    
    @Override
    public void initialize(URL location, ResourceBundle resources) {
            // if we don't have a center, use the one from IP location
        if (GPXEditorParameters.getInstance().getMapCenter() == null) {
            if (GPXEditorPreferences.PAN_TO_CURRENTLOCATION_ON_START.getAsType()) {
                // TFE, 20251228: added option to use current location as staring point for the map - needs to be setup before the TrackMap is used initially
                GPXEditorParameters.getInstance().setMapCenter(LocationHelper.getInstance().getLocationFromPublicIP());
            } else {
                GPXEditorParameters.getInstance().setMapCenter(LocationHelper.getInstance().getDefaultLocation());
            }
        }
        
        // TFE, 20200713: needs to happen before map gets loaded
        // TFE, 20220402: do as first thing since leaflet rendering takes some time and every millisecond helps
        MapLayerUsage.getInstance().loadPreferences(GPXEditorPreferences.store());
        TrackMap.getInstance().initMap();

        // TF, 20170720: store and read divider positions of panes
        final Double recentLeftDividerPos = GPXEditorPreferences.RECENTLEFTDIVIDERPOS.getAsType();
        final Double recentCentralDividerPos = GPXEditorPreferences.RECENTCENTRALDIVIDERPOS.getAsType();

        trackSplitPane.setDividerPosition(0, recentLeftDividerPos);
        splitPane.setDividerPosition(0, recentCentralDividerPos);

        initTopPane();
        
        initBottomPane();
        
        initMenus();
        
        initDoUndo();
        
        // load stored values for tableviews
        gpxFileList.loadPreferences(GPXEditorPreferences.store());
        gpxWaypoints.loadPreferences(GPXEditorPreferences.store());
        
        // they all need to be able to do something in the editor
        GPXFileHelper.getInstance().setCallback(this);
        GPXStructureHelper.getInstance().setCallback(this);
        GPXTrackviewer.getInstance().setCallback(this);
        DistributionViewer.getInstance().setCallback(this);
        EditGPXMetadata.getInstance().setCallback(this);
        EditGPXWaypoints.getInstance().setCallback(this);
        InterpolateGPXWaypoints.getInstance().setCallback(this);
        EditLineStyle.getInstance().setCallback(this);
        StatisticsViewer.getInstance().setCallback(this);
        StatusBar.getInstance().setCallback(this);
        PreferenceEditor.getInstance().setCallback(this);

        // set algorithm for distance calculation
        EarthGeometry.getInstance().setDistanceAlgorithm(GPXEditorPreferences.DISTANCE_ALGORITHM.getAsType());

        // TFE, 20261130: ExifTool from the PATH while none is set - silently, only MakeImageJSON needs it (plan 2b)
        GPXEditorPreferences.exifTool(ExifToolLocator::findOnPath);
    }

    public void lateInitialize() {
        Platform.runLater(() -> {
            AboutMenu.getInstance().addAboutMenu(
                    GPXEditor.class, 
                    borderPane.getScene().getWindow(), 
                    helpMenu, 
                    "GPXEditor", 
                    // only without jar (IDE, gradlew run) - otherwise the version of build.gradle from the manifest
                    "development", 
                    "https://github.com/ThomasDaheim/GPXEditor");
        });
        
        // check for control key to distinguish between move & copy when dragging
        getWindow().getScene().setOnKeyPressed(event -> {
            if (KeyCode.CONTROL.equals(event.getCode())) {
                cntrlPressedProperty.setValue(Boolean.TRUE);
            }
        });
        getWindow().getScene().setOnKeyReleased(event -> {
            if (KeyCode.CONTROL.equals(event.getCode())) {
                cntrlPressedProperty.setValue(Boolean.FALSE);
            }
        });
    }
    
    public void initializeAfterMapLoaded() {
        // TFE, 20200622: now also track map has completed loading...

        // TFE, 20171030: open files from command line parameters
        final List<File> gpxFileNames = new ArrayList<>();
        for (String gpxFile : GPXEditorParameters.getInstance().getGPXFiles()) {
            // could be path + filename -> split first
            final String gpxFileName = FilenameUtils.getName(gpxFile);
            String gpxPathName = FilenameUtils.getFullPath(gpxFile);
            if (gpxPathName.isEmpty()) {
                gpxPathName = ".";
            }
            final Path gpxPath = new File(gpxPathName).toPath();
            
            // find all files that match that filename - might contain wildcards!!!
            // http://stackoverflow.com/questions/794381/how-to-find-files-that-match-a-wildcard-string-in-java
            try {
                final DirectoryStream<Path> dirStream = Files.newDirectoryStream(gpxPath, gpxFileName);
                dirStream.forEach(path -> {
                    // if really a gpx, than add to file list
                    if (GPXFileHelper.FileType.GPX.getExtension().equals(FilenameUtils.getExtension(path.getFileName().toString()).toLowerCase())) {
                        gpxFileNames.add(path.toFile());
                    }
                });
            } catch (IOException ex) {
                Logger.getLogger(GPXEditorBatch.class.getName()).log(Level.SEVERE, null, ex);
            }
        }
        // System.out.println("Processing " + gpxFileNames.size() + " files.");
        parseAndAddFiles(gpxFileNames);
        
        // TFE, 20211101: init image store
        ImageProvider.getInstance().init();

        // TFE, 20201030: select first item if passed as arg
        Platform.runLater(() -> {
            gpxFileList.getSelectionModel().select(0);
        });

        // TFE, 20220304: set up the timezone provider - that takes a while...
        final Thread thread = new Thread(() -> {
            TimeZoneProvider.init();
        });
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        // TF, 20170720: store and read divider positions of panes
        GPXEditorPreferences.RECENTLEFTDIVIDERPOS.put(trackSplitPane.getDividerPositions()[0]);
        GPXEditorPreferences.RECENTCENTRALDIVIDERPOS.put(splitPane.getDividerPositions()[0]);
        
        // store values for tableviews
        gpxFileList.savePreferences(GPXEditorPreferences.store());
        gpxWaypoints.savePreferences(GPXEditorPreferences.store());

        // TFE, 20180901: store values for track & height map
        GPXTrackviewer.getInstance().savePreferences(GPXEditorPreferences.store());
        MapLayerUsage.getInstance().savePreferences(GPXEditorPreferences.store());
    }
    
    public Window getWindow() {
        // TFE: 20200628: if we have a cmd line parameter the UI might not yet fully initialized
        if (gpxFileListXML.getScene() != null) {
            // see https://stackoverflow.com/a/26061123
            return gpxFileListXML.getScene().getWindow();
        } else {
            return null;
        }
    }
    
    public boolean isCntrlPressed() {
        return cntrlPressedProperty.getValue();
    }

    public BooleanProperty cntrlPressedProperty() {
        return cntrlPressedProperty;
    }

    private void initMenus() {
        // setup the menu
        menuBar.prefWidthProperty().bind(borderPane.widthProperty());
        
        //
        // File
        //
        newFileMenu.setOnAction((ActionEvent event) -> {
            newFileAction(event);
        });
        addFileMenu.setOnAction((ActionEvent event) -> {
            addFileAction(event);
        });
        exportFileMenu.setOnAction((ActionEvent event) -> {
            exportFilesAction(event);
        });
        exportFileMenu.disableProperty().bind(
                Bindings.isEmpty(gpxFileList.getRoot().getChildren()));
        importFileMenu.setOnAction((ActionEvent event) -> {
            importFilesAction(event);
        });
        closeFileMenu.setOnAction((ActionEvent event) -> {
            closeFilesAction(event);
        });
        closeFileMenu.disableProperty().bind(
                // TFE, 20230501: close is only meaningful if at least on item is selected...
                Bindings.isEmpty(gpxFileList.getSelectionModel().getSelectedItems()));
        saveAllFilesMenu.setOnAction((ActionEvent event) -> {
            saveAllFilesAction(event);
        });
        saveAllFilesMenu.disableProperty().bind(
                Bindings.isEmpty(gpxFileList.getRoot().getChildren()));
        clearFileMenu.setOnAction((ActionEvent event) -> {
            clearFileAction(event);
        });
        clearFileMenu.disableProperty().bind(
                Bindings.isEmpty(gpxFileList.getRoot().getChildren()));

        preferencesMenu.setOnAction((ActionEvent event) -> {
            preferences(event);
        });

        initRecentFilesMenu();

        exitFileMenu.setOnAction((ActionEvent event) -> {
            // close checks for changes
            closeAllFiles();

            Platform.exit();
        });

        //
        // Structure
        //
        invertItemsMenu.setOnAction((ActionEvent event) -> {
            invertItems(event);
        });
        invertItemsMenu.disableProperty().bind(
                Bindings.lessThan(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 1));
        mergeFilesMenu.setOnAction((ActionEvent event) -> {
            mergeFiles(event);
        });
        mergeFilesMenu.disableProperty().bind(
                Bindings.lessThan(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 2));
        mergeItemsMenu.setOnAction((ActionEvent event) -> {
            mergeDeleteItems(event, MergeDeleteItems.MERGE);
        });
        mergeItemsMenu.disableProperty().bind(
                Bindings.lessThan(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 2));
        deleteItemsMenu.setOnAction((ActionEvent event) -> {
            mergeDeleteItems(event, MergeDeleteItems.DELETE);
        });
        deleteItemsMenu.disableProperty().bind(
                Bindings.lessThan(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 1));
        
        //
        // Values
        //
        // enable / disable done in change listener of gpxFileListXML since only meaningful for single track segment
        distributionsMenu.setOnAction((ActionEvent event) -> {
            showDistributions(event);
        });
        distributionsMenu.disableProperty().bind(
                Bindings.notEqual(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 1));
        statisticsMenu.setOnAction((ActionEvent event) -> {
            showStatistics(event);
        });
        statisticsMenu.disableProperty().bind(
                Bindings.notEqual(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 1));
        
        //
        // Algorithms
        //
        fixMenu.setOnAction((ActionEvent event) -> {
            processGPXMeasurables(event, ProcessType.FIXING);
        });
        fixMenu.disableProperty().bind(
                Bindings.lessThan(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 1));
        
        reduceMenu.setOnAction((ActionEvent event) -> {
            processGPXMeasurables(event, ProcessType.REDUCING);
        });
        reduceMenu.disableProperty().bind(
                Bindings.lessThan(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 1));
        
        smoothenMenu.setOnAction((ActionEvent event) -> {
            processGPXMeasurables(event, ProcessType.SMOOTHING);
        });
        smoothenMenu.disableProperty().bind(
                Bindings.lessThan(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 1));
        
        stationariesMenu.setOnAction((ActionEvent event) -> {
            findReplaceStationaries(event);
        });
        stationariesMenu.disableProperty().bind(
                Bindings.lessThan(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 1));

        matchMenu.setOnAction((ActionEvent event) -> {
            processGPXMeasurables(event, ProcessType.MATCHING);
        });
        matchMenu.disableProperty().bind(
                Bindings.lessThan(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 1));
        
        //
        // SRTM
        //
        assignElevationFilesMenu.setOnAction((ActionEvent event) -> {
            assignSRTMHeight(event, true);
        });
        assignElevationTracksMenu.setOnAction((ActionEvent event) -> {
            assignSRTMHeight(event, false);
        });
        assignElevationMenu.disableProperty().bind(
                Bindings.lessThan(Bindings.size(gpxFileList.getSelectionModel().getSelectedItems()), 1));
        
        elevationForCoordinateMenu.setOnAction((ActionEvent event) -> {
            heightForCoordinate(event);
        });
                
        showSRTMDataMenu.setOnAction((ActionEvent event) -> {
            showSRTMData(event);
        });
        downloadSRTMDataMenu.setOnAction((ActionEvent event) -> {
            final HostServices myHostServices = getHostServices();
            if (myHostServices != null) {
                // TFE, 20201020: show download link for SRTM1 as well
                // TFE, 20261129: the download itself is GeoHelper's now - here only the web pages (plan 2a)
                myHostServices.showDocument("https://step.esa.int/auxdata/dem/SRTMGL1");
                myHostServices.showDocument("https://viewfinderpanoramas.org/dem3.html");
            }
        });
        showHorizonMenu.setOnAction((ActionEvent event) -> {
            showHorizon(TrackMap.getInstance().getMapCenter());
        });

        //
        // Map
        //
        saveMapMenu.setOnAction((ActionEvent event) -> {
            // https://stackoverflow.com/a/38028893
            final FileChooser fileChooser = new FileChooser();
            //Set extension filter
            fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("png files (*.png)", "*.png"));
            fileChooser.setInitialFileName("map.png");
            //Prompt user to select a file
            final File file = fileChooser.showSaveDialog(null);

            if (file != null) {
                final WritableImage snapshot = mapAnchorPane.snapshot(new SnapshotParameters(), null);
                final RenderedImage renderedImage = SwingFXUtils.fromFXImage(snapshot, null);
                try {
                    //Write the snapshot to the chosen file
                    ImageIO.write(renderedImage, "png", file);
                } catch (IOException ex) {
                    Logger.getLogger(GPXEditor.class.getName()).log(Level.SEVERE, null, ex);
                }
            }
        });
        saveMapMenu.disableProperty().bind(Bindings.not(TrackMap.getInstance().visibleProperty()));
        
        // TFE, 20251228: also have a menu item for this - not only the context menu on the map
        gotoCoordinate.setOnAction((ActionEvent event) -> {
            TrackMap.getInstance().gotoCoordinate(true);
        });
        
        // TFE, 20190828: is that really need after various performance improvements?
        switchMapMenu.setUserData("TRUE");
        switchMapMenu.setText("Disable Map");
        switchMapMenu.setOnAction((ActionEvent event) -> {
            final String enabled = (String) switchMapMenu.getUserData();
            
            if ("TRUE".equals(enabled)) {
                switchMapMenu.setUserData("FALSE");
                switchMapMenu.setText("Enable Map");
                GPXTrackviewer.getInstance().setEnable(false);
            } else {
                switchMapMenu.setUserData("TRUE");
                switchMapMenu.setText("Disable Map");
                // TODO: save previous state and only enable if something to show...
                GPXTrackviewer.getInstance().setEnable(true);
            }
        });
        
        //
        // Help
        //
        onlineHelpMenu.setAccelerator(KeyCombination.keyCombination("F1"));
        onlineHelpMenu.setOnAction((ActionEvent event) -> {
            // open help page in github with default app - https://github.com/ThomasDaheim/GPXEditor/wiki
            final HostServices hostServices = getHostServices();
            if (hostServices != null) {
                hostServices.showDocument("https://github.com/ThomasDaheim/GPXEditor/wiki");
            }
        });
    }
    
    private void initDoUndo() {
        // TFE, 20261226: set instead of add - otherwise two undos per key after Preferences -> Import (plan 5)
        borderPane.setOnKeyPressed((KeyEvent event) -> {
            if (UsefulKeyCodes.CNTRL_Z.match(event)) {
//                System.out.println("UNDO pressed");
                undoAction();
            }

            if (UsefulKeyCodes.CNTRL_Y.match(event)) {
//                System.out.println("REDO pressed");
                redoAction();
            }
        });

        // all changes in do/undo stack might change the status bar
        DoUndoManager.getInstance().changeCountProperty().addListener((ov, oldValue, newValue) -> {
            StatusBar.getInstance().setStatusFromFile(getCurrentUndoKey());
        });
    }
    public boolean undoAction() {
        final String undoKey = getCurrentUndoKey();
        if (undoKey == null) {
            return false;
        }
        
        if (DoUndoManager.getInstance().canUndo(undoKey)) {
            return DoUndoManager.getInstance().singleUndo(undoKey);
        } else {
            return false;
        }
    }
    public boolean redoAction() {
        final String undoKey = getCurrentUndoKey();
        if (undoKey == null) {
            return false;
        }
        
        if (DoUndoManager.getInstance().canDo(undoKey)) {
            return DoUndoManager.getInstance().singleDo(undoKey);
        } else {
            return false;
        }
    }
    
    private void initRecentFilesMenu(){
        recentFilesMenu.getItems().clear();

        // most recent file that was opened
        final List<String> recentFiles = GPXEditorPreferences.getRecentFiles().getRecentFiles();
        
        if (recentFiles.size() > 0) {
            for (String file : recentFiles) {
                final CustomMenuItem recentFileMenu = new CustomMenuItem(new Label(FilenameUtils.getName(file)));
                final Tooltip tooltip = new Tooltip(file);
                Tooltip.install(recentFileMenu.getContent(), tooltip);

                recentFileMenu.setOnAction((ActionEvent event) -> {
                    List<File> fileList = new ArrayList<>();
                    fileList.add(new File(file));
                    parseAndAddFiles(fileList);
                });

                recentFilesMenu.getItems().add(recentFileMenu);
            }
        } else {
            final CustomMenuItem recentFileMenu = new CustomMenuItem();
            recentFileMenu.setText("");
            recentFileMenu.setDisable(true);

            recentFilesMenu.getItems().add(recentFileMenu);
        }
    }

    private void initTopPane() {
        // init overall splitpane: left/right pane not smaller than 25%
        leftAnchorPane.minWidthProperty().bind(splitPane.widthProperty().multiply(0.25));
        rightAnchorPane.minWidthProperty().bind(splitPane.widthProperty().multiply(0.25));

        // left pane: resize with its anchor
        trackSplitPane.prefHeightProperty().bind(leftAnchorPane.heightProperty());
        trackSplitPane.prefWidthProperty().bind(leftAnchorPane.widthProperty());
        
        // left pane, top anchor: resize with its pane
        topAnchorPane.setMinHeight(0);
        topAnchorPane.setMinWidth(0);
        topAnchorPane.prefWidthProperty().bind(trackSplitPane.widthProperty());
        
        initGPXFileList();

        // left pane, bottom anchor
        bottomAnchorPane.setMinHeight(0);
        bottomAnchorPane.setMinWidth(0);
        bottomAnchorPane.prefWidthProperty().bind(trackSplitPane.widthProperty());
        
        initGPXWaypointList();

        // right pane: resize with its anchor
        mapAnchorPane.setMinHeight(0);
        mapAnchorPane.setMinWidth(0);
        mapAnchorPane.prefHeightProperty().bind(rightAnchorPane.heightProperty());
        mapAnchorPane.prefWidthProperty().bind(rightAnchorPane.widthProperty());

        mapAnchorPane.getChildren().clear();
        final Region mapView = TrackMap.getInstance();
        mapView.prefHeightProperty().bind(mapAnchorPane.heightProperty());
        mapView.prefWidthProperty().bind(mapAnchorPane.widthProperty());
        mapView.setVisible(false);
        final Region metaPane = EditGPXMetadata.getInstance().getPane();
        metaPane.prefHeightProperty().bind(mapAnchorPane.heightProperty());
        metaPane.prefWidthProperty().bind(mapAnchorPane.widthProperty());
        metaPane.setVisible(false);
        mapAnchorPane.getChildren().addAll(mapView, metaPane);
    }
    
    private void initGPXFileList () {
        // TFE, 20261226: again after Preferences -> Import, the list itself stays - otherwise each selection is shown twice (plan 5)
        if (gpxFileListSelectionListener != null) {
            removeGPXFileListListener();
        }
        gpxFileList = new GPXMeasurableView(gpxFileListXML, this);
        gpxFileList.prefHeightProperty().bind(topAnchorPane.heightProperty());
        gpxFileList.prefWidthProperty().bind(topAnchorPane.widthProperty());
        gpxFileList.setEditable(true);
        gpxFileList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        gpxFileList.getSelectionModel().setCellSelectionEnabled(false);
        
        // TFE, 20200103: support multiple selection of lineitems in aypoint list & map
        gpxFileListSelectionListener = (ListChangeListener.Change<? extends TreeItem<GPXMeasurable>> c) -> {
            final List<TreeItem<GPXMeasurable>> selectedItems = new ArrayList<>(gpxFileList.getSelectionModel().getSelectedItems());
//            System.out.println("Selection has changed to " + selectedItems.size() + " items");
            
            while (c.next()) {
                if (c.wasRemoved()) {
                    for (TreeItem<GPXMeasurable> item : c.getRemoved()) {
//                        System.out.println("Item was removed: " + item.getValue());
                        // reset any highlights from checking
                        // TFE, 2020403: item can be null - e.g. after mergeItems
                        if (item != null && item.getValue() != null) {
                            final List<GPXWaypoint> waypoints = item.getValue().getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXTrack);
                            for (GPXWaypoint waypoint : waypoints) {
                                waypoint.setHighlight(false);
                            }
                        }
                    }
                }
                
                // TFE, 20221105: no clue what this piece of code ist still needed for - besides triggering exceptions...
                // check added against current gpxfile (if any)
//                if (c.wasAdded() && 
//                        // something most currrently be shown
//                        gpxWaypoints.getUserData() != null && 
//                        // which is not emtpy
//                        !getShownGPXMeasurables().isEmpty() &&
//                        // and we select more than one item
//                        (selectedItems.size() > 1)) {
//                    final GPXFile selectedGPXFile = getShownGPXMeasurables().get(0).getGPXFile();
//                    final List<TreeItem<GPXMeasurable>> toUnselect = new ArrayList<>();
//                    
//                    // to prevent selection of items across gpx files
//                    // as first step to enable multi-selection of items from same gpx file
//                    for (TreeItem<GPXMeasurable> item : c.getAddedSubList()) {
////                        System.out.println("Item was added: " + item.getValue());
//                        if (!selectedGPXFile.equals(item.getValue().getGPXFile())) {
////                            System.out.println("toUnselect: " + item.getValue());
//                            toUnselect.add(item);
//                        }
//                    }
//                    
//                    if (!toUnselect.isEmpty()) {
////                        System.out.println("Selection size before unselect: " + selectedItems.size());
//                        removeGPXFileListListener();
//                        for (TreeItem<GPXMeasurable> item : toUnselect) {
//                            gpxFileList.getSelectionModel().clearSelection(gpxFileList.getSelectionModel().getSelectedItems().indexOf(item));
//                        }
//                        addGPXFileListListener();
//                        
//                        gpxFileList.refresh();
//                        
//                        selectedItems.removeAll(toUnselect);
////                        System.out.println("Selection size after unselect:  " + selectedItems.size());
//                    }
//                }
            }
            
//            System.out.println("Showing waypoints for " + selectedItems.size() + " items");
            if (!selectedItems.isEmpty()) {
                // TFE, 20261228: items can be null here as well - e.g. when a file with several selected tracks is closed
                showGPXWaypoints(selectedItems.stream().filter(Objects::nonNull).map((t) -> {
                    return t.getValue();
                }).collect(Collectors.toList()), true, true);
            } else {
                showGPXWaypoints(null, true, true);
            }
            
            // TFE, 20200427: update do/undo info in status bar as well
            StatusBar.getInstance().setStatusFromFile(getCurrentUndoKey());
        };
        gpxFileList.getSelectionModel().getSelectedItems().addListener(gpxFileListSelectionListener);
    }
    public void removeGPXFileListListener() {
        if (!Platform.isFxApplicationThread()) {
            return;
        }
        gpxFileList.getSelectionModel().getSelectedItems().removeListener(gpxFileListSelectionListener);
    }
    public void addGPXFileListListener() {
        if (!Platform.isFxApplicationThread()) {
            return;
        }
        // TFE, 20261228: might have been added already by something called in between, e.g. refreshGPXFileList - never twice
        gpxFileList.getSelectionModel().getSelectedItems().removeListener(gpxFileListSelectionListener);
        gpxFileList.getSelectionModel().getSelectedItems().addListener(gpxFileListSelectionListener);
    }
    
    private void initGPXWaypointList() {
        gpxWaypoints = new GPXWaypointView(gpxWaypointsXML, this);
        gpxWaypoints.prefHeightProperty().bind(bottomAnchorPane.heightProperty());
        gpxWaypoints.prefWidthProperty().bind(bottomAnchorPane.widthProperty());
        
        gpxWaypoints.setPlaceholder(new Label(""));
        gpxWaypoints.setEditable(true);
        gpxWaypoints.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        gpxWaypoints.getSelectionModel().setCellSelectionEnabled(false);
        // automatically adjust width of columns depending on their content
//        gpxWaypoints.setColumnResizePolicy((param) -> true );
        // TFE, 20230626: no, allow user to resize columns manually!
        gpxWaypoints.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        
        gpxWaypointSelectionListener = (ListChangeListener.Change<? extends GPXWaypoint> c) -> {
//            System.out.println("gpxWaypointSelectionListener called: " + Instant.now());

            // TFE, 20180606: in case ONLY "SHIFT" modifier is pressed we can getAsString called twice:
            // #1: with no selected items
            // #2: with new list of selected items
            // => in this case ignore the call #1
            // this needs an extra listener on the keys pressed to check for SHIFT pressed only
            if (gpxWaypoints.onlyShiftPressed() && gpxWaypoints.getSelectionModel().getSelectedItems().isEmpty()) {
                return;
            }
            
            TaskExecutor.executeTask(
                getScene(), () -> {
                    GPXTrackviewer.getInstance().setSelectedGPXWaypoints(gpxWaypoints.getSelectionModel().getSelectedItems(), false, false, false);
                },
                StatusBar.getInstance());

            // TFE, 20200319: update statusbar as well
            setStatusFromWaypoints();
        };
        gpxWaypoints.getSelectionModel().getSelectedItems().addListener(gpxWaypointSelectionListener);
    }
    public void removeGPXWaypointListListener() {
        if (!Platform.isFxApplicationThread()) {
            return;
        }
        gpxWaypoints.getSelectionModel().getSelectedItems().removeListener(gpxWaypointSelectionListener);
    }
    public void addGPXWaypointListListener() {
        if (!Platform.isFxApplicationThread()) {
            return;
        }
        gpxWaypoints.getSelectionModel().getSelectedItems().addListener(gpxWaypointSelectionListener);
    }
    public void setStatusFromWaypoints() {
        StatusBar.getInstance().setStatusFromWaypoints(gpxWaypoints.getSelectionModel().getSelectedItems());
    }
    
    // TFE, 20261226: key of the undo history - belongs to the file itself, not to its name
    private String getCurrentUndoKey() {
        if (gpxFileList.getSelectionModel().getSelectedItem() != null) {
            return gpxFileList.getSelectionModel().getSelectedItem().getValue().getGPXFile().getUndoKey();
        } else {
            // nothing selected - use first file if any
            if (!gpxFileList.getRoot().getChildren().isEmpty()) {
                return gpxFileList.getRoot().getChildren().get(0).getValue().getGPXFile().getUndoKey();
            } else {
                return null;
            }
        }
    }
    
    public void deleteSelectedWaypoints() {
        deleteWaypoints(gpxWaypoints.getSelectionModel().getSelectedItems());
    }
    
    public void deleteWaypoints(final List<GPXWaypoint> wayPoints) {
        if(wayPoints.isEmpty()) {
            // nothing to delete...
            return;
        }

        byFile(wayPoints).forEach((file, waypointsOfFile) -> {
            final IDoUndoAction deleteAction = new DeleteWaypointsAction(this, waypointsOfFile);
            deleteAction.doAction();
            
            addDoneAction(deleteAction, file.getUndoKey());
        });
    }
    
    // TFE, 20261228: changes in several files are one undo step per file (plan 5b)
    private static <T extends GPXLineItem> Map<GPXFile, List<T>> byFile(final List<T> items) {
        return items.stream().collect(Collectors.groupingBy(GPXLineItem::getGPXFile, LinkedHashMap::new, Collectors.toList()));
    }
    
    public void insertWaypointsAtPosition(final GPXLineItem target, final List<GPXWaypoint> wayPoints, final RelativePosition position) {
        if(target == null || wayPoints.isEmpty()) {
            // nothing to insert...
            return;
        }

        final IDoUndoAction insertAction = new InsertWaypointsAction(this, target, wayPoints, position);
        insertAction.doAction();
        
        addDoneAction(insertAction, target.getGPXFile().getUndoKey());
    }
    
    /**
     * Moves waypoints to another place - can be undone, one step per changed file. Another file gets copies: after undo in
     * only one of both files the same waypoint would be in both.
     *
     * @param target waypoint to move to or the file, segment or route to move into
     * @param waypoints waypoints to move, first one first
     * @param position above or below the target, for files, segments and routes at the start or at the end
     */
    public void moveWaypoints(final GPXLineItem target, final List<GPXWaypoint> waypoints, final RelativePosition position) {
        if (target == null || waypoints.isEmpty()) {
            // nothing to move...
            return;
        }
        
        final GPXLineItem newParent = target.isGPXWaypoint() ? target.getParent() : target;
        final GPXFile newFile = newParent.getGPXFile();
        final Set<GPXLineItem> parents = new LinkedHashSet<>();
        parents.add(newParent);
        waypoints.forEach((waypoint) -> parents.add(waypoint.getParent()));
        final List<GPXFile> files = parents.stream().map(GPXLineItem::getGPXFile).distinct().toList();
        final List<GPXTrackSegment> segments = parents.stream().filter(GPXLineItem::isGPXTrackSegment).map(GPXTrackSegment.class::cast).toList();
        
        removeGPXWaypointListListener();
        try {
            changeLists(LineItemAction.MOVE_WAYPOINTS, waypoints.size(), files, segments, () -> {
                final List<GPXWaypoint> moved = waypoints.stream().
                        map((waypoint) -> newFile.equals(waypoint.getGPXFile()) ? waypoint : waypoint.<GPXWaypoint>cloneMe(true)).toList();
                extendHeader(newFile, waypoints.stream().filter((waypoint) -> waypoint.getWaypoint().getExtensionsParsed() > 0).toList());

                // its fast to look for them here
                final Set<GPXWaypoint> toRemove = new HashSet<>(waypoints);
                final int index = GPXListHelper.insertPosition(newParent.getGPXWaypoints(), target, toRemove, RelativePosition.BELOW.equals(position));
                parents.forEach((parent) -> {
                    final List<GPXWaypoint> points = new ArrayList<>(parent.getGPXWaypoints());
                    points.removeAll(toRemove);
                    if (parent == newParent) {
                        moved.forEach((waypoint) -> waypoint.setParent(newParent));
                        points.addAll(index, moved);
                    }
                    // dropped where they were: the file isn't changed
                    if (!points.equals(parent.getGPXWaypoints())) {
                        parent.setGPXWaypoints(points);
                    }
                });
            });
        } finally {
            addGPXWaypointListListener();
        }
        setStatusFromWaypoints();
        showChangedWaypoints();
    }
    
    // TFE, 20200726: need to extend xmnls list in gpxfile in case of extensions copied between different files
    private static void extendHeader(final GPXFile file, final List<? extends GPXLineItem> itemsWithExtensions) {
        // TFE, 20261226: no file after ctrl+x
        itemsWithExtensions.stream().map(GPXEditor::fileOf).filter((t) -> t != null && !file.equals(t)).distinct().forEach(file::extendHeader);
    }
    
    public void updateSelectedWaypointsInformation(final UpdateInformation info, final Object newValue, final boolean doUndo) {
        final List<GPXLineItem> selectedWaypoints = new ArrayList<>(gpxWaypoints.getSelectionModel().getSelectedItems());

        if(selectedWaypoints.isEmpty()) {
            // nothing to delete...
            return;
        }
        
        updateLineItemInformation(selectedWaypoints, info, newValue, doUndo);
    }
    
    public void updateLineItemInformation(
            final List<? extends GPXLineItem> lineItems, 
            final UpdateInformation info, 
            final Object newValue, 
            final boolean doUndo) {
        if(lineItems.isEmpty()) {
            // nothing to delete...
            return;
        }

        byFile(lineItems).forEach((file, itemsOfFile) -> {
            final IDoUndoAction updateAction = new UpdateLineItemInformationAction(this, itemsOfFile, info, newValue);
            updateAction.doAction();
            
            if (doUndo) {
                addDoneAction(updateAction, file.getUndoKey());
            }
        });
    }
    
    public void setWaypointInformation(final List<GPXWaypoint> waypoints, final GPXWaypoint datapoint) {
        if(waypoints.isEmpty()) {
            // nothing to delete...
            return;
        }

        changeWaypoints(waypoints, (changed) -> WaypointValues.set(changed, datapoint));
    }
    
    // changes all waypoints at once - only the undo steps are per file
    private void changeWaypoints(final List<GPXWaypoint> waypoints, final Consumer<List<GPXWaypoint>> change) {
        // copy: might be the list of the selected ones
        final Map<GPXFile, List<GPXWaypoint>> waypointsOfFiles = byFile(waypoints);
        final Map<GPXFile, List<GPXWaypoint>> before = new HashMap<>();
        waypointsOfFiles.forEach((file, waypointsOfFile) -> before.put(file, ChangeWaypointsAction.copiesOf(waypointsOfFile)));
        
        change.accept(new ArrayList<>(waypoints));
        
        waypointsOfFiles.forEach((file, waypointsOfFile) -> {
            final IDoUndoAction changeAction = new ChangeWaypointsAction(this, waypointsOfFile, before.get(file));
            // changes nothing, only shows the new values
            changeAction.doAction();
            
            addDoneAction(changeAction, file.getUndoKey());
        });
    }
    
    public void interpolateWaypointInformation(final List<GPXWaypoint> waypoints, final InterpolationParameter values) {
        if(waypoints.isEmpty()) {
            // nothing to delete...
            return;
        }

        changeWaypoints(waypoints, (changed) -> WaypointInterpolation.apply(changed, null, values));
    }
    
    public void updateWaypointLatLonElev(final List<GPXWaypoint> waypoints, final List<LatLonElev> smoothed) {
        if(waypoints.isEmpty()) {
            // nothing to delete...
            return;
        }

        final IDoUndoAction smoothAction = new UpdateWaypointLatLonElevAction(this, waypoints, smoothed);
        smoothAction.doAction();
        
        addDoneAction(smoothAction, waypoints.get(0).getGPXFile().getUndoKey());
    }
    
    public void setMetadataInformation(final GPXFile file, final Metadata metadata) {
        // merge new metadata with current one
        final GPXMetadata newMetadata = file.getGPXMetadata() != null ? file.getGPXMetadata().cloneMe(true) : new GPXMetadata(file, new Metadata());
        newMetadata.getMetadata().setName(metadata.getName());
        newMetadata.getMetadata().setDesc(metadata.getDesc());
        newMetadata.getMetadata().setAuthor(metadata.getAuthor());
        newMetadata.getMetadata().setCopyright(metadata.getCopyright());
        newMetadata.getMetadata().setKeywords(metadata.getKeywords());
        newMetadata.getMetadata().setLinks(metadata.getLinks());
        
        changeMetadata(LineItemAction.UPDATE_METADATA, file, newMetadata);
    }
    
    /**
     * Sets, replaces or deletes the metadata of a file - can be undone.
     *
     * @param action kind of change - for the description of the undo step
     * @param file file to change
     * @param metadata its new metadata, null to delete it. To change metadata use a changed copy: undo brings back the current one
     */
    public void changeMetadata(final LineItemAction action, final GPXFile file, final GPXMetadata metadata) {
        final IDoUndoAction metadataAction = new ChangeMetadataAction(action, this, file, metadata);
        metadataAction.doAction();
        
        addDoneAction(metadataAction, file.getUndoKey());
    }
    
    /**
     * Changes the metadata of a file and shows it in the file list and in the form for the metadata.
     *
     * @param file file whose metadata is changed
     * @param change what to do
     */
    public void showMetadata(final GPXFile file, final Runnable change) {
        if (!Platform.isFxApplicationThread()) {
            change.run();
            return;
        }
        
        final List<GPXMeasurable> selected = gpxFileList.getSelectedGPXMeasurables();
        if (selected.isEmpty()) {
            // part of a bigger change that takes care of the selection
            gpxFileList.changeAndKeepExpanded(change);
        } else {
            final GPXMetadata oldMetadata = file.getGPXMetadata();
            final List<GPXMeasurable> toSelect = changeAndSelect(file, change, (oldItems) -> {
                final GPXMeasurable newItem = file.getGPXMetadata() != null ? file.getGPXMetadata() : file;
                return oldItems.stream().map((t) -> t == oldMetadata ? newItem : t).distinct().toList();
            });
            if (!toSelect.equals(selected)) {
                showGPXWaypoints(toSelect, true, false);
            }
        }
        EditGPXMetadata.getInstance().reload(file);
        refreshGPXFileList();
    }

    /**
     * New empty track or route in a file, new empty segment in a track - can be undone.
     *
     * @param parent file or track that gets the new item
     * @param type what to add: track, route or segment
     */
    public void addNewItem(final GPXMeasurable parent, final GPXLineItemType type) {
        final Runnable change = switch (type) {
            case GPXTrack -> () -> {
                final GPXTrack track = new GPXTrack((GPXFile) parent);
                track.setName("New Track");
                parent.getGPXTracks().add(track);
            };
            case GPXRoute -> () -> {
                final GPXRoute route = new GPXRoute((GPXFile) parent);
                route.setName("New Route");
                parent.getGPXRoutes().add(route);
            };
            case GPXTrackSegment -> () -> parent.getGPXTrackSegments().add(new GPXTrackSegment((GPXTrack) parent));
            default -> throw new IllegalArgumentException("Can't add " + type);
        };
        changeAndSelect(parent.getGPXFile(), 
                () -> changeLists(LineItemAction.INSERT_MEASURABLES, 1, List.of(parent.getGPXFile()), change), UnaryOperator.identity());
    }
    
    /**
     * Splits the segment or route of a waypoint, the points behind it go into a new one - can be undone.
     *
     * @param waypoint last waypoint to stay
     */
    public void splitBelow(final GPXWaypoint waypoint) {
        if (waypoint.isGPXFileWaypoint()) {
            // split only track segments and routes
            return;
        }
        
        final GPXFile file = waypoint.getGPXFile();
        final GPXMeasurable item = (GPXMeasurable) waypoint.getParent();
        final List<GPXTrackSegment> segments = item instanceof GPXTrackSegment segment ? List.of(segment) : List.of();
        final List<GPXMeasurable> newItems = new ArrayList<>();
        final List<GPXMeasurable> toSelect = changeAndSelect(file, 
                () -> changeLists(LineItemAction.SPLIT_MEASURABLES, 1, List.of(file), segments, 
                        () -> Optional.ofNullable(GPXStructureHelper.getInstance().splitBelow(waypoint)).ifPresent(newItems::add)), 
                // all points stay in the list of waypoints
                (selected) -> selected.stream().flatMap((t) -> t == item ? Stream.concat(Stream.of(t), newItems.stream()) : Stream.of(t)).toList());
        if (!newItems.isEmpty()) {
            showGPXWaypoints(toSelect, true, false);
        }
    }
    
    // changes the tree of the file list and selects items afterwards: which ones is found out with the items selected before.
    // Those of the file come last - undo and redo work on the file of the last selected item
    private List<GPXMeasurable> changeAndSelect(final GPXFile file, final Runnable change, final UnaryOperator<List<GPXMeasurable>> findItems) {
        final List<GPXMeasurable> selected = gpxFileList.getSelectedGPXMeasurables();
        // copy: the list is sorted in showGPXWaypoints
        final List<GPXMeasurable> toSelect = new ArrayList<>();
        removeGPXFileListListener();
        try {
            // the selected items might have no file any more in a moment
            gpxFileList.getSelectionModel().clearSelection();
            gpxFileList.changeAndKeepExpanded(change);
            gpxFileList.sort();

            toSelect.addAll(findItems.apply(selected));
            gpxFileList.selectItems(toSelect.stream().sorted(Comparator.comparing((t) -> file.equals(t.getGPXFile()))).toList());
            gpxFileList.refresh();
        } finally {
            addGPXFileListListener();
        }
        return toSelect;
    }
    
    /**
     * New name for a file, track, route, waypoint or metadata - can be undone.
     *
     * @param item item to rename
     * @param newName its new name - files get a valid file name made of it
     */
    public void renameItem(final GPXLineItem item, final String newName) {
        if (item.isGPXMetadata()) {
            if (!Objects.equals(item.getName(), newName)) {
                final GPXMetadata newMetadata = item.getGPXFile().getGPXMetadata().cloneMe(true);
                newMetadata.setName(newName);
                changeMetadata(LineItemAction.RENAME_ITEMS, item.getGPXFile(), newMetadata);
            }
            return;
        }
        
        final RenameAction renameAction = new RenameAction(this, item, newName);
        if (!renameAction.isChange()) {
            return;
        }
        renameAction.doAction();
        
        addDoneAction(renameAction, item.getGPXFile().getUndoKey());
    }
    
    /**
     * Shows the new name of an item in the lists and on the map.
     *
     * @param item file, track, route or waypoint
     */
    public void showNewName(final GPXLineItem item) {
        if (!Platform.isFxApplicationThread()) {
            return;
        }
        
        if (item.isGPXWaypoint()) {
            updateGPXWaypoints(List.of((GPXWaypoint) item));
        } else if (!item.isGPXFile()) {
            // label on the map
            showGPXWaypoints(getShownGPXMeasurables(), true, false);
        }
        refresh();
    }
    public void updateLineStyle(final LineStyle lineStyle) {
        // TFE, 20261226: with undo - one step per file (plan 5)
        final Map<GPXFile, List<GPXMeasurable>> itemsOfFiles = gpxFileList.getSelectionModel().getSelectedItems().stream().
                map(TreeItem::getValue).
                filter((t) -> t.isGPXTrack() || t.isGPXRoute()).
                collect(Collectors.groupingBy(GPXMeasurable::getGPXFile, LinkedHashMap::new, Collectors.toList()));
        itemsOfFiles.forEach((file, items) -> {
            final IDoUndoAction updateAction = new UpdateLineStyleAction(this, items, lineStyle);
            updateAction.doAction();
            
            addDoneAction(updateAction, file.getUndoKey());
        });
    }
    
    /**
     * Shows the changed line style of these items in the file list, on the map and in the charts.
     *
     * @param items tracks and routes
     */
    public void showLineStyle(final List<GPXMeasurable> items) {
        if (!Platform.isFxApplicationThread()) {
            return;
        }

        items.forEach(GPXTrackviewer.getInstance()::updateLineStyle);
        refreshGPXFileList();
    }
    
    /**
     * Changes the lists of files (tracks, segments, routes, points of routes) in a way that can be undone.
     *
     * @param action kind of change - for the description of the undo step
     * @param itemCount number of items the user has changed - for the description of the undo step
     * @param files all files that might be changed
     * @param change what to do
     * @return the undo steps: one per file whose lists have changed
     */
    public List<ChangeListsAction> changeLists(
            final LineItemAction action, 
            final int itemCount, 
            final Collection<GPXFile> files, 
            final Runnable change) {
        return changeLists(action, itemCount, files, List.of(), change);
    }
    
    /**
     * Changes the lists of files and the points of some segments in a way that can be undone.
     *
     * @param action kind of change - for the description of the undo step
     * @param itemCount number of items the user has changed - for the description of the undo step
     * @param files all files that might be changed
     * @param segments segments of these files whose points might be changed
     * @param change what to do
     * @return the undo steps: one per file whose lists have changed
     */
    public List<ChangeListsAction> changeLists(
            final LineItemAction action, 
            final int itemCount, 
            final Collection<GPXFile> files, 
            final Collection<GPXTrackSegment> segments, 
            final Runnable change) {
        final List<FileLists> listsBefore = files.stream().distinct().
                map((file) -> FileLists.of(file, segments.stream().filter((t) -> file.equals(t.getGPXFile())).toList())).toList();
        
        change.run();
        
        final List<ChangeListsAction> steps = listsBefore.stream().
                filter((before) -> !before.isCurrent()).
                map((before) -> new ChangeListsAction(action, this, itemCount, before, before.now())).toList();
        for (ChangeListsAction step : steps) {
            step.setRelated(steps.stream().filter((other) -> other != step).toList());
            // changes nothing, only the state of the action
            step.doAction();
            addDoneAction(step, step.getFile().getUndoKey());
        }
        return steps;
    }
    
    /**
     * Undo and redo of changed lists: sets them and shows them in the file list, in the list of waypoints and on the map.
     *
     * @param from lists on the other side of the undo step
     * @param lists lists to set in their file
     * @param changedRoutes routes that have been changed on the map - if there are any, only they are redrawn there
     */
    public void restoreLists(final FileLists from, final FileLists lists, final List<GPXRoute> changedRoutes) {
        if (!Platform.isFxApplicationThread()) {
            lists.restore(from);
            return;
        }
        
        final List<GPXMeasurable> selected = gpxFileList.getSelectedGPXMeasurables();
        final List<GPXMeasurable> toSelect = changeAndSelect(lists.getFile(), () -> lists.restore(from), (oldItems) -> {
            final List<GPXMeasurable> items = oldItems.stream().filter(gpxFileList::isShown).toList();
            // the next undo or redo has to stay in this file
            return items.stream().anyMatch((t) -> lists.getFile().equals(t.getGPXFile())) ? items : List.of(lists.getFile());
        });
        
        // the rest of the map stays as it is - unless the selected item is gone
        final boolean onlyRoutes = !changedRoutes.isEmpty() && toSelect.equals(selected);
        showGPXWaypoints(toSelect, !onlyRoutes, false);
        if (onlyRoutes) {
            TrackMap.getInstance().redrawGPXRoutes(changedRoutes);
        }
    }
    
    /**
     * After undo or redo of only one step of a move between files: tells the user about the other one.
     *
     * @param step the step that has been undone or redone
     * @param undo true after undo, false after redo
     */
    public void explainRelatedSteps(final ChangeListsAction step, final boolean undo) {
        if (!Platform.isFxApplicationThread()) {
            return;
        }
        
        // later: undo / redo has to be completed first, the dialog would block it
        Platform.runLater(() -> {
            final ChangeListsAction.Hint hint = step.getHint(undo, 
                    (file) -> gpxFileList.isOpen(file) && (undo || DoUndoManager.getInstance().canDo(file.getUndoKey())));
            if (hint != null) {
                ShowAlerts.getInstance().showAlert(Alert.AlertType.INFORMATION, hint.title(), hint.header(), hint.text());
            }
        });
    }
    
    // file of the item, null for items that don't belong to a file any more - e.g. after ctrl+x
    private static GPXFile fileOf(final GPXLineItem item) {
        GPXLineItem result = item;
        while (result != null && !result.isGPXFile()) {
            result = result.getParent();
        }
        return (GPXFile) result;
    }
    
    /**
     * Inserts copies of tracks, segments or routes - can be undone, one step per changed file. The first inserted item is
     * selected afterwards.
     *
     * @param target item to insert at or to insert into
     * @param items items to insert, first one first
     * @param position above or below the target
     * @param doRemove true to move the items, false to copy them
     */
    public void insertMeasureablesAtPosition(
            final GPXMeasurable target, 
            final List<GPXMeasurable> items, 
            final GPXEditor.RelativePosition position, 
            final boolean doRemove) {
        if(target == null || items.isEmpty()) {
            // nothing to insert...
            return;
        }

        // TFE, 20261226: with undo (plan 5)
        final Set<GPXFile> files = new LinkedHashSet<>();
        files.add(target.getGPXFile());
        if (doRemove) {
            items.stream().map(GPXEditor::fileOf).filter(Objects::nonNull).forEach(files::add);
        }
        
        final List<GPXMeasurable> inserted = new ArrayList<>();
        removeGPXFileListListener();
        try {
            changeLists(doRemove ? LineItemAction.MOVE_MEASURABLES : LineItemAction.INSERT_MEASURABLES, items.size(), files, 
                    () -> inserted.addAll(doInsertMeasureables(target, items, position, doRemove)));

            // TFE, 20190822: trigger re-sort manually
            gpxFileList.getSelectionModel().clearSelection();
            gpxFileList.sort(); 
            gpxFileList.refresh();
        } finally {
            addGPXFileListListener();
        }
        
        // TFE, 20261226: undo works on the file of the selection - so its the file that has been changed
        inserted.stream().
                min(Comparator.comparingInt((t) -> t.<GPXLineItem>getParent().getChildrenOfType(t.getType()).indexOf(t))).
                ifPresent((t) -> gpxFileList.selectItems(List.of(t)));
    }

    // returns the inserted items
    private List<GPXMeasurable> doInsertMeasureables(
            final GPXMeasurable target, 
            final List<GPXMeasurable> items, 
            final GPXEditor.RelativePosition position, 
            final boolean doRemove) {
        final List<GPXMeasurable> inserted = new ArrayList<>();
        
        // files and metadata can't be inserted
        final Map<GPXLineItem.GPXLineItemType, List<GPXMeasurable>> itemsOfTypes = items.stream().
                filter((t) -> t.isGPXTrack() || t.isGPXTrackSegment() || t.isGPXRoute()).
                collect(Collectors.groupingBy(GPXMeasurable::getType, LinkedHashMap::new, Collectors.toList()));
        // before anything is removed from its file
        extendHeader(target.getGPXFile(), itemsOfTypes.values().stream().flatMap(List::stream).
                filter((t) -> t.getExtension().getExtensionsParsed() > 0).toList());
        
        itemsOfTypes.forEach((type, itemsOfType) -> {
            final GPXMeasurable location = GPXLineItemHelper.isSameTypeAs(target, itemsOfType.get(0)) ? target.getParent() : target;
            // TFE, 20180810: in case of parent = GPXFile we can't use getChildren since its a combination of different lists...
            // so we need to get the concret list of children of type :-(
            final ObservableList<GPXMeasurable> siblings = ObjectsHelper.uncheckedCast(location.getChildrenOfType(type));

            // TFE, 20261228: place found only once, for all items - they keep their order (plan 5b)
            int index = GPXListHelper.insertPosition(siblings, target, doRemove ? itemsOfType : List.of(), RelativePosition.BELOW.equals(position));
            // TFE, 20190822: items a clone since we might loose items after we have removed it
            final List<GPXMeasurable> clones = itemsOfType.stream().map((t) -> t.<GPXMeasurable>cloneMe(true)).toList();
            if (doRemove) {
                itemsOfType.stream().filter((t) -> t.getParent() != null).
                        forEach((t) -> t.<GPXLineItem>getParent().getChildrenOfType(type).remove(t));
            }
            for (GPXMeasurable clone : clones) {
                siblings.add(index, clone);
                index++;
            }
            inserted.addAll(clones);
        });

        return inserted;
    }
    private void initBottomPane() {
        statusBox.setPadding(new Insets(5, 5, 5, 5));
        statusBox.setAlignment(Pos.CENTER_LEFT);

        StatusBar.getInstance().prefHeightProperty().bind(statusBox.heightProperty());
        StatusBar.getInstance().prefWidthProperty().bind(statusBox.widthProperty());

        statusBox.getChildren().setAll(StatusBar.getInstance());
        
        StatusBar.getInstance().setCntrlPressedProvider(cntrlPressedProperty);
    }

    private void newFileAction(final ActionEvent event) {
        final GPXFile newFile = new GPXFile();
        newFile.setName("NewGPX.gpx");
        // TFE, 20190630: no, please ask for path on new file
//        newFile.setPath(System.getProperty("user.home"));
        gpxFileList.addGPXFile(newFile);
        
    }
    private void addFileAction(final ActionEvent event) {
        parseAndAddFiles(GPXFileHelper.getInstance().addFiles());
        
    }
    public void parseAndAddFiles(final List<File> files) {
        if (!files.isEmpty()) {
            final List<TreeItem<GPXMeasurable>> rootItems = gpxFileList.getRoot().getChildren();
            
            for (File file : files) {
                if (file.exists() && file.isFile()) {
                    boolean doOpen = true;
                    
                    // TFE, 20200611: don't open the same file twice - messes up do/undo manager
                    for (TreeItem<GPXMeasurable> treeitem : rootItems) {
                        if (treeitem.getValue().isGPXFile()) {
                            final GPXFile gpxfile = ObjectsHelper.uncheckedCast(treeitem.getValue());
                            if (file.getPath().equals(gpxfile.getPath() + gpxfile.getName())) {
                                final ButtonType buttonOK = new ButtonType("OK", ButtonBar.ButtonData.RIGHT);
                                Optional<ButtonType> doAction = 
                                        ShowAlerts.getInstance().showAlert(
                                                Alert.AlertType.WARNING,
                                                "Warning",
                                                "GPX file already opened, will be skipped",
                                                file.getPath(),
                                                buttonOK);

                                doOpen = false;
                                break;
                            }
                        }
                    }

                    if (doOpen) {
                        TaskExecutor.executeTask(
                            getScene(), () -> {
                                // TFE, 20191024 add warning for format issues
                                GPXFileHelper.getInstance().validateXMLFile(file, GPXFileHelper.FileType.GPX);

                                gpxFileList.addGPXFile(new GPXFile(file));

                                // store last filename
                                GPXEditorPreferences.getRecentFiles().addRecentFile(file.getAbsolutePath());

                                initRecentFilesMenu();
                            },
                            StatusBar.getInstance());
                    }
                }
            }
        }
    }
    
    /**
     * Shows the selected items again after their waypoints have changed. Several calls in a row, e.g. from the parts of
     * one undo step, draw only once.
     */
    public void showChangedWaypoints() {
        final int change = ++waypointChangeCount;
        Platform.runLater(() -> {
            if (change == waypointChangeCount) {
                // show remaining waypoints
                showGPXWaypoints(getShownGPXMeasurables(), true, false);
                // force repaint of gpxFileList to show unsaved items
                refreshGPXFileList();
            }
        });
    }
    
    public void showGPXWaypoints(final List<GPXMeasurable> lineItems, final boolean updateViewer, final boolean doFitBounds) {
        // TFE, 20230226: don't do that in case of multiple actions, e.g. for reduce a gpx file with a large number of tracks / routes
        // otherwise, the update is called multiple times - but is only necessary at the end of the whole thing...
        if (runningAction) {
            return;
        }

        TaskExecutor.executeTask(
            getScene(), () -> {
                // TFE, 20200103: we don't show waypoints twice - so if a tracksegment and its track are selected only the track is relevant
                List<GPXMeasurable> uniqueItems = GPXStructureHelper.getInstance().uniqueHierarchyGPXMeasurables(lineItems);
                // TFE, 20200522: during deletion of tracks & segments it can happen that showGPXWaypoints is called from the listener
                // for an "unconsistent" state: track & segements have been dettached from a gpxfile and we now want to show the track segements
                // since the update to the list comes first for the removed track => we want to show "dangeling" items BUT we don't want to do that
                uniqueItems = uniqueItems.stream().filter((GPXMeasurable t) -> {
                        // you either are a gpxfile or you're attached to something at all
                        if (t.isGPXFile() || t.getParent() != null) {
                            return true;
                        } else {
                            return false;
                        }
                    }).collect(Collectors.toList());

                // TFE, 20200103: check if new lineitem <> old one - otherwise do nothing
                // TFE, 20200207: nope, don't do that! stops repaints in case of e.g. deletion of waypoints...
                // EQUAL is more than equal itemlist - its deep equal
        //        if ((gpxWaypointsXML.getUserData() != null) && uniqueItems.equals(gpxWaypointsXML.getUserData())) {
        //            return;
        //        }

                // disable listener for checked changes since it fires for each waypoint...
                removeGPXWaypointListListener();

                if (!CollectionUtils.isEmpty(uniqueItems)) {
                    // collect all waypoints from all segments
                    // use sortedlist in between to getAsString back to original state for unsorted
                    // http://fxexperience.com/2013/08/returning-a-tableview-back-to-an-unsorted-state-in-javafx-8-0/
                    final List<ObservableList<GPXWaypoint>> waypoints = new ArrayList<>();
                    // TFE, 20261228: only once if a file and its tracks are selected, e.g. with shift + click
                    for (GPXLineItem lineItem : uniqueItems) {
                        waypoints.add(lineItem.getCombinedGPXWaypoints(null));
                    }
                    // TODO: automated refresh after insert / delete not working
                    final SortedList<GPXWaypoint> sortedList = new SortedList<>(GPXListHelper.concatObservableList(FXCollections.observableArrayList(), waypoints));
                    sortedList.comparatorProperty().bind(gpxWaypoints.comparatorProperty());

                    gpxWaypoints.setItems(sortedList);
                    gpxWaypoints.setUserData(uniqueItems);
                    // show beginning of list
                    gpxWaypoints.scrollTo(0);
                } else {
                    gpxWaypoints.setItems(FXCollections.observableList(new ArrayList<>()));
                    gpxWaypoints.setUserData(null);
                }
                gpxWaypoints.getSelectionModel().clearSelection();

                if (updateViewer) {
                    GPXTrackviewer.getInstance().setGPXWaypoints(uniqueItems, doFitBounds);
                }
                if (!CollectionUtils.isEmpty(uniqueItems)) {
                    if (!uniqueItems.get(0).isGPXMetadata()) {
                        // show map if not metadata
                        TrackMap.getInstance().setVisible(true);
                        EditGPXMetadata.getInstance().getPane().setVisible(false);
                    } else {
                        // show metadata viewer
                        TrackMap.getInstance().setVisible(false);
                        EditGPXMetadata.getInstance().getPane().setVisible(true);

                        EditGPXMetadata.getInstance().editMetadata(uniqueItems.get(0).getGPXFile());
                    }
                }

                addGPXWaypointListListener();
                setStatusFromWaypoints();
            },
            StatusBar.getInstance());
    }

    public void refillGPXWaypointList(final boolean updateViewer) {
        showGPXWaypoints(getShownGPXMeasurables(), updateViewer, updateViewer);
    }

    private void saveAllFilesAction(final ActionEvent event) {
        // iterate over all files and save them
        gpxFileList.getRoot().getChildren().stream().
            filter((TreeItem<GPXMeasurable> t) -> {
                return (t.getValue().isGPXFile() && t.getValue().hasUnsavedChanges());
            }).forEach((TreeItem<GPXMeasurable> t) -> {
                saveFile(t.getValue());
            });
        refreshGPXFileList();
    }

    public Boolean saveFile(final GPXLineItem item) {
        final boolean result = GPXFileHelper.getInstance().saveFile(item.getGPXFile(), false);

        if (result) {
            item.resetHasUnsavedChanges();
        }
        
        return result;
    }

    public Boolean saveFileAs(final GPXLineItem item) {
        final boolean result = GPXFileHelper.getInstance().saveFile(item.getGPXFile(), true);

        if (result) {
            item.resetHasUnsavedChanges();
        }
        
        return result;
    }

    private Boolean exportFilesAction(final ActionEvent event) {
        Boolean result = true;
        
        // iterate over selected files
        for (GPXFile gpxFile : GPXStructureHelper.getInstance().uniqueGPXFilesFromGPXMeasurables(gpxFileList.getSelectionModel().getSelectedItems())) {
            result = result && exportFile(gpxFile);
        }

        return result;
    }

    public Boolean exportFile(final GPXFile gpxFile) {
        return GPXFileHelper.getInstance().exportFile(gpxFile);
    }


    private Boolean importFilesAction(final ActionEvent event) {
        parseAndAddFiles(GPXFileHelper.getInstance().importFiles());

        return true;
    }
    // TFE, 20261129: package visible for the UI tests - they reuse one started GPXEditor (plan 1)
    Boolean closeAllFiles() {
        Boolean result = true;
        
        // check fo changes that need saving by closing all files
        if (gpxFileList.getRoot() != null) {
            // work on a copy since closeFile removes it from the gpxFileListXML
            final List<TreeItem<GPXMeasurable>> gpxFiles = new ArrayList<>(gpxFileList.getRoot().getChildren());
            for (TreeItem<GPXMeasurable> treeitem : gpxFiles) {
                assert treeitem.getValue().isGPXFile();

                result = result && closeFile(treeitem.getValue().getGPXFile());
            }
        }
        
        return result;
    }

    public Boolean closeFilesAction(final ActionEvent event) {
        // TFE, 20230501: close all selected files
        Boolean result = true;
        
        // check fo changes that need saving by closing all files
        if (gpxFileList.getRoot() != null) {
            // work on a copy since closeFile removes it from the gpxFileListXML
            final List<TreeItem<GPXMeasurable>> gpxFiles = new ArrayList<>(gpxFileList.getSelectionModel().getSelectedItems());
            for (TreeItem<GPXMeasurable> treeitem : gpxFiles) {
                if (treeitem.getValue().isGPXFile()) {
                    result = result && closeFile(treeitem.getValue().getGPXFile());
                }

            }
        }
        
        return result;
    }

    public Boolean closeFile(final GPXLineItem item) {
        if (item == null) {
            return false;
        }
        
        if (item.getGPXFile().hasUnsavedChanges()) {
            // gpxfile has changed - do want to save first?
            if (saveChangesDialog(item.getGPXFile())) {
                saveFile(item);
            }
        }
        
        // remove gpxfile from list
        gpxFileList.removeGPXFile(item.getGPXFile());
        
        // TFE, 20200427: throw away do/undo list for file
        DoUndoManager.getInstance().clear(item.getGPXFile().getUndoKey());
        
        // TFE, 20180111: horrible performance for large gpx files if listener on selection is active
        removeGPXFileListListener();
        gpxFileList.getSelectionModel().clearSelection();
        showGPXWaypoints(null, true, true);
        addGPXFileListListener();
        refreshGPXFileList();
        
        return true;
    }

    private boolean saveChangesDialog(final GPXFile gpxFile) {
        final Stage dialogStage = new Stage();
        dialogStage.initModality(Modality.WINDOW_MODAL);

        Label exitLabel = new Label("Unsaved changes for " + gpxFile.getName() + "! Save them now?");
        exitLabel.setAlignment(Pos.BASELINE_CENTER);

        Button yesBtn = new Button();
        yesBtn.setMnemonicParsing(true);
        yesBtn.setText("_Yes");
        yesBtn.setOnAction((ActionEvent arg0) -> {
            dialogStage.setTitle("Yes");
            dialogStage.close();
        });
        
        Button noBtn = new Button();
        noBtn.setMnemonicParsing(true);
        noBtn.setText("_No");
        noBtn.setOnAction((ActionEvent arg0) -> {
            dialogStage.setTitle("No");
            dialogStage.close();
        });

        HBox hBox = new HBox();
        hBox.setAlignment(Pos.BASELINE_CENTER);
        hBox.setSpacing(40.0);
        hBox.getChildren().addAll(yesBtn, noBtn);

        VBox vBox = new VBox();
        vBox.setSpacing(10.0);
        vBox.setPadding(new Insets(5,5,5,5)); 
        vBox.getChildren().addAll(exitLabel, hBox);

        dialogStage.setScene(new Scene(vBox));
        dialogStage.showAndWait();
        
        return ("Yes".equals(dialogStage.getTitle()));
    }

    private void clearFileAction(final ActionEvent event) {
        // close checks for changes
        closeAllFiles();
        
        gpxFileList.clear();
    }
    
    public void refreshGPXFileList() {
        if (!Platform.isFxApplicationThread()) {
            return;
        }

        removeGPXFileListListener();
        gpxFileList.refresh();
        addGPXFileListListener();
    }

    public void refreshGPXWaypointList() {
        if (!Platform.isFxApplicationThread()) {
            return;
        }

        removeGPXWaypointListListener();
        gpxWaypoints.refresh();
        addGPXWaypointListListener();
    }
    
    public void refresh() {
        if (!Platform.isFxApplicationThread()) {
            return;
        }

        refreshGPXFileList();
        refreshGPXWaypointList();
    }

    public void invertItems(final ActionEvent event) {
        if(gpxFileList.getSelectedGPXMeasurables().isEmpty()) {
            // nothing to delete...
            return;
        }

        // invert items BUT beware what you have already inverted - otherwise you might to invert twice (file & track selected) and end up not inverting
        // so always invert the "highest" node in the hierarchy of selected items - with this you also invert everything below it
        byFile(GPXStructureHelper.getInstance().uniqueHierarchyGPXMeasurables(gpxFileList.getSelectedGPXMeasurables())).forEach((file, items) -> {
            final IDoUndoAction invertAction = new InvertMeasurablesAction(this, items);
            invertAction.doAction();
            
            addDoneAction(invertAction, file.getUndoKey());
        });
    }
    
    public void convertItems(final Event event) {
        if(gpxFileList.getSelectedGPXMeasurables().isEmpty()) {
            // nothing to delete...
            return;
        }

        byFile(GPXStructureHelper.getInstance().uniqueHierarchyGPXMeasurables(gpxFileList.getSelectedGPXMeasurables())).forEach((file, items) -> {
            final IDoUndoAction convertAction = new ConvertMeasurableAction(this, items);
            convertAction.doAction();
            
            addDoneAction(convertAction, file.getUndoKey());
        });
    }
    
    public void playbackItem(final Event event) {
        if (gpxFileList.getSelectedGPXMeasurables().isEmpty()) {
            // nothing to do...
            return;
        }
        
        // use first track / tracksegment of the selection
        Optional<GPXMeasurable> firstTrack = gpxFileList.getSelectedGPXMeasurables().stream().filter((t) -> {
            return t.isGPXTrack() || t.isGPXTrackSegment();
        }).findFirst();
        if (firstTrack.isEmpty()) {
            // nothing to do...
            return;
        }
        
        TrackMap.getInstance().playbackItem(firstTrack.get());
    }
    
    public void mergeFiles(final ActionEvent event) {
        final List<GPXFile> gpxFiles = GPXStructureHelper.getInstance().uniqueGPXFilesFromGPXMeasurables(gpxFileList.getSelectionModel().getSelectedItems());
        
        // confirmation dialogue
        final String gpxFileNames = gpxFiles.stream()
                .map(gpxFile -> gpxFile.getName())
                .collect(Collectors.joining(",\n"));

        final ButtonType buttonMerge = new ButtonType("Merge", ButtonBar.ButtonData.OK_DONE);
        final ButtonType buttonCancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        Optional<ButtonType> saveChanges = 
                ShowAlerts.getInstance().showAlert(
                        Alert.AlertType.CONFIRMATION,
                        "Confirmation",
                        "Do you want to merge the following files?",
                        gpxFileNames,
                        buttonMerge,
                        buttonCancel);

        if (!saveChanges.isPresent() || !saveChanges.get().equals(buttonMerge)) {
            return;
        }

        mergeFiles(gpxFiles);
    }
    
    // after the user has confirmed
    void mergeFiles(final List<GPXFile> gpxFiles) {
        if (gpxFiles.size() > 1) {
            // TFE, 20261226: with undo - part of the history of the first file, it stays in the list (plan 5)
            final IDoUndoAction mergeAction = new MergeFilesAction(this, gpxFileList, gpxFiles);
            mergeAction.doAction();
            addDoneAction(mergeAction, gpxFiles.get(0).getUndoKey());
        }
    }
    
    /**
     * Adds, removes or replaces files in the file list and selects one of them.
     *
     * @param change what to do
     * @param toSelect file to select afterwards - undo and redo work on the file of the selection
     */
    public void changeFileList(final Runnable change, final GPXFile toSelect) {
        removeGPXFileListListener();
        try {
            gpxFileList.getSelectionModel().clearSelection();
            change.run();
            gpxFileList.refresh();
        } finally {
            addGPXFileListListener();
        }
        
        gpxFileList.selectItems(List.of(toSelect));
    }
    
    /**
     * Tells the user why a merge can't be redone.
     *
     * @param closedFiles files of the merge that aren't open any more
     */
    public void explainMissingFiles(final List<GPXFile> closedFiles) {
        final String names = closedFiles.stream().map((t) -> "\"" + t.getName() + "\"").collect(Collectors.joining(", "));
        // later: redo has to be completed first, the dialog would block it
        Platform.runLater(() -> ShowAlerts.getInstance().showAlert(Alert.AlertType.INFORMATION, "Redo", "Merge can't be redone", 
                names + (closedFiles.size() > 1 ? " are" : " is") + " closed. To merge the other files, select them and use Structure > Merge Files."));
    }

    public void mergeDeleteItems(final Event event, final MergeDeleteItems mergeOrDelete) {
        final List<GPXMeasurable> selectedItems = gpxFileList.getSelectedGPXMeasurables();

        // confirmation dialogue
        final String gpxItemNames = selectedItems.stream().
                filter((t) -> {
                    return !t.isGPXFile();
                }).
                // TFE, 20200406: a bit more info, please
                map(item -> item.getCombinedID()+ " - " + item.getName()).
                collect(Collectors.joining(",\n"));

        if (gpxItemNames.isEmpty()) {
            return;
        } else {
            String headerText = "Do you want to ";
            String commandText;
            if (MergeDeleteItems.DELETE.equals(mergeOrDelete)) {
                commandText = "delete";
            } else {
                commandText = "merge";
            }
            headerText += commandText;
            headerText += " the following items?";
            final ButtonType buttonMerge = new ButtonType(commandText.substring(0, 1).toUpperCase() + commandText.substring(1), ButtonBar.ButtonData.OK_DONE);
            final ButtonType buttonCancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
            Optional<ButtonType> doAction = 
                    ShowAlerts.getInstance().showAlert(
                            Alert.AlertType.CONFIRMATION,
                            "Confirmation",
                            headerText,
                            gpxItemNames,
                            buttonMerge,
                            buttonCancel);

            if (!doAction.isPresent() || !doAction.get().equals(buttonMerge)) {
                return;
            }
        }

        mergeDeleteItems(selectedItems, mergeOrDelete);
    }

    // after the user has confirmed
    void mergeDeleteItems(final List<GPXMeasurable> selectedItems, final MergeDeleteItems mergeOrDelete) {
        // TFE, 20261227: done at once and not later - otherwise lists and map are refreshed before anything has changed
        final List<GPXMeasurable> toSelect = new ArrayList<>();
        // before anything is changed: removed segments have no file any more
        final Map<GPXFile, List<GPXMeasurable>> itemsOfFiles = selectedItems.stream().
                collect(Collectors.groupingBy(GPXMeasurable::getGPXFile, LinkedHashMap::new, Collectors.toList()));
        // TFE, 20200407: we might have selected files as well... "delete" closes them - as they are, with all their items
        final List<GPXFile> filesToClose = MergeDeleteItems.DELETE.equals(mergeOrDelete) ? 
                selectedItems.stream().filter(GPXMeasurable::isGPXFile).map(GPXFile.class::cast).toList() : List.of();
        itemsOfFiles.keySet().removeAll(filesToClose);
        
        removeGPXFileListListener();
        startAction();
        try {
            // the selected items might have no file any more in a moment
            gpxFileList.getSelectionModel().clearSelection();
            // we only merge tracks & routes from the same file but not across files
            itemsOfFiles.forEach((gpxFile, items) -> toSelect.addAll(mergeDeleteItems(gpxFile, items, mergeOrDelete)));
            gpxFileList.sort();
        } finally {
            endAction(true);
            addGPXFileListListener();
        }
        
        filesToClose.forEach(this::closeFile);

        // undo works on the file of the selection - so its a file that has been changed
        toSelect.removeIf((t) -> !gpxFileList.isShown(t));
        removeGPXFileListListener();
        gpxFileList.selectItems(toSelect);
        gpxFileList.refresh();
        addGPXFileListListener();
        
        // TFE, 20240705: this might have impacted things that are currently shown
        showGPXWaypoints(toSelect, true, false);
        StatusBar.getInstance().setStatusFromFile(getCurrentUndoKey());
    }
    
    // returns the items to select afterwards: the merged ones, or what the deleted ones belonged to
    private List<GPXMeasurable> mergeDeleteItems(final GPXFile gpxFile, final List<GPXMeasurable> items, final MergeDeleteItems mergeOrDelete) {
        final GPXStructureHelper helper = GPXStructureHelper.getInstance();
        final boolean doMerge = MergeDeleteItems.MERGE.equals(mergeOrDelete);
        final List<GPXTrack> gpxTracks = items.stream().filter(GPXMeasurable::isGPXTrack).map(GPXTrack.class::cast).toList();
        final List<GPXRoute> gpxRoutes = items.stream().filter(GPXMeasurable::isGPXRoute).map(GPXRoute.class::cast).toList();
        // segments might be selected without their tracks
        final List<GPXTrackSegment> gpxTrackSegments = items.stream().
                filter(GPXMeasurable::isGPXTrackSegment).map(GPXTrackSegment.class::cast).toList();
        final Map<GPXTrack, List<GPXTrackSegment>> segmentsOfTracks = gpxTrackSegments.stream().
                collect(Collectors.groupingBy((t) -> t.<GPXTrack>getParent(), LinkedHashMap::new, Collectors.toList()));

        final LineItemAction action;
        final int itemCount = gpxTracks.size() + gpxRoutes.size() + gpxTrackSegments.size();
        if (itemCount == gpxTracks.size()) {
            action = LineItemAction.MERGE_DELETE_TRACKS;
        } else if (itemCount == gpxRoutes.size()) {
            action = LineItemAction.MERGE_DELETE_ROUTES;
        } else if (itemCount == gpxTrackSegments.size()) {
            action = LineItemAction.MERGE_DELETE_TRACKSEGMENTS;
        } else {
            action = LineItemAction.MERGE_DELETE_MEASURABLES;
        }
        changeLists(action, itemCount, List.of(gpxFile), doMerge ? gpxTrackSegments : List.of(), () -> {
            // track segments first
            segmentsOfTracks.forEach((track, segments) -> {
                if (doMerge) {
                    helper.mergeGPXTrackSegments(track, segments);
                } else {
                    helper.deleteGPXMeasurables(track.getGPXTrackSegments(), segments);
                }
            });
            if (doMerge) {
                helper.mergeGPXTracks(gpxFile, gpxTracks);
                helper.mergeGPXRoutes(gpxFile, gpxRoutes);
            } else {
                helper.deleteGPXMeasurables(gpxFile.getGPXTracks(), gpxTracks);
                helper.deleteGPXMeasurables(gpxFile.getGPXRoutes(), gpxRoutes);
            }
        });
        
        // TFE, 2020407: handle metadata as well here
        if (!doMerge && items.stream().anyMatch(GPXMeasurable::isGPXMetadata)) {
            changeMetadata(LineItemAction.MERGE_DELETE_METADATA, gpxFile, null);
        }
        
        final List<GPXMeasurable> result = new ArrayList<>();
        if (doMerge) {
            gpxTracks.stream().findFirst().ifPresent(result::add);
            gpxRoutes.stream().findFirst().ifPresent(result::add);
            segmentsOfTracks.values().stream().map(List::getFirst).filter((t) -> !result.contains(t.<GPXTrack>getParent())).forEach(result::add);
        } else if (itemCount > 0 && itemCount == gpxTrackSegments.size() && items.size() == itemCount) {
            result.addAll(segmentsOfTracks.keySet());
        }
        return result.isEmpty() ? List.of(gpxFile) : result;
    }
    
    public void splitMeasurables(final Event event) {
        // open dialog for split values
        final SplitValue splitValue = EditSplitValues.getInstance().editSplitValues();
        
        if (splitValue == null) {
            // nothing to do
            return;
        }
       
        splitMeasurables(gpxFileList.getSelectedGPXMeasurables(), splitValue);
    }
    
    // after the user has entered the values
    void splitMeasurables(final List<GPXMeasurable> selectedItems, final SplitValue splitValue) {
        // TFE, 20200208: how should tracks be splitted???
        final Map<GPXFile, List<GPXMeasurable>> itemsOfFiles = 
                byFile(selectedItems.stream().filter((t) -> t.isGPXTrackSegment() || t.isGPXRoute()).toList());
        if (itemsOfFiles.isEmpty()) {
            return;
        }
        
        final Map<GPXMeasurable, List<? extends GPXMeasurable>> newParts = new HashMap<>();
        // one step after the other: changeLists explains steps in several files as parts of a move
        final Runnable split = () -> itemsOfFiles.forEach((file, items) -> 
                changeLists(LineItemAction.SPLIT_MEASURABLES, items.size(), List.of(file), 
                        () -> items.forEach((item) -> newParts.put(item, GPXStructureHelper.getInstance().replaceByParts(item, splitValue)))));
        final GPXFile lastFile = selectedItems.getLast().getGPXFile();
        final List<GPXMeasurable> toSelect = changeAndSelect(lastFile, split, 
                (selected) -> selected.stream().<GPXMeasurable>flatMap((t) -> newParts.getOrDefault(t, List.of(t)).stream()).toList());
        showGPXWaypoints(toSelect, true, false);
    }

    private void preferences(final Event event) {
        PreferenceEditor.getInstance().editPreferences();
    }
    
    private void findReplaceStationaries(final Event event) {
        if (gpxWaypoints.getItems().size() < (Integer) GPXEditorPreferences.CLUSTER_COUNT.getAsType()) {
            return;
        }

        if (!ExecuteAlgorithm.getInstance().selectOptions(ProcessType.FINDING.getExecutionLevel())) {
            return;
        }

        final boolean findOnly = ExecuteAlgorithm.getInstance().findOnly();
        
        // waypoints can be from different tracksegments!
        final List<GPXTrackSegment> gpxTrackSegments = GPXStructureHelper.getInstance().uniqueGPXTrackSegmentsFromGPXWaypoints(gpxWaypoints.getItems());
        // TFE, 20261228: of all segments - replacing is one undo step (plan 5b)
        final List<GPXWaypoint> affectedGPXWaypoints = new ArrayList<>();
        for (GPXTrackSegment gpxTrackSegment : gpxTrackSegments) {
            final List<GPXWaypoint> trackwaypoints = gpxTrackSegment.getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXTrackSegment);
            if (trackwaypoints.size() < (Integer) GPXEditorPreferences.CLUSTER_COUNT.getAsType()) {
                continue;
            }

            final List<GPXWaypointNeighbours> clusters = 
                    WaypointClustering.getInstance().findStationaries(
                            trackwaypoints, 
                            GPXEditorPreferences.CLUSTER_RADIUS.getAsType(),
                            GPXEditorPreferences.CLUSTER_COUNT.getAsType(), 
                            GPXEditorPreferences.CLUSTER_DURATION.getAsType());

            // highlighting is done for center as well - replacing not
            affectedGPXWaypoints.addAll(waypointsOfClusters(clusters, trackwaypoints, findOnly));
        }
        
        if (!findOnly) {
            // delegate so that do/undo can be used
            deleteWaypoints(affectedGPXWaypoints);
            return;
        }
        affectedGPXWaypoints.forEach((waypoint) -> waypoint.setHighlight(true));

        showGPXWaypoints(getShownGPXMeasurables(), true, false);
        // TFE, 20261223: the rows of the same waypoints aren't updated otherwise - no highlight (finding at the check of plan 4)
        refreshGPXWaypointList();
    }

    private static List<GPXWaypoint> waypointsOfClusters(final List<GPXWaypointNeighbours> clusters, final List<GPXWaypoint> wayPoints, final boolean withCenter) {
        final List<GPXWaypoint> result = new ArrayList<>();
        for (GPXWaypointNeighbours cluster : clusters) {
            final int index = cluster.getCenterIndex();
            for (int i = index - cluster.getBackwardCount(); i <= index + cluster.getForwardCount(); i++) {
                if (withCenter || i != index) {
                    result.add(wayPoints.get(i));
                }
            }
        }
        return result;
    }

    public void centerMapOnWaypoints() {
        final List<GPXWaypoint> waypoints = new ArrayList<>(gpxWaypoints.getSelectionModel().getSelectedItems());
        final GPXWaypoint centerPoint = WaypointClustering.closestToCenter(waypoints);
        
        // and now pan to this waypoint
        TrackMap.getInstance().panTo(centerPoint.getLatitude(), centerPoint.getLongitude());
    }
    
    public void replaceByCenter() {
        // get seleced waypoint indices
        final List<Integer> selectedIndices = new ArrayList<>(gpxWaypoints.getSelectionModel().getSelectedIndices());
        final List<GPXWaypoint> waypoints = new ArrayList<>(gpxWaypoints.getItems());
        // just to be on the safe side...
        Collections.sort(selectedIndices);

        if (selectedIndices.size() < 3) {
            return;
        }

        TaskExecutor.executeTask(getScene(), () -> {
            // make sure we only include waypoints from track segments
            final List<Integer> trackIndices = selectedIndices.stream().filter((t) -> {
                return waypoints.get(t).getParent().isGPXTrackSegment();
            }).collect(Collectors.toList());        

            // find start & end of selected clusterMap AND determine center
            // AND keep in mind that track segment might change during the loop
            final Map<GPXTrackSegment, List<GPXWaypointNeighbours>> clusterMap = new HashMap<>();

            // https://stackoverflow.com/a/39873051
            int start = trackIndices.get(0);
            int end = trackIndices.get(0);
            int last = trackIndices.get(trackIndices.size()-1);
            GPXTrackSegment prevTrackSegment = (GPXTrackSegment) waypoints.get(start).getParent();
            GPXTrackSegment trackSegment;

            for (int rev : trackIndices) {
                trackSegment = (GPXTrackSegment) waypoints.get(rev).getParent();

                if (rev - end > 1 || rev == last || !trackSegment.equals(prevTrackSegment)) {
                    // break in range OR end of list OR break in track segment

                    int endIndex = end;
                    // and there is always a spcial case... in the case of the end of the list end hasn't been incremented yet
                    if (rev == last) {
                        endIndex = last;
                    }
                    // it takes three for a cluster
                    if (endIndex > start + 1) {
                        final GPXWaypoint centerPoint = WaypointClustering.closestToCenter(waypoints.subList(start, endIndex));
                        // need to re-base all posiions to start of track segment...
                        final int centerPointIndex = prevTrackSegment.getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXTrackSegment).indexOf(centerPoint);
                        // don't use width or similar here, since rounding will kill you for an even number of points in range
                        final int startPointIndex = prevTrackSegment.getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXTrackSegment).indexOf(waypoints.get(start));
                        final int endPointIndex = startPointIndex - start + endIndex;

                        // add to existing list for track segment or create new one
                        final GPXWaypointNeighbours neighbours = 
                                new GPXWaypointNeighbours(centerPoint, centerPointIndex, centerPointIndex-startPointIndex, endPointIndex-centerPointIndex);
                        if (clusterMap.containsKey(prevTrackSegment)) {
                            clusterMap.get(prevTrackSegment).add(neighbours);
                        } else {
                            final List<GPXWaypointNeighbours> clusters = new ArrayList<>(List.of(neighbours));
                            clusterMap.put(prevTrackSegment, clusters);
                        }
                    }
                    start = rev;
                    prevTrackSegment = trackSegment;
                }
                end = rev;
            }

            // replace all that are not center - TFE, 20261228: of all segments in one undo step (plan 5b)
            deleteWaypoints(clusterMap.entrySet().stream().
                    flatMap((entry) -> waypointsOfClusters(
                            entry.getValue(), 
                            entry.getKey().getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXTrackSegment), 
                            false).stream()).
                    toList());
        },
        StatusBar.getInstance());
    }
    
    public void selectHighlightedWaypoints() {
        TaskExecutor.executeTask(
            getScene(), () -> {
//                System.out.println("selectHighlightedWaypoints: " + Instant.now());
                // disable listener for checked changes since it fires for each waypoint...
                removeGPXWaypointListListener();

                gpxWaypoints.getSelectionModel().clearSelection();
//                System.out.println("after clearSelection(): " + Instant.now());

                int index = 0;
                final List<Integer> selectedList = new ArrayList<>();
                for (GPXWaypoint waypoint : gpxWaypoints.getItems()){
                    if (waypoint.isHighlight()) {
                        selectedList.add(index);
                    }
                    index++;
                }
//                System.out.println("after selectedList.add(): " + selectedList.size() + ", " + Instant.now());
                // fastest way to select a number of indices... but still slow for many
                // waiting for https://github.com/openjdk/jfx/pull/127 to be included...
                gpxWaypoints.getSelectionModel().selectIndices(-1, ArrayUtils.toPrimitive(selectedList.toArray(NO_INTS)));
//                System.out.println("after selectIndices(): " + Instant.now());

                GPXTrackviewer.getInstance().setSelectedGPXWaypoints(gpxWaypoints.getSelectionModel().getSelectedItems(), false, false, false);
//                System.out.println("after setSelectedGPXWaypoints(): " + Instant.now());

                addGPXWaypointListListener();
                setStatusFromWaypoints();
//                System.out.println("done: " + Instant.now());
            },
            StatusBar.getInstance());
    }
    
    public void invertSelectedWaypoints() {
        final IDoUndoAction invertAction = new InvertSelectedWaypointsAction(this, gpxWaypoints.getItems(), gpxWaypoints.getSelectionModel());
        invertAction.doAction();
        
        addDoneAction(invertAction, getCurrentUndoKey());
    }

    public void createRouteFromSelectedWaypoints() {
        // get seleced waypoints
        final List<GPXWaypoint> waypoints = new ArrayList<>(gpxWaypoints.getSelectionModel().getSelectedItems());

        if (waypoints.isEmpty()) {
            return;
        }

        // use first waypoints file to create route in
        final GPXFile file = waypoints.get(0).getGPXFile();
        final List<GPXMeasurable> toSelect = changeAndSelect(file, () -> changeLists(LineItemAction.INSERT_MEASURABLES, 1, List.of(file), () -> {
            final GPXRoute route = GPXRoute.fromGPXWaypoints(file, waypoints);
            route.setName("New route" + (file.getGPXRoutes().size() + 1));
            file.getGPXRoutes().add(route);
        }), UnaryOperator.identity());
        
        if (toSelect.contains(file)) {
            // the new route is part of what is shown
            showGPXWaypoints(toSelect, true, false);
        }
    }
    
    private void processGPXMeasurables(final Event event, final ProcessType processType) {
        if (!ExecuteAlgorithm.getInstance().selectOptions(processType.getExecutionLevel(), processType.withFindOption())) {
            return;
        }

        if (ExecuteAlgorithm.getInstance().findOnly()) {
            // waypoints can be from different tracksegments!
            final List<GPXTrackSegment> gpxTrackSegments = GPXStructureHelper.getInstance().uniqueGPXTrackSegmentsFromGPXWaypoints(gpxWaypoints.getItems());
            for (GPXTrackSegment gpxTrackSegment : gpxTrackSegments) {
                final List<GPXWaypoint> trackwaypoints = gpxTrackSegment.getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXTrackSegment);
                Boolean keep[];
                
                switch (processType) {
                    case FIXING:
                        keep = GarminCrapFilter.applyFilter(trackwaypoints, 
                                GPXEditorPreferences.FIX_DISTANCE.getAsType());
                        break;
                    case REDUCING:
                        keep = WaypointReduction.apply(trackwaypoints, 
                                (WaypointReduction.ReductionAlgorithm) GPXEditorPreferences.REDUCTION_ALGORITHM.getAsType(),
                                GPXEditorPreferences.REDUCE_EPSILON.getAsType());
                        break;
                    default:
                        keep = new Boolean[trackwaypoints.size()];
                        Arrays.fill(keep, true);
                }

//                System.out.println("GPXTrackSegment: " + trackwaypoints.get(0).getCombinedID());
//                System.out.println("keep1: " + keep1.length + ", " + Arrays.toString(keep1));

                int index = 0;
                for (GPXWaypoint gpxWaypoint : trackwaypoints) {
                    // point would be removed the algorithm flagged it
                    gpxWaypoint.setHighlight(!keep[index]);
                    
//                    if (keep1[index]) {
//                        System.out.println(index);
//                    }

                    index++;
                }
            }

            gpxWaypoints.refresh();
        } else {
            final boolean fileLevel = ExecuteAlgorithm.ExecutionLevel.FILES_OF_ITEMS.equals(ExecuteAlgorithm.getInstance().getExecutionLevel());

            List<? extends GPXMeasurable> gpxLineItems;
            if (fileLevel) {
                gpxLineItems = GPXStructureHelper.getInstance().uniqueGPXFilesFromGPXMeasurables(gpxFileList.getSelectionModel().getSelectedItems());
            } else {
                gpxLineItems = GPXStructureHelper.getInstance().uniqueGPXParentsFromGPXMeasurables(gpxFileList.getSelectionModel().getSelectedItems());
            }

            startAction();
            switch (processType) {
                case FIXING:
                    GPXStructureHelper.getInstance().fixGPXMeasurables(gpxLineItems,
                            GPXEditorPreferences.FIX_DISTANCE.getAsType());
                    break;
                case REDUCING:
                    GPXStructureHelper.getInstance().reduceGPXMeasurables(gpxLineItems,
                            GPXEditorPreferences.REDUCTION_ALGORITHM.getAsType(),
                            GPXEditorPreferences.REDUCE_EPSILON.getAsType());
                    break;
                case SMOOTHING:
                    GPXStructureHelper.getInstance().smoothGPXMeasurables(gpxLineItems,
                            GPXEditorPreferences.SMOOTHING_ALGORITHM.getAsType());
                    break;
                case MATCHING:
                    GPXStructureHelper.getInstance().matchGPXMeasurables(gpxLineItems,
                            GPXEditorPreferences.MATCHING_ALGORITHM.getAsType());
                    break;
                default:
            }
            endAction(true);
            
            refreshGPXFileList();
            refillGPXWaypointList(true);
        }
    }

    private void showDistributions(final Event event) {
        // works only for one track segment and its waypoints
        final List<GPXWaypoint> waypoints = new ArrayList<>();
        GPXMeasurable item = gpxFileList.getSelectionModel().getSelectedItem().getValue();
        
        switch (item.getType()) {
            case GPXFile:
            case GPXTrack:
            case GPXTrackSegment:
                waypoints.addAll(item.getCombinedGPXWaypoints(GPXLineItem.GPXLineItemType.GPXTrack));
                break;
            default:
                break;
        }
        
        if (DistributionViewer.getInstance().showDistributions(waypoints)) {
            showGPXWaypoints(Arrays.asList(item), true, true);
        }
    }
    
    private void showStatistics(final Event event) {
        final GPXLineItem item = gpxFileList.getSelectionModel().getSelectedItem().getValue();
        if (!item.isGPXMetadata() && !item.isGPXRoute()) {
            StatisticsViewer.getInstance().showStatistics((GPXMeasurable) gpxFileList.getSelectionModel().getSelectedItem().getValue());
        }
    }
    
    public void editGPXWaypoints(final List<GPXWaypoint> gpxWaypoints) {
        EditGPXWaypoints.getInstance().editWaypoints(gpxWaypoints);
    }

    public void updateGPXWaypoints(final List<GPXWaypoint> gpxWaypoints) {
        GPXTrackviewer.getInstance().updateGPXWaypoints(gpxWaypoints);
    }
    
    public void interpolateGPXWaypoints(final List<GPXWaypoint> gpxWaypoints, final UpdateInformation info) {
        InterpolateGPXWaypoints.getInstance().interpolateWaypoints(gpxWaypoints, info);
    }

    public void showHorizon(final IGeoCoordinate location) {
        PanoramaViewer.getInstance().showPanorama(location);
    }

    private void assignSRTMHeight(final Event event, final boolean fileLevel) {
        List<? extends GPXMeasurable> gpxLineItems;
        if (fileLevel) {
            gpxLineItems = GPXStructureHelper.getInstance().uniqueGPXFilesFromGPXMeasurables(gpxFileList.getSelectionModel().getSelectedItems());
        } else {
            gpxLineItems = GPXStructureHelper.getInstance().uniqueGPXParentsFromGPXMeasurables(gpxFileList.getSelectionModel().getSelectedItems());
        }

        startAction();
        final boolean result = AssignElevation.getInstance().assignElevation(
                getHostServices(),
                gpxLineItems);
        endAction(result);

        elevationsAssigned(result);
    }

    /**
     * TFE, 20261129: after "Assign SRTM height values" - separate for the UI tests.
     *
     * @param result true if elevations were assigned
     */
    void elevationsAssigned(final boolean result) {
        if (result) {
            refresh();
            // TFE, 20261129: map and charts as well - a track without elevations had no data in its height chart
            // (finding at the check of plan 2a)
            refillGPXWaypointList(true);
        }
    }

    private void showSRTMData(final Event event) {
        SRTMDataViewer.getInstance().showSRTMData();
    }
    
    private void heightForCoordinate(final Event event) {
        FindElevation.getInstance().findElevation(getHostServices());
    }
    
    public HostServices getHostServices() {
        // TODO: remove ugly hack to pass HostServices
        return ObjectsHelper.uncheckedCast(gpxFileList.getScene().getWindow().getProperties().get("hostServices"));
    }

    //
    // support callback functions for other classes
    // 
    public void selectGPXWaypoints(final List<GPXWaypoint> waypoints, final Boolean highlightIfHidden, final Boolean useLineMarker, final boolean panTo) {
//        System.out.println("selectGPXWaypoints: " + waypoints.size() + ", " + Instant.now());

        TaskExecutor.executeTask(
            getScene(), () -> {
    //            System.out.println("========================================================");
    //            System.out.println("Start select: " + Instant.now());

                // disable listener for checked changes since it fires for each waypoint...
                removeGPXWaypointListListener();
                gpxWaypoints.getSelectionModel().clearSelection();

                if (waypoints != null && !waypoints.isEmpty()) {
                    // TFE, 20191124: select by value is very slow...
                    // see https://stackoverflow.com/a/27445277
            //        for (GPXWaypoint waypoint : waypoints) {
            //            gpxWaypointsXML.getSelectionModel().select(waypoint);
            //        }
                    // Allocating an array to store indexes
                    final int[] idx = new int[waypoints.size()];
                    int p = 0;
                    // Performance tuning to move selected items into a set 
                    // (faster contains calls)
                    final Set<GPXWaypoint> s = new HashSet<>(waypoints);

                    // Iterating over items in target list (but only once!)
                    for (int i = 0; i < gpxWaypoints.getItems().size(); i++) {
                        if (s.contains(gpxWaypoints.getItems().get(i))) {
                            // and adding to the list of indexes when selected
                            idx[p++] = i;
                        }
                    }

                    // TFE, 20191205: tried using selectRange but thats not faster
                    // TFE, 20191206: tried using selectAll but thats not faster
                    // probably have to wait for fix of https://bugs.openjdk.java.net/browse/JDK-8197991

                    // Calling the more effective index-based selection setter
                    gpxWaypoints.getSelectionModel().selectIndices(-1, idx);

                    // move to first selected waypoint
                    gpxWaypoints.scrollTo(waypoints.get(0));
                }
    //            System.out.println("End select:   " + Instant.now());

                GPXTrackviewer.getInstance().setSelectedGPXWaypoints(waypoints, highlightIfHidden, useLineMarker, panTo);

                addGPXWaypointListListener();
                setStatusFromWaypoints();
            },
            StatusBar.getInstance());
    }
    
    public List<GPXMeasurable> getShownGPXMeasurables () {
        return ObjectsHelper.uncheckedCast(gpxWaypoints.getUserData());
    }
    
    // support for long-running actions that can happen on different files
    private Map<String, DoUndoActionList> myActionList = new HashMap<>();
    private boolean runningAction = false;
    // TFE, 20261228: calls of showChangedWaypoints (plan 5b)
    private int waypointChangeCount = 0;
    
    private String actionKey(final String ... key) {
        if (key == null) {
            return getCurrentUndoKey();
        }
        if (key.length != 1 || key[0] == null || key[0].isEmpty()) {
            return getCurrentUndoKey();
        }
        
        return key[0];
    }
    
    // start a multipart action
    private boolean startAction() {
        if (!useTransactions) {
            return true;
        }
        
        if (runningAction) {
            return false;
        }

        myActionList = new HashMap<>();
        runningAction = true;

        return true;
    }
    
    // end a multipart action and store
    private boolean endAction(final boolean commit) {
        if (!useTransactions) {
            return true;
        }
        
        if (!runningAction) {
            return false;
        }

        if (commit) {
            for (String fileName : myActionList.keySet()) {
                final DoUndoActionList actionList = myActionList.get(fileName);
                // keep track how often the individual actions have been done/undone
                actionList.setDoneCountFromActions();
                actionList.setUndoneCountFromActions();
                
                if (actionList.doneCount() > 0) {
                    // only add to list if really executed at least once
                    DoUndoManager.getInstance().addDoneAction(actionList, fileName);
                }
            }
        }
        runningAction = false;

        return true;
    }
    
    public boolean isRunningAction() {
        return runningAction;
    }
    
    // add to multipart action or store
    private boolean addDoneAction(final IDoUndoAction action, final String ... key) {
        if (!useTransactions) {
            return true;
        }
        
        final String fileName = actionKey(key);
        
        if (runningAction) {
            if (!myActionList.containsKey(fileName)) {
                myActionList.put(fileName, new DoUndoActionList());
            }
            myActionList.get(fileName).addAction(action);
        } else {
            DoUndoManager.getInstance().addDoneAction(action, key);
        }

        return true;
    }
    
    public Scene getScene() {
        // TFE: 20200628: if we have a cmd line parameter the UI might not yet fully initialized
        if (Platform.isFxApplicationThread() && getWindow() != null) {
            return getWindow().getScene();
        } else {
            return null;
        }
    }
    
    // TFE, 20221227: support for dragging gpx files over map, ...
    public void onDragOver(final DragEvent event) {
        gpxFileList.onDragOver(event);
    }

    public void onDragDropped(final DragEvent event) {
        gpxFileList.onDragDropped(event);
    }
}
