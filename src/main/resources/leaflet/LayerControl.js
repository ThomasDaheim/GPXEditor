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

/*******************************************************************************
 * 
 * Overlays to be used with the maps
 * 
 *******************************************************************************/

// TFE, 20190831: add enums & arrays to store previously active overlays per base layer
// https://stijndewitt.com/2014/01/26/enums-in-javascript/
// TFE, 20200713: change to arrays to support preferences
var overlaysList = [];
var overlayTest = Object.getOwnPropertyNames(overlayMaps);
for (var i = 0; i < overlayTest.length; i++) {
//    jscallback.log('overlayTest[i]: ' + overlayTest[i]);
//    jscallback.log('overlayMaps[i]: ' + overlayMaps[overlayTest[i]]);

    var properties = { name: overlayTest[i], layer: overlayMaps[overlayTest[i]], visible: true };
    overlaysList.push(properties);
}
//for (var i = 0; i < overlaysList.length; i++) {
//    jscallback.log('overlaysList[i].name: ' + overlaysList[i].name);
//}

// support function for load/save preferences in TrackMap
function getKnownOverlayNames() {
    var result = [];
    for (var i = 0; i < overlaysList.length; i++) {
        result.push(overlaysList[i].name);
    }
//    jscallback.log('getKnownOverlayNames: ' + result);
    return result;
}

/*******************************************************************************
 * 
 * Maps to be used with leaflet
 * 
 *******************************************************************************/

// intially, set all overlays to true
var data = [];
for(var i = 0; i < overlaysList.length; i++) {
    data.push(false);
}

var baselayerList = [];
var baselayerTest = Object.getOwnPropertyNames(baseMaps);

for (var i = 0; i < baselayerTest.length; i++) {
//    jscallback.log('baselayerTest[i]: ' + baselayerTest[i]);
//    jscallback.log('baselayerTest[i]: ' + baseMaps[baselayerTest[i]]);

    var properties = { name: baselayerTest[i], layer: baseMaps[baselayerTest[i]], visible: true, overlays: data.slice(0) };
    baselayerList.push(properties);
}
//for (var i = 0; i < baselayerList.length; i++) {
//    jscallback.log('baselayerList[i].name: ' + baselayerList[i].name);
//}
                
// support function for load/save preferences in TrackMap
function getKnownBaselayerNames() {
    var result = [];
    for (var i = 0; i < baselayerList.length; i++) {
        result.push(baselayerList[i].name);
    }
//    jscallback.log('getKnownBaselayerNames: ' + result);
    return result;
}

// get values to save preferences in TrackMap
function getOverlayValues(baselayer) {
//    jscallback.log('getOverlayValues: ' + baselayer);
    var result = [];
    for (let i = 0; i < overlaysList.length; i++) {
        result.push(false);
    }

    for (var i = 0; i < baselayerList.length; i++) {
        if (baselayer === baselayerList[i].name) {
//            jscallback.log('getOverlayValues: ' + baselayerList[i].overlays);

            result = baselayerList[i].overlays.slice(0);
            break;
        }
    }
    
    return result;
}

// set loaded preferences from TrackMap
function setOverlayValues(baselayer, overlays) {
//    jscallback.log('setOverlayValues: ' + baselayer + " to " + overlays);
    
    for (var i = 0; i < baselayerList.length; i++) {
        if (baselayer === baselayerList[i].name) {
//            jscallback.log('setOverlayValues: ' + baselayerList[i].overlays);
            
            baselayerList[i].overlays = overlays.slice(0);
        }
    }
}

/*******************************************************************************
 * 
 * Functions for the dynamics when using maps
 * 
 *******************************************************************************/

// initialize everything for base layer #0
var currentBaselayer = 0;
var currentOverlays = baselayerList[0].overlays.slice(0);
baselayerchange({layer: baselayerList[0].layer});

// TFE, 20261205: by name instead of the index of the input in the layer control - the control may be a tree with groups
// (plan 3c); the layer control notices the new base layer on the map itself, ticks it and fires 'baselayerchange'
function setCurrentBaselayer(name) {
//    jscallback.log('setCurrentBaselayer to: ' + name);
    var layer = baseMaps[name];
    if (!layer) {
        jscallback.log('setCurrentBaselayer: unknown base layer ' + name);
        return;
    }
    var alreadyShown = myMap.hasLayer(layer);
    myMap.eachLayer(function (other) {
        if (other !== layer && isBaselayer(other)) {
            myMap.removeLayer(other);
        }
    });
    myMap.addLayer(layer);
    if (alreadyShown || typeof controlLayer === 'undefined') {
        // no event from the layer control: already shown (e.g. the first one at the start) or no layer control at all
        baselayerchange({layer: layer});
    }
    // open the group of the base layer in the tree - not if the user's open groups were given (plan 3d)
    if (typeof controlLayer !== 'undefined' && controlLayer.expandSelected && expandSelectedGroup) {
        controlLayer.expandSelected();
    }
}
function isBaselayer(layer) {
    for (var i = 0; i < baselayerList.length; i++) {
        if (layer === baselayerList[i].layer) {
            return true;
        }
    }
    return false;
}
function getCurrentBaselayer() {
    return currentBaselayer < 0 ? baselayerList[0].name : baselayerList[currentBaselayer].name;
}

// add automatically for maps that need the additional info
// TFE, 20261205: by layer, not by name - a tree as layer control sends an index as name (plan 3c)
function baselayerchange(e) {
    currentBaselayer = -1;
    for (var i = 0; i < baselayerList.length; i++) {
        if (e.layer === baselayerList[i].layer) {
//            jscallback.log('baselayerchange to: ' + i + ' from ' + currentBaselayer);

            currentBaselayer = i;
            break;
        }
    }
    if (currentBaselayer < 0) {
        // not one of ours
        return;
    }

//    logOverlays();
    
    // go through all 
    baselayerList[currentBaselayer].overlays.forEach(function (item, index) {
//        jscallback.log('working on: ' + item + ', ' + index);
//        jscallback.log('working on: ' + currentOverlays[index] + ', ' + item + ', ' + overlaysList[index].name);
        
        if (currentOverlays[index] !== item) {
            // remove if previously present
            if (currentOverlays[index]) {
//                jscallback.log('myMap.removeLayer');
                myMap.removeLayer(overlaysList[index].layer);
            }

            // add if to be used
            if (item && overlaysList[index].visible) {
//                jscallback.log('myMap.addLayer');
                myMap.addLayer(overlaysList[index].layer);
            }
        }
        
        // TFE, 20230326: no need to mess around with the layer control after adding the enabled overlays!
        // The Layers Control listens to what happens on the map.
        // So if you programmatically add your overlays to the map (`map.addLayer(myOverlay)`), the Layers Control will tick its checkboxes to reflect their presence.prototype    
//        // update Layer control
//        controlLayer.removeLayer(overlaysList[index].layer);
//        if (overlaysList[index].visible) {
//            controlLayer.addOverlay(overlaysList[index].layer, overlaysList[index].name);
//        }
    });

    // TFE, 20261205: during a click in the layer control the control doesn't update its checkboxes for the overlays
    // switched above - stale checkboxes would add them again with the next click for the wrong base layer (final review
    // of plan 3c); so update the control once the click is done - and open the group of the base layer again (tree)
    if (typeof controlLayer !== 'undefined' && controlLayer._handlingClick) {
        setTimeout(function () {
            controlLayer._update();
            if (controlLayer.expandSelected && expandSelectedGroup) {
                controlLayer.expandSelected();
            }
        }, 0);
    }

//    jscallback.log('baseLayerChange done: ' + e.name + ', ' + currentOverlays);
}
myMap.on('baselayerchange', baselayerchange);

function overlayadd(e) {
//    jscallback.log('overlayadd: ' + e.name + ' for baselayer: ' + currentBaselayer);
    overlayChanged(e, true);
}
function overlayremove(e) {
//    jscallback.log('overlayremove: ' + e.name + ' for baselayer: ' + currentBaselayer);
    overlayChanged(e, false);
}
function overlayChanged(e, value) {
    for (var i = 0; i < overlaysList.length; i++) {
        if (e.layer === overlaysList[i].layer) {
//            jscallback.log('overlayChanged to ' + value + ' for baselayer: ' + currentBaselayer + ' and overlay: ' + i);
            
            currentOverlays[i] = value;
    
            // update value for baselayer as well to store for next usage
            baselayerList[currentBaselayer].overlays[i] = value;
            break;
        }
    }

//    logOverlays();
}
myMap.on('overlayadd', overlayadd);
myMap.on('overlayremove', overlayremove);

function logOverlays() {
    jscallback.log('------------------------------------------------------------------------------------------');
    for (var i = 0; i < baselayerList.length; i++) {
        jscallback.log('baselayer: ' + baselayerList[i].name + ', overlays: ' + baselayerList[i].overlays);
    }
    jscallback.log('------------------------------------------------------------------------------------------');
}
