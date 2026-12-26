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

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.main.GPXEditor;

/**
 * Any change of the lists of a file: tracks, segments, routes and their points. Works with the lists before and after
 * the change - create it once the change is done, see {@link GPXEditor#changeLists}.
 *
 * @author thomas
 */
public class ChangeListsAction extends GPXLineItemAction<GPXMeasurable> {
    /**
     * Message after undo or redo of a change that has steps in other files as well.
     *
     * @param title title of the dialog
     * @param header what has happened
     * @param text what to do next
     */
    public record Hint(String title, String header, String text) {
    }

    private final int myItemCount;
    private final FileLists myBefore;
    private FileLists myAfter;
    private List<ChangeListsAction> myRelated = List.of();

    /**
     * @param action kind of change - for the description
     * @param editor editor that shows the file
     * @param itemCount number of items changed by the user - for the description
     * @param before lists of the file before the change
     * @param after lists of the same file after the change
     */
    public ChangeListsAction(final LineItemAction action, final GPXEditor editor, final int itemCount, final FileLists before, final FileLists after) {
        super(action, editor);
        
        myItemCount = itemCount;
        myBefore = before;
        myAfter = after;
    }

    /**
     * @return the file that is changed
     */
    public GPXFile getFile() {
        return myBefore.getFile();
    }

    /**
     * The change went on, e.g. the next point of a route that is still drawn: undo and redo cover it as well.
     *
     * @param after lists of the file now
     */
    public void setAfter(final FileLists after) {
        myAfter = after;
    }

    /**
     * @param related steps of the same change in other files
     */
    public void setRelated(final List<ChangeListsAction> related) {
        myRelated = List.copyOf(related);
    }

    @Override
    protected void initAction() {
        // nothing to do - all data comes with the constructor
    }

    @Override
    public String getDescription() {
        return myAction.toString() + " for " + myItemCount + " " + myAction.itemType();
    }

    @Override
    public boolean doHook() {
        // the first time the change has been done already
        return restore(myBefore, myAfter, false);
    }

    @Override
    public boolean undoHook() {
        return restore(myAfter, myBefore, true);
    }

    private boolean restore(final FileLists from, final FileLists to, final boolean undo) {
        if (!to.isCurrent()) {
            // routes changed on the map are redrawn there - also if only something else of the file is shown
            myEditor.restoreLists(from, to, LineItemAction.CHANGE_ROUTE.equals(myAction) ? myBefore.changedRoutes(myAfter) : List.of());
            if (!myRelated.isEmpty()) {
                myEditor.explainRelatedSteps(this, undo);
            }
        }

        return true;
    }

    /**
     * After undo (or redo) of this step only: which files are still in the other state, and how to get there.
     *
     * @param undo true after undo, false after redo
     * @param canFollow files where the same is possible for the related step
     * @return message for the user, null if there is nothing to tell
     */
    public Hint getHint(final boolean undo, final Predicate<GPXFile> canFollow) {
        final List<GPXFile> otherFiles = myRelated.stream().
                filter((step) -> State.DONE.equals(step.getState()) == undo).
                map((step) -> step.myBefore.getFile()).toList();
        final List<GPXFile> openFiles = otherFiles.stream().filter(canFollow).toList();
        final String myName = names(List.of(myBefore.getFile()));

        if (!openFiles.isEmpty()) {
            if (undo) {
                return new Hint("Undo", "Move undone in " + myName + " only",
                        "Moving items between files is one undo step per file. To undo the move completely, select " + names(openFiles)
                        + " and press Ctrl+Z there as well (later changes in that file are undone first).");
            } else {
                return new Hint("Redo", "Move redone in " + myName + " only",
                        "Moving items between files is one redo step per file. To redo the move completely, select " + names(openFiles)
                        + " and press Ctrl+Y there as well.");
            }
        }
        if (undo && !otherFiles.isEmpty()) {
            // the items are in none of the open files now
            return new Hint("Undo", "Move undone in " + myName + " only",
                    names(otherFiles) + " is closed, so its part of the move can't be undone any more. Press Ctrl+Y to redo the move in " + myName + ".");
        }
        return null;
    }

    private static String names(final List<GPXFile> files) {
        return files.stream().map((file) -> "\"" + file.getName() + "\"").collect(Collectors.joining(", "));
    }
}