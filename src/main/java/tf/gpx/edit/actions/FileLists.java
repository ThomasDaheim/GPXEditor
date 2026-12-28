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
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXRoute;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXTrackSegment;
import tf.gpx.edit.items.GPXWaypoint;

/**
 * Child lists of a file by reference: tracks, segments of each track, routes, points of each route and waypoints of the
 * file. Nothing is cloned: {@link #restore(FileLists)} brings back the same objects, so that older undo steps still find their
 * points. The names of tracks and routes are part of it as well - merging items changes them. The points of segments only
 * on demand: there might be a lot of them.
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
    private final Map<GPXTrackSegment, List<GPXWaypoint>> mySegmentPoints = new LinkedHashMap<>();
    private final Map<GPXMeasurable, String> myNames = new HashMap<>();

    private FileLists(final GPXFile file, final Collection<GPXTrackSegment> segments) {
        myFile = file;
        myTracks = new ArrayList<>(file.getGPXTracks());
        myTracks.forEach((track) -> mySegments.put(track, new ArrayList<>(track.getGPXTrackSegments())));
        myRoutes = new ArrayList<>(file.getGPXRoutes());
        myRoutes.forEach((route) -> myRoutePoints.put(route, new ArrayList<>(route.getGPXWaypoints())));
        myWaypoints = new ArrayList<>(file.getGPXWaypoints());
        segments.forEach((segment) -> mySegmentPoints.put(segment, new ArrayList<>(segment.getGPXWaypoints())));
        myTracks.forEach((track) -> myNames.put(track, track.getName()));
        myRoutes.forEach((route) -> myNames.put(route, route.getName()));
    }

    /**
     * @param file file to look at
     * @return its lists as they are now
     */
    public static FileLists of(final GPXFile file) {
        return new FileLists(file, List.of());
    }

    /**
     * @param file file to look at
     * @param segments segments of the file whose points might change
     * @return its lists as they are now, with the points of these segments
     */
    public static FileLists of(final GPXFile file, final Collection<GPXTrackSegment> segments) {
        return new FileLists(file, segments);
    }

    /**
     * The other side of an undo step that starts with these lists. A track that has left the file since then might have
     * lost a segment as well, a route some points - so theirs are kept, too. If points of segments might have changed, new
     * segments might have got them.
     *
     * @return lists of the file as they are now, with the content of the tracks and routes that have left it
     */
    public FileLists now() {
        final Set<GPXTrackSegment> segments = new LinkedHashSet<>(mySegmentPoints.keySet());
        if (!segments.isEmpty()) {
            final Set<GPXTrackSegment> oldSegments = new HashSet<>();
            mySegments.values().forEach(oldSegments::addAll);
            myFile.getGPXTracks().stream().flatMap((track) -> track.getGPXTrackSegments().stream()).
                    filter((segment) -> !oldSegments.contains(segment)).forEach(segments::add);
        }
        final FileLists result = new FileLists(myFile, segments);
        mySegments.keySet().forEach((track) -> result.mySegments.computeIfAbsent(track, (t) -> new ArrayList<>(t.getGPXTrackSegments())));
        myRoutePoints.keySet().forEach((route) -> result.myRoutePoints.computeIfAbsent(route, (t) -> new ArrayList<>(t.getGPXWaypoints())));
        // not computeIfAbsent: there are tracks without name
        myNames.keySet().forEach((item) -> result.myNames.put(item, item.getName()));
        return result;
    }

    /**
     * @return the file these lists belong to
     */
    public GPXFile getFile() {
        return myFile;
    }

    /**
     * @return true if the file has exactly these lists now - same objects in the same order, with the same names
     */
    public boolean isCurrent() {
        return sameItems(myFile.getGPXTracks(), myTracks)
                && sameItems(myFile.getGPXRoutes(), myRoutes)
                && sameItems(myFile.getGPXWaypoints(), myWaypoints)
                && mySegments.entrySet().stream().allMatch((entry) -> sameItems(entry.getKey().getGPXTrackSegments(), entry.getValue()))
                && myRoutePoints.entrySet().stream().allMatch((entry) -> sameItems(entry.getKey().getGPXWaypoints(), entry.getValue()))
                && mySegmentPoints.entrySet().stream().allMatch((entry) -> sameItems(entry.getKey().getGPXWaypoints(), entry.getValue()))
                && myNames.entrySet().stream().allMatch((entry) -> Objects.equals(entry.getKey().getName(), entry.getValue()));
    }

    /**
     * Undo or redo: sets these lists in the file - only those that differ from the other ones, so nothing else of the file
     * is touched. Some changes have no undo step (e.g. a new track, "Split below"): what they added in between stays.
     * Tracks, segments and routes that aren't in the file any more have no parent afterwards.
     *
     * @param from the lists on the other side of the undo step
     */
    public void restore(final FileLists from) {
        myNames.forEach((item, name) -> {
            // a name given in between is lost if the undo step has changed the name as well
            if (from.myNames.containsKey(item) && !Objects.equals(from.myNames.get(item), name)) {
                item.setName(name);
            }
        });
        mySegmentPoints.forEach((segment, points) -> {
            if (from.mySegmentPoints.containsKey(segment)) {
                setItems(segment.getGPXWaypoints(), from.mySegmentPoints.get(segment), points, segment, segment::setGPXWaypoints);
            }
        });
        mySegments.forEach((track, segments) -> {
            // a track that comes back or goes keeps its segments
            if (from.mySegments.containsKey(track)) {
                setItems(track.getGPXTrackSegments(), from.mySegments.get(track), segments, track, track::setGPXTrackSegments);
            }
        });
        myRoutePoints.forEach((route, points) -> {
            if (from.myRoutePoints.containsKey(route)) {
                setItems(route.getGPXWaypoints(), from.myRoutePoints.get(route), points, route, route::setGPXWaypoints);
            }
        });
        setItems(myFile.getGPXTracks(), from.myTracks, myTracks, myFile, myFile::setGPXTracks);
        setItems(myFile.getGPXRoutes(), from.myRoutes, myRoutes, myFile, myFile::setGPXRoutes);
        setItems(myFile.getGPXWaypoints(), from.myWaypoints, myWaypoints, myFile, myFile::setGPXWaypoints);

        // items that have been merged into another one kept their list, but its content belonged to the merged item
        myFile.getGPXTracks().forEach((track) -> takeBack(track.getGPXTrackSegments(), track, track::setGPXTrackSegments));
        myFile.getGPXRoutes().forEach((route) -> takeBack(route.getGPXWaypoints(), route, route::setGPXWaypoints));
        mySegmentPoints.keySet().stream().filter((segment) -> segment.getParent() != null).
                forEach((segment) -> takeBack(segment.getGPXWaypoints(), segment, segment::setGPXWaypoints));
    }

    private static <T extends GPXLineItem> void takeBack(final List<T> items, final GPXLineItem parent, final Consumer<List<T>> setter) {
        if (items.stream().anyMatch((item) -> item.<GPXLineItem>getParent() != parent)) {
            items.forEach((item) -> item.setParent(parent));
            setter.accept(new ArrayList<>(items));
        }
    }

    /**
     * @param other other lists of the same file
     * @return routes that are only in one of both or have other points there
     */
    public List<GPXRoute> changedRoutes(final FileLists other) {
        final Set<GPXRoute> routes = new LinkedHashSet<>(myRoutes);
        routes.addAll(other.myRoutes);
        routes.removeIf((route) -> myRoutes.contains(route) && other.myRoutes.contains(route)
                && sameItems(myRoutePoints.get(route), other.myRoutePoints.get(route)));
        return new ArrayList<>(routes);
    }

    private static <T extends GPXLineItem> void setItems(final List<T> current, final List<T> from, final List<T> to, final GPXLineItem parent, final Consumer<List<T>> setter) {
        if (sameItems(from, to)) {
            // not changed by the undo step
            return;
        }
        final List<T> items = sameItems(current, from) ? to : withOtherChanges(current, from, to);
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

    // changes without undo step since "from": added items stay behind the item they follow now, removed ones stay away
    private static <T> List<T> withOtherChanges(final List<T> current, final List<T> from, final List<T> to) {
        final Set<T> removed = new HashSet<>(from);
        removed.removeAll(new HashSet<>(current));
        final List<T> result = new ArrayList<>(to);
        result.removeAll(removed);

        final Set<T> known = new HashSet<>(from);
        final Set<T> placed = new HashSet<>(result);
        T previous = null;
        for (T item : current) {
            if (!known.contains(item) && placed.add(item)) {
                result.add(previous == null ? 0 : result.indexOf(previous) + 1, item);
            }
            if (placed.contains(item)) {
                previous = item;
            }
        }
        return result;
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