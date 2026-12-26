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
import java.util.HashMap;
import java.util.List;
import org.apache.commons.lang3.tuple.Pair;
import tf.gpx.edit.extension.GarminColor;
import tf.gpx.edit.extension.LineStyle;
import tf.gpx.edit.helper.ExtensionCloner;
import tf.gpx.edit.items.GPXMeasurable;
import tf.gpx.edit.main.GPXEditor;

/**
 * Sets colour, width, opacity and line cap of tracks and routes. Undo brings back the extensions as they were, i.e. it
 * leaves nothing behind in the file.
 *
 * @author thomas
 */
public class UpdateLineStyleAction extends GPXLineItemAction<GPXMeasurable> {
    private final List<GPXMeasurable> myItems;
    // the values, not the line style: the dialog might change it later on
    private final GarminColor myColor;
    private final Double myWidth;
    private final Double myOpacity;
    private final LineStyle.Linecap myLinecap;
    // same order as myItems - null for items without extensions
    private final List<HashMap<String, Object>> myStoreExtensionData = new ArrayList<>();

    /**
     * @param editor editor that shows the items
     * @param items tracks and routes of one file
     * @param lineStyle line style to set
     */
    public UpdateLineStyleAction(final GPXEditor editor, final List<GPXMeasurable> items, final LineStyle lineStyle) {
        super(LineItemAction.UPDATE_LINESTYLE, editor);
        
        myItems = new ArrayList<>(items);
        myColor = lineStyle.getColor();
        myWidth = lineStyle.getWidth();
        myOpacity = lineStyle.getOpacity();
        myLinecap = lineStyle.getLinecap();
        
        initAction();
    }

    @Override
    protected void initAction() {
        // only for the number of items in getDescription()
        final List<Pair<Integer, GPXMeasurable>> pairs = new ArrayList<>();
        myItems.forEach((item) -> pairs.add(Pair.of(pairs.size(), item)));
        lineItemCluster.put(myItems.get(0).getGPXFile(), pairs);
    }

    @Override
    public boolean doHook() {
        myStoreExtensionData.clear();
        for (GPXMeasurable item : myItems) {
            // the item gets a copy, its own data stays as it is: other items might have the same - e.g. after "Convert"
            myStoreExtensionData.add(item.getExtension().getExtensionData());
            item.getExtension().setExtensionData(ExtensionCloner.getInstance().copyOfExtensionData(item.getExtension()));
            
            final LineStyle lineStyle = item.getLineStyle();
            lineStyle.reset();
            lineStyle.setColor(myColor);
            lineStyle.setWidth(myWidth);
            lineStyle.setOpacity(myOpacity);
            lineStyle.setLinecap(myLinecap);
        }
        
        myEditor.showLineStyle(myItems);

        return true;
    }

    @Override
    public boolean undoHook() {
        for (int i = 0; i < myItems.size(); i++) {
            final GPXMeasurable item = myItems.get(i);
            item.getExtension().setExtensionData(myStoreExtensionData.get(i));
            item.getLineStyle().reset();
            item.setHasUnsavedChanges();
        }
        
        myEditor.showLineStyle(myItems);

        return true;
    }
}