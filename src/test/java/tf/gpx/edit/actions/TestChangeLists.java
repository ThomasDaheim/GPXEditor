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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javafx.collections.ListChangeListener;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tf.gpx.edit.helper.GPXStructureHelper;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.items.GPXRoute;
import tf.gpx.edit.items.GPXTrack;
import tf.gpx.edit.items.GPXTrackSegment;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.main.GPXEditor;

/**
 * Undo and redo of changed lists of tracks, segments, routes and their points (plan 5, task 5).
 */
public class TestChangeLists extends GPXEditor {
    @TempDir
    Path folder;

    // 2 routes, track 1 with 2 segments, track 2 with 1
    private final GPXFile file = new GPXFile(new File("src/test/resources/testsplitmerge.gpx"));

    public TestChangeLists() {
        super(false);
    }

    // content of the saved file without the time of saving
    private String saved() throws IOException {
        final Path gpx = folder.resolve("saved.gpx");
        Assertions.assertTrue(file.writeToFile(gpx.toFile()));
        return Files.readString(gpx).replaceAll("<metadata>.*?<time>[^<]*</time>", "");
    }

    @Test
    public void restoreUsesSameObjects() {
        final GPXTrack first = file.getGPXTracks().get(0);
        final GPXTrack second = file.getGPXTracks().get(1);
        final List<GPXTrackSegment> segments = new ArrayList<>(first.getGPXTrackSegments());
        final GPXWaypoint point = segments.get(0).getGPXWaypoints().get(0);
        final FileLists before = FileLists.of(file);
        Assertions.assertTrue(before.isCurrent());

        file.getGPXTracks().remove(first);
        first.setParent(null);
        first.getGPXTrackSegments().remove(segments.get(1));
        Assertions.assertFalse(before.isCurrent());

        before.restore(before.now());
        Assertions.assertTrue(before.isCurrent());
        Assertions.assertSame(first, file.getGPXTracks().get(0));
        Assertions.assertSame(second, file.getGPXTracks().get(1));
        Assertions.assertSame(file, first.getParent());
        Assertions.assertEquals(2, first.getGPXTrackSegments().size());
        for (int i = 0; i < 2; i++) {
            Assertions.assertSame(segments.get(i), first.getGPXTrackSegments().get(i));
            Assertions.assertSame(first, segments.get(i).getParent());
            Assertions.assertEquals(i + 1, segments.get(i).getNumber());
        }
        Assertions.assertSame(point, first.getGPXTrackSegments().get(0).getGPXWaypoints().get(0));
        Assertions.assertSame(segments.get(0), point.getParent());
    }

    @Test
    public void droppedItemsHaveNoParent() {
        final FileLists before = FileLists.of(file);
        final GPXTrack track = file.getGPXTracks().get(0).cloneMe(true);
        final GPXRoute route = file.getGPXRoutes().get(0).cloneMe(true);
        final GPXTrackSegment segment = file.getGPXTracks().get(0).getGPXTrackSegments().get(0).cloneMe(true);
        file.getGPXTracks().add(track);
        file.getGPXRoutes().add(route);
        file.getGPXTracks().get(1).getGPXTrackSegments().add(segment);
        Assertions.assertSame(file.getGPXTracks().get(1), segment.getParent());

        before.restore(before.now());
        Assertions.assertNull(track.getParent());
        Assertions.assertNull(route.getParent());
        Assertions.assertNull(segment.getParent());
        // its own content stays complete - redo brings it back
        Assertions.assertSame(track, track.getGPXTrackSegments().get(0).getParent());
    }

    @Test
    public void pointsBelongToNewPartAfterRedo() {
        final GPXTrack track = file.getGPXTracks().get(0);
        final GPXTrackSegment segment = track.getGPXTrackSegments().get(0);
        final List<GPXWaypoint> points = new ArrayList<>(segment.getGPXWaypoints());
        final FileLists before = FileLists.of(file, List.of(segment));

        final GPXMeasurable newPart = GPXStructureHelper.getInstance().splitBelow(points.get(1));
        final FileLists after = before.now();
        Assertions.assertEquals(points.subList(2, points.size()), newPart.getGPXWaypoints());

        before.restore(after);
        Assertions.assertEquals(2, track.getGPXTrackSegments().size());
        Assertions.assertEquals(points, segment.getGPXWaypoints());
        points.forEach((point) -> Assertions.assertSame(segment, point.getParent()));

        after.restore(before);
        Assertions.assertSame(newPart, track.getGPXTrackSegments().get(1));
        Assertions.assertEquals(points.subList(0, 2), segment.getGPXWaypoints());
        Assertions.assertEquals(points.subList(2, points.size()), newPart.getGPXWaypoints());
        track.getGPXTrackSegments().forEach((part) -> part.getGPXWaypoints().forEach((point) -> Assertions.assertSame(part, point.getParent())));
    }

    @Test
    public void splitBelowInsertsBehind() {
        final GPXTrack track = file.getGPXTracks().get(0);
        track.getGPXTrackSegments().add(track.getGPXTrackSegments().get(1).cloneMe(true));
        final List<GPXTrackSegment> segments = new ArrayList<>(track.getGPXTrackSegments());

        final GPXMeasurable newPart = GPXStructureHelper.getInstance().splitBelow(segments.get(0).getGPXWaypoints().get(0));
        Assertions.assertEquals(List.of(segments.get(0), newPart, segments.get(1), segments.get(2)), track.getGPXTrackSegments());

        // nothing to split
        Assertions.assertNull(GPXStructureHelper.getInstance().splitBelow(segments.get(1).getGPXWaypoints().getLast()));
        Assertions.assertEquals(4, track.getGPXTrackSegments().size());
    }

    @Test
    public void movedSegmentBelongsToItsNewTrack() {
        final GPXTrack first = file.getGPXTracks().get(0);
        final GPXTrack second = file.getGPXTracks().get(1);
        final GPXTrackSegment segment = first.getGPXTrackSegments().get(0);
        final FileLists before = FileLists.of(file);
        first.getGPXTrackSegments().remove(segment);
        second.getGPXTrackSegments().add(segment);
        final FileLists after = FileLists.of(file);

        before.restore(before.now());
        Assertions.assertSame(first, segment.getParent());
        after.restore(before);
        Assertions.assertSame(second, segment.getParent());
    }

    @Test
    public void currentListsAreNotTouched() {
        final FileLists before = FileLists.of(file);
        final List<String> changes = new ArrayList<>();
        file.getGPXTracks().addListener((ListChangeListener<GPXTrack>) (change) -> changes.add("tracks"));
        file.getGPXRoutes().addListener((ListChangeListener<GPXRoute>) (change) -> changes.add("routes"));
        file.resetHasUnsavedChanges();

        before.restore(before.now());
        Assertions.assertEquals(List.of(), changes);
        Assertions.assertFalse(file.hasUnsavedChanges());

        file.getGPXRoutes().remove(0);
        changes.clear();
        before.restore(before.now());
        Assertions.assertFalse(changes.contains("tracks"));
        Assertions.assertTrue(changes.contains("routes"));
    }

    @Test
    public void savedFileIsEqualAfterUndo() throws IOException {
        final String original = saved();
        final GPXTrack first = file.getGPXTracks().get(0);
        final FileLists before = FileLists.of(file);
        final GPXTrackSegment segment = first.getGPXTrackSegments().get(0);
        first.getGPXTrackSegments().remove(segment);
        file.getGPXTracks().get(1).getGPXTrackSegments().add(segment.cloneMe(true));
        final ChangeListsAction action = new ChangeListsAction(GPXLineItemAction.LineItemAction.MOVE_MEASURABLES, this, 1, before, FileLists.of(file));
        Assertions.assertEquals("Move for 1 measurables", action.getDescription());
        Assertions.assertTrue(action.doAction());
        final String moved = saved();
        Assertions.assertNotEquals(original, moved);

        Assertions.assertTrue(action.undoAction());
        Assertions.assertEquals(original, saved());
        Assertions.assertTrue(action.doAction());
        Assertions.assertEquals(moved, saved());
    }

    private int points() {
        return file.getCombinedGPXWaypoints(null).size();
    }

    // "Split below" of the waypoint list - without undo step
    private static GPXTrackSegment splitBelow(final GPXTrack track, final GPXTrackSegment segment, final int index) {
        final GPXTrackSegment result = new GPXTrackSegment(track);
        track.getGPXTrackSegments().add(result);
        final List<GPXWaypoint> below = new ArrayList<>(segment.getGPXWaypoints().subList(index, segment.getGPXWaypoints().size()));
        segment.getGPXWaypoints().removeAll(below);
        result.getGPXWaypoints().addAll(below);
        return result;
    }

    // some changes have no undo step - undo of an older step must not throw them away (review plan 5)
    @Test
    public void laterChangesWithoutStepSurvive() {
        final int points = points();
        final GPXTrack first = file.getGPXTracks().get(0);
        final GPXTrack second = file.getGPXTracks().get(1);
        final GPXTrackSegment segment = first.getGPXTrackSegments().get(0);
        final GPXTrackSegment other = first.getGPXTrackSegments().get(1);
        final FileLists before = FileLists.of(file);
        file.getGPXTracks().remove(first);
        file.getGPXTracks().add(first);
        first.getGPXTrackSegments().remove(segment);
        first.getGPXTrackSegments().add(segment);
        final ChangeListsAction action = new ChangeListsAction(GPXLineItemAction.LineItemAction.MOVE_MEASURABLES, this, 1, before, FileLists.of(file));
        Assertions.assertTrue(action.doAction());

        final GPXTrackSegment below = splitBelow(first, segment, 2);
        final GPXTrack added = new GPXTrack(file);
        file.getGPXTracks().add(added);

        Assertions.assertTrue(action.undoAction());
        Assertions.assertEquals(points, points());
        Assertions.assertEquals(List.of(segment, below, other), first.getGPXTrackSegments());
        Assertions.assertSame(first, below.getParent());
        Assertions.assertEquals(List.of(first, added, second), file.getGPXTracks());
        Assertions.assertSame(file, added.getParent());

        Assertions.assertTrue(action.doAction());
        Assertions.assertEquals(points, points());
        Assertions.assertTrue(file.getGPXTracks().containsAll(List.of(first, second, added)));
        Assertions.assertTrue(first.getGPXTrackSegments().containsAll(List.of(segment, other, below)));
        Assertions.assertTrue(file.getGPXTracks().indexOf(second) < file.getGPXTracks().indexOf(first));
    }

    @Test
    public void otherListsAreLeftAlone() {
        final int points = points();
        final GPXTrack first = file.getGPXTracks().get(0);
        final FileLists before = FileLists.of(file);
        final GPXRoute route = file.getGPXRoutes().get(0);
        file.getGPXRoutes().remove(route);
        final FileLists after = FileLists.of(file);
        final GPXTrackSegment below = splitBelow(first, first.getGPXTrackSegments().get(0), 2);

        before.restore(after);
        Assertions.assertSame(route, file.getGPXRoutes().get(0));
        Assertions.assertEquals(3, first.getGPXTrackSegments().size());
        Assertions.assertTrue(first.getGPXTrackSegments().contains(below));
        Assertions.assertEquals(points, points());
    }

    @Test
    public void changedRoutes() {
        final GPXRoute first = file.getGPXRoutes().get(0);
        final GPXRoute second = file.getGPXRoutes().get(1);
        final FileLists before = FileLists.of(file);
        Assertions.assertEquals(List.of(), before.changedRoutes(FileLists.of(file)));

        second.setGPXWaypoints(new ArrayList<>(second.getGPXWaypoints().subList(0, 3)));
        final FileLists shorter = FileLists.of(file);
        Assertions.assertEquals(List.of(second), before.changedRoutes(shorter));
        Assertions.assertEquals(List.of(second), shorter.changedRoutes(before));

        file.getGPXRoutes().remove(first);
        Assertions.assertEquals(List.of(first), shorter.changedRoutes(FileLists.of(file)));
        Assertions.assertEquals(List.of(first), shorter.changedRoutes(shorter.now()));
        Assertions.assertEquals(List.of(first), FileLists.of(file).changedRoutes(shorter));

        before.restore(before.now());
        Assertions.assertEquals(7, second.getGPXWaypoints().size());
    }

    // names and points of segments are part of the undo step (finding at the check of plan 5)
    @Test
    public void savedFileIsEqualAfterUndoOfMerge() throws IOException {
        final String original = saved();
        final GPXTrack first = file.getGPXTracks().get(0);
        final GPXTrack second = file.getGPXTracks().get(1);
        final GPXStructureHelper helper = GPXStructureHelper.getInstance();
        final List<ChangeListsAction> steps = changeLists(GPXLineItemAction.LineItemAction.MERGE_DELETE_MEASURABLES, 6, List.of(file), first.getGPXTrackSegments(), () -> {
            helper.mergeGPXTrackSegments(first, first.getGPXTrackSegments());
            helper.mergeGPXTracks(file, List.of(second, first));
            helper.mergeGPXRoutes(file, file.getGPXRoutes());
        });
        Assertions.assertEquals(1, steps.size());
        Assertions.assertEquals("Merge or delete for 6 measurables", steps.get(0).getDescription());
        Assertions.assertEquals(List.of(second), file.getGPXTracks());
        Assertions.assertEquals(List.of(432, 364 + 758), second.getGPXTrackSegments().stream().map((segment) -> segment.getGPXWaypoints().size()).toList());
        Assertions.assertEquals(14, file.getGPXRoutes().get(0).getGPXWaypoints().size());
        final String merged = saved();

        Assertions.assertTrue(steps.get(0).undoAction());
        Assertions.assertEquals(original, saved());
        Assertions.assertSame(first, first.getGPXTrackSegments().get(1).getParent());
        Assertions.assertTrue(steps.get(0).doAction());
        Assertions.assertEquals(merged, saved());
    }

    // renaming has no undo step: only the names changed by the step itself are set again
    @Test
    public void otherNamesAreLeftAlone() {
        final GPXTrack first = file.getGPXTracks().get(0);
        final GPXTrack second = file.getGPXTracks().get(1);
        final String name = first.getName();
        final FileLists before = FileLists.of(file);
        first.setName("Merged Track");
        Assertions.assertFalse(before.isCurrent());
        final FileLists after = before.now();
        second.setName("Tour");

        before.restore(after);
        Assertions.assertEquals(name, first.getName());
        Assertions.assertEquals("Tour", second.getName());
    }
}