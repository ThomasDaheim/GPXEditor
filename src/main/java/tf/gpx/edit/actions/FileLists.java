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
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.items.GPXRoute;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXTrackSegment;
import tf.gpx.edit.items.GPXWaypoint;

/**
 * Child lists of a file by reference: tracks, segments of each track, routes, points of each route and waypoints of the
 * file. Nothing is cloned: {@link #restore()} brings back the same objects, so that older undo steps still find their
 * points.
 *
 * @author thomas
 */
public final class FileLists {
    private final GPXFile myFile;
    private final List<GPXTrack> myTracks;
    private final Map<GPXTrack, List<GPXTrackSegment>> mySegments = new LinkedHashMap<>();
    private final List<GPXRoute> myRoutes;
    private final Map<GPXRoute, List<GPXWaypoint>> myRoutePoints = new LinkedHashMap<>();
    private final List<GPXWaypoint> myWaypoints;

    private FileLists(final GPXFile file) {
        myFile = file;
        myTracks = new ArrayList<>(file.getGPXTracks());
        myTracks.forEach((track) -> mySegments.put(track, new ArrayList<>(track.getGPXTrackSegments())));
        myRoutes = new ArrayList<>(file.getGPXRoutes());
        myRoutes.forEach((route) -> myRoutePoints.put(route, new ArrayList<>(route.getGPXWaypoints())));
        myWaypoints = new ArrayList<>(file.getGPXWaypoints());
    }

    /**
     * @param file file to look at
     * @return its lists as they are now
     */
    public static FileLists of(final GPXFile file) {
        return new FileLists(file);
    }

    /**
     * @return the file these lists belong to
     */
    public GPXFile getFile() {
        return myFile;
    }

    /**
     * @return true if the file has exactly these lists now - same objects in the same order
     */
    public boolean isCurrent() {
        return sameItems(myFile.getGPXTracks(), myTracks)
                && sameItems(myFile.getGPXRoutes(), myRoutes)
                && sameItems(myFile.getGPXWaypoints(), myWaypoints)
                && mySegments.entrySet().stream().allMatch((entry) -> sameItems(entry.getKey().getGPXTrackSegments(), entry.getValue()))
                && myRoutePoints.entrySet().stream().allMatch((entry) -> sameItems(entry.getKey().getGPXWaypoints(), entry.getValue()));
    }

    /**
     * Sets these lists in the file, only those that differ. Tracks, segments and routes that aren't in the file any more
     * have no parent afterwards.
     */
    public void restore() {
        mySegments.forEach((track, segments) -> setItems(track.getGPXTrackSegments(), segments, track, track::setGPXTrackSegments));
        myRoutePoints.forEach((route, points) -> setItems(route.getGPXWaypoints(), points, route, route::setGPXWaypoints));
        setItems(myFile.getGPXTracks(), myTracks, myFile, myFile::setGPXTracks);
        setItems(myFile.getGPXRoutes(), myRoutes, myFile, myFile::setGPXRoutes);
        setItems(myFile.getGPXWaypoints(), myWaypoints, myFile, myFile::setGPXWaypoints);
    }

    /**
     * @param other other lists of the same file
     * @return routes that are only in one of both or have other points there
     */
    public List<GPXRoute> changedRoutes(final FileLists other) {
        final Set<GPXRoute> routes = new LinkedHashSet<>(myRoutes);
        routes.addAll(other.myRoutes);
        routes.removeIf((route) -> myRoutePoints.containsKey(route) && other.myRoutePoints.containsKey(route)
                && sameItems(myRoutePoints.get(route), other.myRoutePoints.get(route)));
        return new ArrayList<>(routes);
    }

    private static <T extends GPXLineItem> void setItems(final List<T> current, final List<T> items, final GPXLineItem parent, final Consumer<List<T>> setter) {
        if (sameItems(current, items)) {
            return;
        }

        final List<T> dropped = new ArrayList<>(current);
        dropped.removeAll(new HashSet<>(items));

        // before they are added: the listeners of the lists look at the parents
        items.forEach((item) -> item.setParent(parent));
        setter.accept(new ArrayList<>(items));

        for (T item : dropped) {
            // waypoints keep their parent as everywhere else - map and charts might still have them selected
            final GPXLineItem currentParent = item.getParent();
            if (!item.isGPXWaypoint() && currentParent == parent) {
                item.setParent(null);
            }
        }
    }

    private static <T> boolean sameItems(final List<T> first, final List<T> second) {
        if (first.size() != second.size()) {
            return false;
        }
        final Iterator<T> secondItems = second.iterator();
        for (T item : first) {
            if (item != secondItems.next()) {
                return false;
            }
        }
        return true;
    }
}