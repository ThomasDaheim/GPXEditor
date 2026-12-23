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
package tf.gpx.edit.items;

import java.text.DecimalFormat;
import java.text.Format;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.LongSummaryStatistics;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import org.apache.commons.lang3.math.NumberUtils;
import org.magicwerk.brownies.collections.GapList;
import tf.gpx.edit.extension.IStylableItem;
import tf.gpx.edit.extension.LineStyle;

/**
 *
 * @author Thomas
 */
public abstract class GPXLineItem implements IStylableItem {
    // output format for data
    public static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss z"); 
    public static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("HH:mm:ss"); 
    public static final DecimalFormat DURATION_FORMAT = new DecimalFormat("00"); 
    public static final DecimalFormat DOUBLE_FORMAT_3 = new DecimalFormat("0.000"); 
    public static final DecimalFormat DOUBLE_FORMAT_2 = new DecimalFormat("0.00"); 
    public static final DecimalFormat DOUBLE_FORMAT_1 = new DecimalFormat("0.0"); 
    public static final DecimalFormat COUNT_FORMAT = new DecimalFormat("#########"); 
    public static final double NO_VALUE = Double.MIN_VALUE; 
    public static final String NO_DATA = "---";
    
    // What am I?
    public static enum GPXLineItemType {
        GPXFile("File"),
        GPXMetadata("Meta"),
        GPXTrack("Track"),
        GPXTrackSegment("Sgmnt"),
        GPXRoute("Route"),
        GPXWaypoint("Waypt");

        private final String description;
        
        GPXLineItemType(final String desc) {
            description = desc;
        }

        public String getDescription() {
            return description;
        }

        public String getShortDescription() {
            return description.substring(0, 1);
        }
    }
    
    // Different data that I hold
    public static enum GPXLineItemData {
        Type(false, "Type", GPXLineItemDataType.Single, null),
        Name(false, "Name", GPXLineItemDataType.Single, null),
        Start(false, "Start", GPXLineItemDataType.Single, DATE_FORMAT),
        CumulativeDuration(false, "Cumulative Duration", GPXLineItemDataType.Double, null),
        OverallDuration(false, "Overall Duration", GPXLineItemDataType.Double, null),
        Length(false, "Length", GPXLineItemDataType.Double, DOUBLE_FORMAT_3),
        Speed(true, "Speed", GPXLineItemDataType.Double, DOUBLE_FORMAT_2),
        CumulativeAscent(false, "Cumulative Ascent", GPXLineItemDataType.Multiple, DOUBLE_FORMAT_2),
        CumulativeDescent(false, "Cumulative Descent", GPXLineItemDataType.Multiple, DOUBLE_FORMAT_2),
        Position(false, "Position", GPXLineItemDataType.Single, null),
        Date(false, "Date", GPXLineItemDataType.Single, DATE_FORMAT),
        DistanceToPrevious(true, "Distance To Previous", GPXLineItemDataType.Double, DOUBLE_FORMAT_2),
        Elevation(true, "Elevation", GPXLineItemDataType.Single, DOUBLE_FORMAT_2),
        ElevationDifferenceToPrevious(true, "Elevation Difference To Previous", GPXLineItemDataType.Double, DOUBLE_FORMAT_2),
        Slope(true, "Slope", GPXLineItemDataType.Double, DOUBLE_FORMAT_1),
        NoItems(false, "NoItems", GPXLineItemDataType.Single, COUNT_FORMAT),
        ID(false, "ID", GPXLineItemDataType.Integer, null),
        CombinedID(false, "CombinedID", GPXLineItemDataType.Integer, null);
        
        private final boolean showDistribution;
        private final String description;
        private final GPXLineItemDataType dataType;
        private final Format format;
        
        GPXLineItemData(final boolean showDist, final String desc, final GPXLineItemDataType type, final Format form) {
            showDistribution = showDist;
            description = desc;
            dataType = type;
            format = form;
        }
        
        public boolean showDistribution() {
            return showDistribution;
        }
        
        public String getDescription() {
            return description;
        }
        
        public GPXLineItemDataType getDataType() {
            return dataType;
        }

        public Format getFormat() {
            return format;
        }
        
        public static GPXLineItemData fromDescription(final String desc) {
            for (GPXLineItemData b : GPXLineItemData.values()) {
                if (b.description.equalsIgnoreCase(desc)) {
                    return b;
                }
            }
            return null;
        }
    };
    
    // How is the data calculated?
    public static enum GPXLineItemDataType {
        Single,
        Double,
        Multiple,
        Integer
    }

    private GPXLineItemType myItemType;
    protected final ListChangeListener<GPXLineItem> changeListener;

    private boolean hasUnsavedChanges = false;
    private int myNumber;

    private GPXLineItem() {
        super();
        
        changeListener = getListChangeListener();
    }
    
    public GPXLineItem(final GPXLineItemType itemType) {
        super();
        
        myItemType = itemType;
        
        changeListener = getListChangeListener();
    }
    
    public boolean isGPXFile() {
        return GPXLineItemType.GPXFile.equals(myItemType);
    }
    
    public boolean isGPXMetadata() {
        return GPXLineItemType.GPXMetadata.equals(myItemType);
    }
    
    public boolean isGPXTrack() {
        return GPXLineItemType.GPXTrack.equals(myItemType);
    }
    
    public boolean isGPXTrackSegment() {
        return GPXLineItemType.GPXTrackSegment.equals(myItemType);
    }
    
    public boolean isGPXRoute() {
        return GPXLineItemType.GPXRoute.equals(myItemType);
    }
    
    public boolean isGPXWaypoint() {
        return GPXLineItemType.GPXWaypoint.equals(myItemType);
    }
    
    // cloning for extended class hierarchies
    // https://dzone.com/articles/java-cloning-even-copy-constructors-are-not-suffic
    public abstract <T extends GPXLineItem> T cloneMe(final boolean withChildren);
    
    @Override
    public String toString() {
        final StringBuilder tostring = new StringBuilder();
        
        // iterate over all GPXLineItemData and append values to string
        for (GPXLineItemData n : GPXLineItemData.values()) {
            tostring.append(n.getDescription());
            tostring.append(": ");
            tostring.append(getDataAsString(n));
            tostring.append(", ");
        }
        
        final String result = tostring.toString();
        
        return result.substring(0, result.length()-2);
    }
    
    
    // helper functions for tracking of unsaved changes
    public boolean hasUnsavedChanges() {
        // do I or any of my children have unsaved changes?
        if (hasUnsavedChanges) {
            return true;
        }
        
        for (GPXLineItem child : getChildren()) {
            if (child.hasUnsavedChanges()) {
                return true;
            }
        }
        
        return false;
    }
    public void setHasUnsavedChanges() {
        hasUnsavedChanges = true;
    }
    public void resetHasUnsavedChanges() {
        // reset me and my children
        hasUnsavedChanges = false;

        for (GPXLineItem child : getChildren()) {
            child.resetHasUnsavedChanges();
        }
    }

    // getter & setter for the number of this lineitem
    public Integer getNumber() {
        return myNumber;
    }
    public void setNumber(Integer number) {
        myNumber = number;
    }

    // required getter & setter 
    public GPXLineItemType getType() {
        return myItemType;
    }
    public abstract String getName();
    public abstract void setName(final String name);
    public abstract String getDataAsString(final GPXLineItem.GPXLineItemData gpxLineItemData);
    public abstract Date getDate();
    
    // getter for ID and CombinedID with default implementation
    public String getID() {
        // count of item in parent
        return Integer.toString(getNumber());
    }
    public String getCombinedID() {
        // count of item in parent - override if something more fancy is required (e.g. GPXWaypoint)
        return getType().getShortDescription() + getNumber();
    }
    
    // get children of the diffferent types - but only direct children and not hierarchically!
    public abstract GPXFile getGPXFile();
    public GPXMetadata getGPXMetadata() {
        // default implementation is that I don't have no metadata
        return null;
    }
    public abstract ObservableList<GPXTrack> getGPXTracks();
    public abstract ObservableList<GPXTrackSegment> getGPXTrackSegments();
    public abstract ObservableList<GPXRoute> getGPXRoutes();
    public abstract void setGPXWaypoints(final List<GPXWaypoint> gpxGPXWaypoints);
    public abstract ObservableList<GPXWaypoint> getGPXWaypoints();
    // TFE, 20180214: wayopints can be below tracksegments, routes and file
    // therefore we need a new parameter to indicate what sort of waypoints we want
    // either for a specific itemtype or for all (itemType = null)
    public abstract ObservableList<GPXWaypoint> getCombinedGPXWaypoints(final GPXLineItem.GPXLineItemType itemType);
    
    // getter & setter for my parent
    public abstract <T extends GPXLineItem> T getParent();
    public abstract <T extends GPXLineItem, S extends GPXLineItem> T setParent(final S parent);

    // helper functions for child relations
    public abstract ObservableList<? extends GPXLineItem> getChildren();
    public ObservableList<? extends GPXLineItem> getChildrenOfType(final GPXLineItem.GPXLineItemType itemType) {
        switch (itemType) {
            case GPXFile:
                return FXCollections.observableArrayList(getGPXFile());
            case GPXMetadata:
                return FXCollections.observableArrayList(getGPXMetadata());
            case GPXTrack:
                return getGPXTracks();
            case GPXTrackSegment:
                return getGPXTrackSegments();
            case GPXRoute:
                return getGPXRoutes();
            case GPXWaypoint:
                return getGPXWaypoints();
            default:
                return FXCollections.observableArrayList();
        }
    }
    public abstract void setChildren(final List<? extends GPXLineItem> children);

    /**
     * Inverts the order of my waypoints (and of my tracks, segments, ...) and mirrors their times, so that times that
     * were ascending still are and the duration stays the same. Inverting twice restores order and times - undo relies on it.
     * Tracks and segments are mirrored together over all their waypoints, each route over its own. File waypoints keep
     * their time, waypoints without time stay without.
     */
    public void invert() {
        // nothing to invert for waypoints... - and their getGPXRoutes() is the route they belong to
        if (GPXLineItemType.GPXWaypoint.equals(getType())) {
            return;
        }

        // TFE, 20261223: only here and not for each child - the times are mirrored once over everything that is inverted
        mirrorTimes(getTrackWaypoints());
        for (GPXRoute route : getGPXRoutes()) {
            mirrorTimes(route.getGPXWaypoints());
        }
        invertOrder();
    }
    
    // plain list - getCombinedGPXWaypoints() of tracks and files adds listeners to the segments with each call
    private List<GPXWaypoint> getTrackWaypoints() {
        if (GPXLineItemType.GPXTrackSegment.equals(getType())) {
            return getGPXWaypoints();
        }
        final List<GPXWaypoint> result = new ArrayList<>();
        for (GPXTrack track : getGPXTracks()) {
            for (GPXTrackSegment segment : track.getGPXTrackSegments()) {
                result.addAll(segment.getGPXWaypoints());
            }
        }
        return result;
    }
    
    // t' = start + end - t with the earliest and latest time - also for unordered times mirroring twice gives the old ones
    private static void mirrorTimes(final List<GPXWaypoint> waypoints) {
        final List<GPXWaypoint> withTime = waypoints.stream().filter((waypoint) -> waypoint.getDate() != null).toList();
        final LongSummaryStatistics times = withTime.stream().mapToLong((waypoint) -> waypoint.getDate().getTime()).summaryStatistics();
        for (GPXWaypoint waypoint : withTime) {
            waypoint.setDate(new Date(times.getMin() + times.getMax() - waypoint.getDate().getTime()));
        }
    }
    
    private void invertOrder() {
        if (!GPXLineItemType.GPXWaypoint.equals(getType())) {
            // invert order of children
            // TFE, 20260208: this is painfully slow for a large number of waypoints. lets play around with it.
            // the usual culprit: working direct on the Observablelist from getChildren()...
            // lets use temporary normal java list
            List<? extends GPXLineItem> children = new GapList<>(getChildren());
            Collections.reverse(children);
            setChildren(children);

            // invert all childrens
            // nothing to invert for tracksegments - they have waypoints as children...
            if (!GPXLineItemType.GPXTrackSegment.equals(getType())) {
                for (GPXLineItem child : children) {
                    child.invertOrder();
                }
            }
        }
    }
    
    // getter functions
    // duration as sum of all waypoint durations
    protected abstract long getCumulativeDuration();
    // duration as difference last - first waypoint
    protected abstract long getOverallDuration();
    // TFE, 20200601: make public so that in can be used in SRTMDataViewer as well
    public abstract Bounds3D getBounds3D();
    
    // TFE, 20180517: you know how your tooltip should look like
    public String getTooltip() {
        return getName();
    }

    // visitor support
    public void acceptVisitor(final IGPXLineItemVisitor visitor) {
        if (visitor.depthFirst()) {
            visitChildren(visitor);
            visitMe(visitor);
        } else {
            visitMe(visitor);
            visitChildren(visitor);
        }
    }
    protected abstract void visitMe(final IGPXLineItemVisitor visitor);
    private void visitChildren(final IGPXLineItemVisitor visitor) {
        for (GPXLineItem child : getChildren()) {
            child.acceptVisitor(visitor);
        }
    }
    
    // listener for observablelist to set hasUnsavedChanges
    private ListChangeListener<GPXLineItem> getListChangeListener() {
        return (ListChangeListener.Change<? extends GPXLineItem> c) -> {
            hasUnsavedChanges = true;
            
            updateListValues(c.getList());
        };
    }
    // update numbering for changed list
    public abstract void updateListValues(final ObservableList list);

    /**
     * TFE, 20261129: the elevation, position or time of one of my waypoints has changed or my list of waypoints - values
     * calculated from them (length, ascent, min / max height, start / end time, ...) have to be calculated again. Nothing is cached here; segments and routes override.
     */
    protected void waypointValuesChanged() {
    }

    // comparator for sorting columns as numerical values
    public static Comparator<String> getAsNumberComparator() {
        return (String id1, String id2) -> {
            //                System.out.println("id1: " + id1 + ", id2: " + id2);
            
            // check if both are numbers - otherwise return string compare
            if (!NumberUtils.isParsable(id1) || !NumberUtils.isParsable(id2)) {
                return id1.compareTo(id2);
            }
            
            final Double d1 = Double.parseDouble(id1);
            final Double d2 = Double.parseDouble(id2);
            
            return d1.compareTo(d2);
        };
    }

    // comparator for sorting columns by IDs
    public static Comparator<String> getSingleIDComparator() {
        // ID looks like F1, T1, S10
        return (String id1, String id2) -> {
            //                System.out.println("id1: " + id1 + ", id2: " + id2);
            
            // and now "invert" logic of getCombinedID...
            char type1 = id1.charAt(0);
            char type2 = id2.charAt(0);
//                System.out.println("type1: " + type1 + ", type2: " + type2);

            if (type1 == type2) {
                // shift & compare
                id1 = id1.substring(1);
                id2 = id2.substring(1);

                // check if both are numbers - otherwise return string compare
                if (!NumberUtils.isParsable(id1) || !NumberUtils.isParsable(id2)) {
                    return id1.compareTo(id2);
                }

                final Double d1 = Double.valueOf(id1);
                final Double d2 = Double.valueOf(id2);

                return d1.compareTo(d2);
            } else {
                // shouldn't happen - but anyways...
                return id1.compareTo(id2);
            }
        };
    }
    
    // TFE, 20190723: some color, please
    @Override
    public LineStyle getLineStyle() {
        return LineStyle.DEFAULT_LINESTYLE;
    }
    
    @Override
    public void lineStyleHasChanged() {
        setHasUnsavedChanges();
    }
}
