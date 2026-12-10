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
package tf.gpx.edit.leafletmap;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What the map shows of its layers - asked by MapLayerUsage when the preferences are saved (plan 3a, K8).
 *
 * @author thomas
 */
public interface MapLayerState {
    /**
     * @return true once the map is loaded and can be asked for its layers
     */
    boolean isInitialized();

    /**
     * @return key of the base layer shown on the map
     */
    String getCurrentBaselayer();

    /**
     * @param base an enabled base layer
     * @return name of each overlay and whether it is on for this base layer - empty for a base layer not on the map
     */
    Map<String, Boolean> getOverlaysForBaselayer(MapLayer base);

    /**
     * TFE, 20261210: open groups of the layer tree (plan 3d) - the map of GeoHelper knows them.
     *
     * @return names of the open groups, empty if the map has no tree
     */
    default Optional<Set<String>> getExpandedGroups() {
        return Optional.empty();
    }
}
