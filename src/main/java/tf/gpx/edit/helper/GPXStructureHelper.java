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
package tf.gpx.edit.helper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javafx.collections.ObservableList;
import javafx.scene.control.TreeItem;
import org.apache.commons.collections4.CollectionUtils;
import tf.gpx.edit.algorithms.WaypointMatching;
import tf.gpx.edit.algorithms.reducer.WaypointReduction;
import tf.gpx.edit.algorithms.smoother.WaypointSmoothing;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.items.GPXLineItemHelper;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXRoute;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXTrackSegment;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.items.IGPXLineItemVisitor;
import tf.gpx.edit.main.GPXEditor;
import tf.gpx.edit.values.SplitValue;
import tf.gpx.edit.values.SplitValue.SplitType;
import tf.gpx.edit.worker.GPXDeleteEmptyLineItemsWorker;
import tf.gpx.edit.worker.GPXFixGarminCrapWorker;
import tf.gpx.edit.worker.GPXMatchingWorker;
import tf.gpx.edit.worker.GPXReductionWorker;
import tf.gpx.edit.worker.GPXSmoothingWorker;

/**
 *
 * @author Thomas
 */
public class GPXStructureHelper {
    private final static GPXStructureHelper INSTANCE = new GPXStructureHelper();
    
    public static final String GPX_EXT = "gpx";
    public static final String KML_EXT = "kml";
    public static final String CSV_EXT = "csv";
    public static final String BAK_EXT = ".bak";
    public static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyyMMDD-HHmmss"); 

    private static final String MERGED_FILE_NAME = "Merged.gpx";
    private static final String MERGED_TRACK_NAME = "Merged Track";
    private static final String MERGED_ROUTE_NAME = "Merged Route";
    
    private GPXEditor myGPXEditor;
    
    private GPXStructureHelper() {
        super();
    }

    public static GPXStructureHelper getInstance() {
        return INSTANCE;
    }

    public void setCallback(final GPXEditor editor) {
        myGPXEditor = editor;
    }

    public void fixGPXMeasurables(final List<? extends GPXMeasurable> gpxLineItems, final double distance) {
        runVisitor(gpxLineItems, new GPXFixGarminCrapWorker(distance));
    }

    public void smoothGPXMeasurables(final List<? extends GPXMeasurable> gpxLineItems, final WaypointSmoothing.SmoothingAlgorithm algorithm) {
        runVisitor(gpxLineItems, new GPXSmoothingWorker(algorithm));
    }

    public void reduceGPXMeasurables(final List<? extends GPXMeasurable> gpxLineItems, final WaypointReduction.ReductionAlgorithm algorithm, final double epsilon) {
        runVisitor(gpxLineItems, new GPXReductionWorker(algorithm, epsilon));
    }

    public void matchGPXMeasurables(final List<? extends GPXMeasurable> gpxLineItems, final WaypointMatching.MatchingAlgorithm algorithm) {
        runVisitor(gpxLineItems, new GPXMatchingWorker(algorithm));
    }

    public void deleteEmptyGPXTrackSegments(final List<GPXFile> gpxFiles, int deleteCount) {
        runVisitor(gpxFiles, new GPXDeleteEmptyLineItemsWorker(deleteCount));
    }
    
    public void runVisitor(final List<? extends GPXLineItem> gpxLineItems, final IGPXLineItemVisitor visitor) {
        // TFE, 20200427: for do/undo all changes must run over central location
        visitor.setCallback(myGPXEditor);
        for (GPXLineItem gpxLineItem : gpxLineItems) {
            gpxLineItem.acceptVisitor(visitor);
        }
    }

    public GPXFile mergeGPXFiles(final List<GPXFile> gpxFiles) {
        // take first, rename and add all other tracks to it
        final GPXFile mergedGPXFile = gpxFiles.get(0);
        mergedGPXFile.setName(MERGED_FILE_NAME);

        final List<GPXTrack> mergedGPXTracks = mergedGPXFile.getGPXTracks();
        // add routes and waypoints as well!
        final List<GPXRoute> mergedGPXRoutes = mergedGPXFile.getGPXRoutes();
        final List<GPXWaypoint> mergedGPXWaypoints = mergedGPXFile.getGPXWaypoints();
        for (GPXFile gpxFile : gpxFiles.subList(1, gpxFiles.size())) {
            mergedGPXTracks.addAll(gpxFile.getGPXTracks());
            mergedGPXRoutes.addAll(gpxFile.getGPXRoutes());
            mergedGPXWaypoints.addAll(gpxFile.getGPXWaypoints());
        }
        
        return mergedGPXFile;
    }
    
    /**
     * Merges tracks of a file into the first one, the others are removed. They keep their content - they might be on the clipboard.
     *
     * @param gpxFile file with the tracks
     * @param gpxTracks tracks to merge, in this order
     */
    public void mergeGPXTracks(final GPXFile gpxFile, final List<GPXTrack> gpxTracks) {
        if (gpxTracks.isEmpty()) {
            return;
        }
        final GPXTrack mergedGPXTrack = gpxTracks.get(0);
        final List<GPXTrack> otherGPXTracks = new ArrayList<>(gpxTracks.subList(1, gpxTracks.size()));
        
        final List<GPXTrackSegment> gpxTrackSegments = new ArrayList<>();
        for (GPXTrack gpxTrack : otherGPXTracks) {
            gpxTrackSegments.addAll(gpxTrack.getGPXTrackSegments());
        }
        mergedGPXTrack.setName(MERGED_TRACK_NAME);
        addToParent(mergedGPXTrack, mergedGPXTrack.getGPXTrackSegments(), gpxTrackSegments);
        deleteFromParent(gpxFile.getGPXTracks(), otherGPXTracks);
    }

    /**
     * Merges segments of a track into the first one, the others are removed. They keep their content - they might be on the clipboard.
     *
     * @param gpxTrack track with the segments
     * @param gpxTrackSegments segments to merge, in this order
     */
    public void mergeGPXTrackSegments(final GPXTrack gpxTrack, final List<GPXTrackSegment> gpxTrackSegments) {
        mergeWaypoints(gpxTrack.getGPXTrackSegments(), gpxTrackSegments);
    }

    /**
     * Merges routes of a file into the first one, the others are removed. They keep their content - they might be on the clipboard.
     *
     * @param gpxFile file with the routes
     * @param gpxRoutes routes to merge, in this order
     */
    public void mergeGPXRoutes(final GPXFile gpxFile, final List<GPXRoute> gpxRoutes) {
        if (gpxRoutes.isEmpty()) {
            return;
        }
        gpxRoutes.get(0).setName(MERGED_ROUTE_NAME);
        mergeWaypoints(gpxFile.getGPXRoutes(), gpxRoutes);
    }
    
    private static <T extends GPXMeasurable> void mergeWaypoints(final List<T> siblings, final List<T> items) {
        if (items.isEmpty()) {
            return;
        }
        final T mergedItem = items.get(0);
        final List<T> otherItems = new ArrayList<>(items.subList(1, items.size()));
        
        final List<GPXWaypoint> gpxWaypoints = new ArrayList<>();
        for (T item : otherItems) {
            gpxWaypoints.addAll(item.getGPXWaypoints());
        }
        addToParent(mergedItem, mergedItem.getGPXWaypoints(), gpxWaypoints);
        deleteFromParent(siblings, otherItems);
    }
    
    private static <T extends GPXLineItem> void addToParent(final GPXLineItem parent, final List<T> children, final List<T> items) {
        // before they are added: the listeners of the lists look at the parents
        items.forEach((item) -> item.setParent(parent));
        children.addAll(items);
    }

    /**
     * Removes tracks, segments or routes from their parent, they keep their content.
     *
     * @param <T> type of the items
     * @param siblings list of the parent
     * @param items items to remove from it
     */
    public <T extends GPXMeasurable> void deleteGPXMeasurables(final List<T> siblings, final List<T> items) {
        deleteFromParent(siblings, new ArrayList<>(items));
    }
    
    private static <T extends GPXMeasurable> void deleteFromParent(final List<T> siblings, final List<T> items) {
        // performance: convert to hashset since its contains() is way faster
        siblings.removeAll(new LinkedHashSet<>(items));
        items.forEach((item) -> item.setParent(null));
    }
    
    /**
     * Splits the segment or route of a waypoint: the points behind it go into a new segment or route.
     *
     * @param waypoint last waypoint to stay
     * @return the new segment or route, null if there is nothing to split
     */
    public GPXMeasurable splitBelow(final GPXWaypoint waypoint) {
        // split only track segments and routes
        if (waypoint.getParent() instanceof GPXTrackSegment segment) {
            final GPXTrack track = segment.getParent();
            return splitBelow(waypoint, segment, track.getGPXTrackSegments(), () -> new GPXTrackSegment(track));
        } else if (waypoint.getParent() instanceof GPXRoute route) {
            return splitBelow(waypoint, route, route.getGPXFile().getGPXRoutes(), () -> new GPXRoute(route.getGPXFile()));
        } else {
            return null;
        }
    }
    
    private static <T extends GPXMeasurable> T splitBelow(final GPXWaypoint waypoint, final T item, final ObservableList<T> siblings, final Supplier<T> newItem) {
        final ObservableList<GPXWaypoint> gpxWaypoints = item.getGPXWaypoints();
        final int splitIndex = gpxWaypoints.indexOf(waypoint) + 1;
        if (splitIndex == gpxWaypoints.size()) {
            return null;
        }
        
        final List<GPXWaypoint> newGPXWaypoints = new ArrayList<>(gpxWaypoints.subList(splitIndex, gpxWaypoints.size()));
        gpxWaypoints.remove(splitIndex, gpxWaypoints.size());
        final T result = newItem.get();
        addToParent(result, result.getGPXWaypoints(), newGPXWaypoints);
        siblings.add(siblings.indexOf(item) + 1, result);
        return result;
    }
    
    public <T extends GPXMeasurable> List<T> splitGPXLineItem(final T gpxLineItem, final SplitValue splitValue) {
        final List<T> result = new ArrayList<>();

        // we can only split tracks, tracksegments, routes
        if (!gpxLineItem.isGPXTrackSegment() && !gpxLineItem.isGPXRoute()) {
            result.add(gpxLineItem);
            
            return result;
        }
        
        // go through list of waypoints and decide on split base on parameters
        final SplitType type = splitValue.getType();
        final double value = splitValue.getValue();
        
        double curValue = 0.0;
        T curItem = gpxLineItem.cloneMe(false);
        result.add(curItem);
        for (GPXWaypoint waypoint : gpxLineItem.getCombinedGPXWaypoints(null)) {
            if (SplitType.SplitByDistance.equals(type)) {
                curValue += waypoint.getDistance();
            } else {
                curValue += Double.valueOf(waypoint.getCumulativeDuration()) / 1000.0;
            }
            
            if (curValue > value) {
                // split, clone, ... - whatever is necessary
                
                curValue = 0.0;
                curItem = gpxLineItem.cloneMe(false);
                result.add(curItem);
            }
            
            curItem.getGPXWaypoints().add(waypoint.cloneMe(false));
        }
        
        return result;
    }
    
    /**
     * Splits a segment or route and puts the parts in its place.
     *
     * @param item segment or route
     * @param splitValue where to split
     * @return the new parts - only the item itself, unchanged, if it is too short to be split
     */
    public List<? extends GPXMeasurable> replaceByParts(final GPXMeasurable item, final SplitValue splitValue) {
        if (item instanceof GPXTrackSegment segment) {
            return replaceByParts(segment, segment.<GPXTrack>getParent().getGPXTrackSegments(), splitValue);
        } else {
            return replaceByParts((GPXRoute) item, item.getGPXFile().getGPXRoutes(), splitValue);
        }
    }
    
    private <T extends GPXMeasurable> List<T> replaceByParts(final T item, final List<T> siblings, final SplitValue splitValue) {
        final List<T> parts = splitGPXLineItem(item, splitValue);
        if (parts.size() < 2) {
            return List.of(item);
        }
        
        final GPXLineItem parent = item.getParent();
        parts.forEach((part) -> part.setParent(parent));
        siblings.addAll(siblings.indexOf(item), parts);
        deleteFromParent(siblings, List.of(item));
        return parts;
    }
    
    public List<GPXFile> uniqueGPXFilesFromGPXMeasurables(final ObservableList<TreeItem<GPXMeasurable>> selectedItems) {
        // get selected files uniquely from selected items
        return selectedItems.stream().map((item) -> {
            return item.getValue().getGPXFile();
        }).distinct().collect(Collectors.toList());
    }

    public List<GPXTrackSegment> uniqueGPXTrackSegmentsFromGPXWaypoints(final List<GPXWaypoint> gpxWaypoints) {
        // get selected files uniquely from selected items
        Set<GPXTrackSegment> trackSet = new LinkedHashSet<>();
        for (GPXWaypoint gpxWaypoint : gpxWaypoints) {
            trackSet.addAll(gpxWaypoint.getGPXTrackSegments());
        }
        
        return trackSet.stream().collect(Collectors.toList());
    }
    
    public List<GPXMeasurable> uniqueGPXParentsFromGPXMeasurables(final ObservableList<TreeItem<GPXMeasurable>> selectedItems) {
        final List<GPXMeasurable> result = new ArrayList<>();

        // look out for a few special cases:
        // file is selected and track as well -> don't add track
        // file is selected and tracksegment as well -> don't add track
        // file is selected and route as well -> don't add route
        // track is selected and tracksegment as well -> don't add tracksegment
        
        // approach:
        // 1) items are sorted "ascending"
        // 2) add "upper" ids first
        // 3) check per item if parent or parents parent is in the list, add only if not
        final List<GPXMeasurable> sortedItems = 
                selectedItems.stream().map((item) -> {
                    return item.getValue();
                }).collect(Collectors.toList());
        
        for (GPXMeasurable item : sortedItems) {
            // iterate over all parents and check if they're already in the list
            boolean doAdd = true;
            GPXMeasurable parent = item.getParent();
            while (parent != null) {
                if (result.contains(parent)) {
                    doAdd = false;
                    break;
                }
                parent = parent.getParent();
            }
            
            if (doAdd) {
                result.add(item);
            }
        }
        return result;
    }
    
    public List<GPXMeasurable> uniqueHierarchyGPXMeasurables(final List<GPXMeasurable> lineItems) {
        // only use "highest" node in hierarchy and discard all child nodes in list - this is required
        // 1) to avoid to show waypoints twice in case parent and child items are selected
        // 2) when inverting selected items in order to avoid invertion of parent and child items waypoints
        final List<GPXMeasurable> uniqueItems = new ArrayList<>();
        
        if(!CollectionUtils.isEmpty(lineItems)) {
            // invert items BUT beware what you have already inverted - otherwise you might to invert twice (file & track selected) and end up not inverting
            // so always invert the "highest" node in the hierarchy of selected items - with this you also invert everything below it
            lineItems.sort(Comparator.comparing(o -> o.getType()));

            // add all items that are not childs of previous items to result
            for (GPXMeasurable lineItem : lineItems) {
                boolean isChild = false;

                for (GPXLineItem uniqueItem : uniqueItems) {
                    if (GPXLineItemHelper.isChildOf(lineItem, uniqueItem)) {
                        isChild = true;
                        break;
                    }
                }
                if (!isChild) {
                    uniqueItems.add(lineItem);
                }
            }
        }

        return uniqueItems;
    }
}
