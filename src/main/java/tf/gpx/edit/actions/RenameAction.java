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
import java.util.Objects;
import org.apache.commons.lang3.tuple.Pair;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXLineItem;
import tf.gpx.edit.main.GPXEditor;

/**
 * New name for a file, track, route or waypoint. Undo and redo only change the name if it still is the one of this step -
 * e.g. a file might have been saved under another name since then. A name chosen with "Save As" stays, even if it is the same:
 * otherwise "Save" would write to another file.
 *
 * @author thomas
 */
public class RenameAction extends GPXLineItemAction<GPXLineItem> {
    private final GPXLineItem myItem;
    private final String myOldName;
    private final String myNewName;
    private final int mySavedAsCount;

    /**
     * @param editor editor that shows the item
     * @param item file, track, route or waypoint
     * @param newName its new name - files get a valid file name made of it
     */
    public RenameAction(final GPXEditor editor, final GPXLineItem item, final String newName) {
        super(LineItemAction.RENAME_ITEMS, editor);
        
        myItem = item;
        myOldName = item.getName();
        myNewName = item.isGPXFile() ? GPXFile.toFileName(newName) : newName;
        mySavedAsCount = savedAsCount();
        
        initAction();
    }

    @Override
    protected void initAction() {
        // only for the number of items in getDescription()
        lineItemCluster.put(myItem, List.of(Pair.of(0, myItem)));
    }

    /**
     * @return false if the item already has the new name
     */
    public boolean isChange() {
        return !Objects.equals(myOldName, myNewName);
    }

    @Override
    public boolean doHook() {
        return rename(myOldName, myNewName);
    }

    @Override
    public boolean undoHook() {
        return rename(myNewName, myOldName);
    }

    private int savedAsCount() {
        return myItem.isGPXFile() ? myItem.getGPXFile().getSavedAsCount() : 0;
    }

    private boolean rename(final String from, final String to) {
        if (Objects.equals(myItem.getName(), from) && savedAsCount() == mySavedAsCount) {
            if (myItem.isGPXFile()) {
                // the name as it was - it might have characters that setName replaces
                myItem.getGPXFile().restoreName(to);
            } else {
                myItem.setName(to);
            }
            myEditor.showNewName(myItem);
        }

        return true;
    }
}
