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
import tf.gpx.edit.helper.WaypointValues;
import tf.gpx.edit.items.GPXWaypoint;
import tf.gpx.edit.main.GPXEditor;

/**
 * Changed values of the waypoints of one file. The change itself is done before: it might depend on waypoints of other
 * files as well, e.g. when dates are moved or interpolated.
 *
 * @author thomas
 */
public class ChangeWaypointsAction extends GPXLineItemAction<GPXWaypoint> {
    private final List<GPXWaypoint> myWaypoints;
    private final List<GPXWaypoint> myBefore;
    // only needed after undo
    private List<GPXWaypoint> myAfter = null;

    /**
     * @param editor editor that shows the waypoints
     * @param waypoints waypoints of one file with their new values
     * @param before copies of the same waypoints with their old values
     */
    public ChangeWaypointsAction(final GPXEditor editor, final List<GPXWaypoint> waypoints, final List<GPXWaypoint> before) {
        super(LineItemAction.UPDATE_WAYPOINTS, editor);
        
        myWaypoints = List.copyOf(waypoints);
        myBefore = List.copyOf(before);
    }

    @Override
    protected void initAction() {
        // nothing to do - all data comes with the constructor
    }

    @Override
    public String getDescription() {
        return myAction.toString() + " for " + myWaypoints.size() + " " + myAction.itemType();
    }

    @Override
    public boolean doHook() {
        // the first time the change has been done already
        if (myAfter != null) {
            setValues(myAfter);
        }
        show();
        return true;
    }

    @Override
    public boolean undoHook() {
        myAfter = copiesOf(myWaypoints);
        setValues(myBefore);
        show();
        return true;
    }

    /**
     * @param waypoints any waypoints
     * @return copies of them in the same order
     */
    public static List<GPXWaypoint> copiesOf(final List<GPXWaypoint> waypoints) {
        final List<GPXWaypoint> result = new ArrayList<>();
        waypoints.forEach((waypoint) -> result.add(waypoint.cloneMe(true)));
        return result;
    }

    private void setValues(final List<GPXWaypoint> values) {
        for (int i = 0; i < myWaypoints.size(); i++) {
            WaypointValues.copy(values.get(i), myWaypoints.get(i));
        }
    }

    private void show() {
        myEditor.refresh();
        myEditor.updateGPXWaypoints(myWaypoints);
    }
}
