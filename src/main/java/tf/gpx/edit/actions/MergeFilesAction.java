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
import java.util.List;
import tf.gpx.edit.helper.GPXMeasurableView;
import tf.gpx.edit.helper.GPXStructureHelper;
import tf.gpx.edit.items.GPXFile;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.main.GPXEditor;

/**
 * Merges files into the first one and removes the others from the list. The other files keep their undo steps - they are
 * usable again once the merge has been undone.
 *
 * @author thomas
 */
public class MergeFilesAction extends GPXLineItemAction<GPXMeasurable> {
    // a file before the merge
    private record Original(FileLists lists, String name, int index) {
        GPXFile file() {
            return lists.getFile();
        }
    }

    private final GPXMeasurableView myFileList;
    private final List<GPXFile> myFiles;
    private List<Original> myOriginals = List.of();
    // same order as myOriginals
    private List<FileLists> myMerged = List.of();

    /**
     * @param editor editor that shows the files
     * @param fileList list with all files
     * @param files files to merge, the first one is changed and stays in the list
     */
    public MergeFilesAction(final GPXEditor editor, final GPXMeasurableView fileList, final List<GPXFile> files) {
        super(LineItemAction.MERGE_FILES, editor);
        
        myFileList = fileList;
        myFiles = List.copyOf(files);
    }

    @Override
    protected void initAction() {
        // nothing to do - all data is collected before each merge
    }

    @Override
    public String getDescription() {
        return myAction.toString() + " for " + myFiles.size() + " " + myAction.itemType();
    }

    /**
     * Redo needs all files - one of them might have been closed after undo.
     *
     * @return false if one of the files isn't open any more, the user gets a message
     */
    @Override
    public boolean canDo() {
        final List<GPXFile> closedFiles = myFiles.stream().filter((file) -> !myFileList.isOpen(file)).toList();
        if (!closedFiles.isEmpty()) {
            myEditor.explainMissingFiles(closedFiles);
            return false;
        }
        return super.canDo();
    }

    @Override
    public boolean doHook() {
        myOriginals = myFiles.stream().map((file) -> new Original(FileLists.of(file), file.getName(), myFileList.indexOf(file))).toList();
        final List<GPXFile> otherFiles = myFiles.subList(1, myFiles.size());

        myEditor.changeFileList(() -> {
            GPXStructureHelper.getInstance().mergeGPXFiles(myFiles);
            // their items belong to the merged file now
            for (GPXFile file : otherFiles) {
                file.setGPXTracks(new ArrayList<>());
                file.setGPXRoutes(new ArrayList<>());
                file.setGPXWaypoints(new ArrayList<>());
                myFileList.removeGPXFile(file);
            }
            myFileList.replaceGPXFile(myFiles.get(0));
        }, myFiles.get(0));
        myMerged = myOriginals.stream().map((original) -> original.lists().now()).toList();

        return true;
    }

    @Override
    public boolean undoHook() {
        myEditor.changeFileList(() -> {
            // the merged file is the first one - it has to give back the items before the others take them
            for (int i = 0; i < myOriginals.size(); i++) {
                myOriginals.get(i).lists().restore(myMerged.get(i));
            }
            myFiles.get(0).restoreName(myOriginals.get(0).name());
            myFileList.replaceGPXFile(myFiles.get(0));

            myOriginals.stream().skip(1).sorted((first, second) -> Integer.compare(first.index(), second.index())).
                    forEach((original) -> myFileList.insertGPXFile(original.index(), original.file()));
        }, myFiles.get(0));

        return true;
    }
}