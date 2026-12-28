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

import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXMetadata;
import tf.gpx.edit.main.GPXEditor;

/**
 * New, changed, renamed or deleted metadata of a file: always replaced as a whole, the metadata before and after the
 * change aren't changed themselves - saving the file and saving the form both exchange the metadata of the file.
 *
 * @author thomas
 */
public class ChangeMetadataAction extends GPXLineItemAction<GPXMetadata> {
    private final GPXFile myFile;
    private final GPXMetadata myBefore;
    private final GPXMetadata myAfter;

    /**
     * @param action kind of change - for the description
     * @param editor editor that shows the file
     * @param file file to change - its current metadata comes back with undo
     * @param metadata its new metadata, null to delete it
     */
    public ChangeMetadataAction(final LineItemAction action, final GPXEditor editor, final GPXFile file, final GPXMetadata metadata) {
        super(action, editor);
        
        myFile = file;
        myBefore = file.getGPXMetadata();
        myAfter = metadata;
    }

    @Override
    protected void initAction() {
        // nothing to do - all data comes with the constructor
    }

    @Override
    public String getDescription() {
        return myAction.toString() + " for 1 meta data";
    }

    @Override
    public boolean doHook() {
        myEditor.showMetadata(myFile, () -> myFile.setGPXMetadata(myAfter));
        return true;
    }

    @Override
    public boolean undoHook() {
        myEditor.showMetadata(myFile, () -> myFile.setGPXMetadata(myBefore));
        return true;
    }
}
