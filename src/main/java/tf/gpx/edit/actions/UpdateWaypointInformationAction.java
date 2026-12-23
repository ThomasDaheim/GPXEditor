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
package tf.gpx.edit.actions;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import me.himanshusoni.gpxparser.modal.Link;
import org.apache.commons.lang3.tuple.Pair;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.main.GPXEditor;
import tf.gpx.edit.values.EditGPXWaypoints;

/**
 *
 * @author thomas
 */
public class UpdateWaypointInformationAction extends GPXLineItemAction<GPXWaypoint> {
    private final List<GPXWaypoint> myWaypoints;
    private final List<GPXWaypoint> myStoreGPXWaypoints = new ArrayList<>();
    private final GPXWaypoint myDatapoint;
    
    public UpdateWaypointInformationAction(final GPXEditor editor, final List<GPXWaypoint> waypoints, final GPXWaypoint datapoint) {
        super(LineItemAction.UPDATE_WAYPOINTS, editor);
        
        myWaypoints = new ArrayList<>(waypoints);
        myDatapoint = datapoint;
        
        initAction();
    }

    @Override
    protected void initAction() {
        // simple store clone of waypoints to keep data - order etc isn't changed by this
        for (GPXWaypoint waypoint : myWaypoints) {
            myStoreGPXWaypoints.add(waypoint.cloneMe(true));
        }
        
        // need to set lineItemCluster so that it can be counted in getDescription()
        // performance: cluster waypoints by parents
        for (GPXWaypoint waypoint : myWaypoints) {
            final GPXLineItem parent = waypoint.getParent();
            
            if (!lineItemCluster.containsKey(parent)) {
                final List<GPXWaypoint> parentWaypoints = myWaypoints.stream().filter((t) -> {
                    return parent.equals(t.getParent());
                }).collect(Collectors.toList());
                
                final List<Pair<Integer, GPXWaypoint>> parentPairs = new ArrayList<>();
                for (GPXWaypoint pairWaypoint : parentWaypoints) {
                    final int waypointIndex = parent.getGPXWaypoints().indexOf(pairWaypoint);

                    // only delete if really present
                    if (waypointIndex != -1) {
                        // store each waypoint with its position in the list of parent's waypoints
                        parentPairs.add(Pair.of(parent.getGPXWaypoints().indexOf(pairWaypoint), pairWaypoint));
                    }
                }
                
                lineItemCluster.put(parent, parentPairs);
            }
        }
    }

    @Override
    public boolean doHook() {
        boolean result = true;
        
        setMultipleProperties();
        
        myEditor.refresh();
        myEditor.updateGPXWaypoints(myWaypoints);
        
        return result;
    }

    @Override
    public boolean undoHook() {
        boolean result = true;
        
        // iterate over waypoints and set from stored values
        int i = 0;
        for (GPXWaypoint waypoint : myWaypoints) {
            copyValues(myStoreGPXWaypoints.get(i), waypoint);
            i++;
        }
        
        myEditor.refresh();
        myEditor.updateGPXWaypoints(myWaypoints);

        return result;
    }
    
    private static boolean doSetValue(final String value) {
        return (value != null && !EditGPXWaypoints.KEEP_MULTIPLE_VALUES.equals(value));
    }

    private void setMultipleProperties() {
        // set only if different from KEEP_MULTIPLE_VALUES or initial value
        
        final GPXWaypoint waypoint = myWaypoints.get(0);
        
        if (doSetValue(myDatapoint.getName())) {
            setMultipleStringValues(myDatapoint.getName(), GPXWaypoint::setName);
        }
        // value has changed: 1) was set and has changed OR 2) was null and has changed from default
        // this logic is already done in EditGPXWaypoints.getWaypointData() - so if a value is here set it!
        if (myDatapoint.getSym() != null) {
            setMultipleSymbols(myDatapoint.getSym());
        }
        if (doSetValue(myDatapoint.getDescription())) {
            setMultipleStringValues(myDatapoint.getDescription(), GPXWaypoint::setDescription);
        }
        if (doSetValue(myDatapoint.getComment())) {
            setMultipleStringValues(myDatapoint.getComment(), GPXWaypoint::setComment);
        }
        if (doSetValue(myDatapoint.getSrc())) {
            setMultipleStringValues(myDatapoint.getSrc(), GPXWaypoint::setSrc);
        }
        if (doSetValue(myDatapoint.getWaypointType())) {
            setMultipleStringValues(myDatapoint.getWaypointType(), GPXWaypoint::setWaypointType);
        }
        
        // TFE, 20200925: set date as well - if different from date of first waypoint
        if (((waypoint.getDate() == null) && (myDatapoint.getDate() != null)) || 
                ((waypoint.getDate() != null) && !waypoint.getDate().equals(myDatapoint.getDate()))) {
            shiftDates(myWaypoints, waypoint.getDate(), myDatapoint.getDate());
        }
        
        if (myWaypoints.size() == 1) {
            // single update - allows more values
            waypoint.setLinks(myDatapoint.getLinks());
            waypoint.setLatitude(myDatapoint.getLatitude());
            waypoint.setLongitude(myDatapoint.getLongitude());
            waypoint.setElevation(myDatapoint.getElevation());
            waypoint.setGeoIdHeight(myDatapoint.getGeoIdHeight());
            waypoint.setHdop(myDatapoint.getHdop());
            waypoint.setVdop(myDatapoint.getVdop());
            waypoint.setPdop(myDatapoint.getPdop());
            waypoint.setSat(myDatapoint.getSat());
            waypoint.setFix(myDatapoint.getFix());
            waypoint.setMagneticVariation(myDatapoint.getMagneticVariation());
            waypoint.setAgeOfGPSData(myDatapoint.getAgeOfGPSData());
            waypoint.setdGpsStationId(myDatapoint.getdGpsStationId());
        }
    }
    
    // don't call alle the different setters in individual streams
    private void setMultipleStringValues(final String newValue, final BiConsumer<GPXWaypoint, String> setter) {
        myWaypoints.stream().forEach((t) -> {
            setter.accept(t, newValue);
        });
    }
    
    private void setMultipleSymbols(final String symbol) {
        myWaypoints.stream().forEach((t) -> {
            if (t.isGPXFileWaypoint()) {
                // only file waypoints can have symbols
                t.setSym(symbol);
            }
        });
    }
    
    /**
     * Moves the dates of all waypoints by the difference between old and new date of the first one - also to an earlier
     * date. Waypoints without a date stay without. Without an old date all waypoints get the new one.
     *
     * @param waypoints the edited waypoints
     * @param oldDate   date of the first waypoint until now, {@code null} if it has none
     * @param newDate   new date of the first waypoint, {@code null} removes the date of all waypoints
     */
    static void shiftDates(final List<GPXWaypoint> waypoints, final Date oldDate, final Date newDate) {
        // calculated once - oldDate might be the date of a waypoint that is changed below
        final long diffInMillis = (oldDate != null && newDate != null) ? newDate.getTime() - oldDate.getTime() : 0;

        for (GPXWaypoint waypoint : waypoints) {
            // each waypoint gets its own object - a changed Date would also change the values stored for undo
            if (newDate == null) {
                waypoint.setDate(null);
            } else if (oldDate == null) {
                // tricky, first waypoint didn't have a date but this one might have - overwrite with new value
                waypoint.setDate(new Date(newDate.getTime()));
            } else if (waypoint.getDate() != null) {
                waypoint.setDate(new Date(waypoint.getDate().getTime() + diffInMillis));
            }
        }
    }
    
    private void setMultipleLinkValues(final HashSet<Link> newValue, final BiConsumer<GPXWaypoint, HashSet<Link>> setter) {
        myWaypoints.stream().forEach((t) -> {
            setter.accept(t, newValue);
        });
    }
    
    private void copyValues(final GPXWaypoint from, final GPXWaypoint to) {
        to.setName(from.getName());
        to.setSym(from.getSym());
        to.setDescription(from.getDescription());
        to.setComment(from.getComment());
        to.setDate(from.getDate());
        to.setSrc(from.getSrc());
        to.setWaypointType(from.getWaypointType());
        to.setLinks(from.getLinks());
        
        if (myWaypoints.size() == 1) {
            // single update - allows more values
            to.setLatitude(from.getLatitude());
            to.setLongitude(from.getLongitude());
            to.setElevation(from.getElevation());
            to.setGeoIdHeight(from.getGeoIdHeight());
            to.setHdop(from.getHdop());
            to.setVdop(from.getVdop());
            to.setPdop(from.getPdop());
            to.setSat(from.getSat());
            to.setFix(from.getFix());
            to.setMagneticVariation(from.getMagneticVariation());
            to.setAgeOfGPSData(from.getAgeOfGPSData());
            to.setdGpsStationId(from.getdGpsStationId());
        }
    }
}
