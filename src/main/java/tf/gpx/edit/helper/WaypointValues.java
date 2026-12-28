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

import java.util.Date;
import java.util.List;
import java.util.function.BiConsumer;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.values.EditGPXWaypoints;

/**
 * Sets and copies the values of waypoints - for "Edit properties" and its undo.
 *
 * @author thomas
 */
public final class WaypointValues {
    private WaypointValues() {
    }

    /**
     * Sets the values entered by the user in all waypoints. A new date moves the dates of all waypoints, values like the
     * position are only set for a single one.
     *
     * @param waypoints all edited waypoints, also of different files
     * @param datapoint values to set - without those that should stay
     */
    public static void set(final List<GPXWaypoint> waypoints, final GPXWaypoint datapoint) {
        final GPXWaypoint waypoint = waypoints.get(0);
        
        // set only if different from KEEP_MULTIPLE_VALUES or initial value
        setString(waypoints, datapoint.getName(), GPXWaypoint::setName);
        // value has changed: 1) was set and has changed OR 2) was null and has changed from default
        // this logic is already done in EditGPXWaypoints.getWaypointData() - so if a value is here set it!
        if (datapoint.getSym() != null) {
            // only file waypoints can have symbols
            waypoints.stream().filter(GPXWaypoint::isGPXFileWaypoint).forEach((t) -> t.setSym(datapoint.getSym()));
        }
        setString(waypoints, datapoint.getDescription(), GPXWaypoint::setDescription);
        setString(waypoints, datapoint.getComment(), GPXWaypoint::setComment);
        setString(waypoints, datapoint.getSrc(), GPXWaypoint::setSrc);
        setString(waypoints, datapoint.getWaypointType(), GPXWaypoint::setWaypointType);
        
        // TFE, 20200925: set date as well - if different from date of first waypoint
        if (((waypoint.getDate() == null) && (datapoint.getDate() != null)) || 
                ((waypoint.getDate() != null) && !waypoint.getDate().equals(datapoint.getDate()))) {
            shiftDates(waypoints, waypoint.getDate(), datapoint.getDate());
        }
        
        if (waypoints.size() == 1) {
            // single update - allows more values
            waypoint.setLinks(datapoint.getLinks());
            copyPosition(datapoint, waypoint);
        }
    }
    
    private static void setString(final List<GPXWaypoint> waypoints, final String newValue, final BiConsumer<GPXWaypoint, String> setter) {
        if (newValue != null && !EditGPXWaypoints.KEEP_MULTIPLE_VALUES.equals(newValue)) {
            waypoints.forEach((t) -> setter.accept(t, newValue));
        }
    }

    /**
     * Moves the dates of all waypoints by the difference between old and new date of the first one - also to an earlier
     * date. Waypoints without a date stay without. Without an old date all waypoints get the new one.
     *
     * @param waypoints the edited waypoints
     * @param oldDate   date of the first waypoint until now, {@code null} if it has none
     * @param newDate   new date of the first waypoint, {@code null} removes the date of all waypoints
     */
    public static void shiftDates(final List<GPXWaypoint> waypoints, final Date oldDate, final Date newDate) {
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

    /**
     * Copies all values the user can edit.
     *
     * @param from waypoint with the values
     * @param to waypoint that gets them
     */
    public static void copy(final GPXWaypoint from, final GPXWaypoint to) {
        to.setName(from.getName());
        to.setSym(from.getSym());
        to.setDescription(from.getDescription());
        to.setComment(from.getComment());
        to.setDate(from.getDate());
        to.setSrc(from.getSrc());
        to.setWaypointType(from.getWaypointType());
        to.setLinks(from.getLinks());
        copyPosition(from, to);
    }
    
    // position and how exact it is
    private static void copyPosition(final GPXWaypoint from, final GPXWaypoint to) {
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
