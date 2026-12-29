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
package tf.gpx.edit.extension;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import me.himanshusoni.gpxparser.GPXConstants;
import me.himanshusoni.gpxparser.modal.Extension;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Wrapper for reading writing extension attributes.
 * Not planned (yet) as a fully fledged editor as in e.g. BaseCamp...
 * 
 * @author thomas
 */
public class KnownExtensionAttributes {
    // the other way to write gpx_style:line, all its children have this prefix as well
    private final static String LINE_PREFIX = "gpx_style:";
    
    /**
     * Formats that need a declaration in the header of a gpx file: their elements have a prefix.
     */
    public static final Set<DefaultExtensionHolder.ExtensionClass> DECLARED_CLASSES = Collections.unmodifiableSet(EnumSet.of(
            DefaultExtensionHolder.ExtensionClass.GarminGPX,
            DefaultExtensionHolder.ExtensionClass.GarminTrkpt,
            DefaultExtensionHolder.ExtensionClass.GarminTrksts,
            DefaultExtensionHolder.ExtensionClass.Locus));

    private final static KnownExtensionAttributes INSTANCE = new KnownExtensionAttributes();

    // TFE, 20200802: at some time in the future this will be real classes with a real xml parser...
    public enum KnownExtension implements IGPXExtension {
        WaypointExtension("WaypointExtension", DefaultExtensionHolder.ExtensionClass.GarminGPX),
        RouteExtension("RouteExtension", DefaultExtensionHolder.ExtensionClass.GarminGPX),
        TrackExtension("TrackExtension", DefaultExtensionHolder.ExtensionClass.GarminGPX),
        
        TrackPointExtension("TrackPointExtension", DefaultExtensionHolder.ExtensionClass.GarminTrkpt),

        TrackStatsExtension("TrackStatsExtension", DefaultExtensionHolder.ExtensionClass.GarminTrksts),
        
        // "locus" as an extension using attributes only BUT they can be extensions to other extensions
        Locus("locus", DefaultExtensionHolder.ExtensionClass.Locus),

        Line("line", DefaultExtensionHolder.ExtensionClass.Line);
        
        // TFE, 20250104: finally, we have our own extension as well.
        // Why? To change the line width unit to pixel - that is what the rest of the worlds uses...
        // TFE, 20260119: lets not go that way... everyone ignores the specification in gpx_style.xsd anyways...
        // "<xsd:documentation> Width, in millimeters, of the line </xsd:documentation>"
        // so we also simply use pixels - or better device independent pixel <- once we know how to do that...
//        GPXEditorLine("gpxeditor_line", DefaultExtensionHolder.ExtensionClass.GPXEditorLine);

        private final String myName;
        private final IGPXExtension myExtensionParent;
        
        private KnownExtension(final String name, final IGPXExtension extParent) {
            myName = name;
            myExtensionParent = extParent;
        }
        
        @Override
        public String getNamespace() {
            return myExtensionParent.getNamespace();
        }
        
        @Override
        public String getName() {
            return myName;
        }
        
        @Override
        public String getSchemaDefinition() {
            return myExtensionParent.getSchemaDefinition();
        }
        
        @Override
        public String getSchemaLocation() {
            return myExtensionParent.getSchemaLocation();
        }
        
        @Override
        public boolean useSeparateNode() {
            return myExtensionParent.useSeparateNode();
        }
        
        @Override
        public String toString() {
            return DefaultExtensionHolder.nameWithNamespace(myExtensionParent, myName);
        }
    }
    
    public enum KnownAttribute {
        //
        // attributes from GpxExtensionsv3.xsd
        //
        
        // Waypoint attributes
        Proximity("Proximity", KnownExtension.WaypointExtension),
        Temperature("Temperature", KnownExtension.WaypointExtension),
        Depth("Depth", KnownExtension.WaypointExtension),
        DisplayMode("DisplayMode", KnownExtension.WaypointExtension),
        Categories("Categories", KnownExtension.WaypointExtension),
        Address("Address", KnownExtension.WaypointExtension),
        PhoneNumber("PhoneNumber", KnownExtension.WaypointExtension),
        
//        // Address attributes
//        StreetAddress(DefaultExtensionHolder.ExtensionClass.GarminGPX),
//        City(DefaultExtensionHolder.ExtensionClass.GarminGPX),
//        State(DefaultExtensionHolder.ExtensionClass.GarminGPX),
//        Country(DefaultExtensionHolder.ExtensionClass.GarminGPX),
//        PostalCode(DefaultExtensionHolder.ExtensionClass.GarminGPX),
        
        // Route & Track attributes
        IsAutoNamed("IsAutoNamed", KnownExtension.RouteExtension),
        DisplayColor_Track("DisplayColor", KnownExtension.TrackExtension),
        DisplayColor_Route("DisplayColor", KnownExtension.RouteExtension),
        
        //
        // attributes from TrackPointExtensionv2.xsd
        //
        
        atemp("atemp", KnownExtension.TrackPointExtension),
        wtemp("wtemp", KnownExtension.TrackPointExtension),
        depth("depth", KnownExtension.TrackPointExtension),
        hr("hr", KnownExtension.TrackPointExtension),
        cad("cad", KnownExtension.TrackPointExtension),
        speed("speed", KnownExtension.TrackPointExtension),
        course("course", KnownExtension.TrackPointExtension),
        bearing("bearing", KnownExtension.TrackPointExtension),
        
        //
        // attributes from TrackStatsExtension.xsd
        //
        
        Distance("Distance", KnownExtension.TrackStatsExtension),
        TimerTime("TimerTime", KnownExtension.TrackStatsExtension),
        TotalElapsedTime("TotalElapsedTime", KnownExtension.TrackStatsExtension),
        MovingTime("MovingTime", KnownExtension.TrackStatsExtension),
        StoppedTime("StoppedTime", KnownExtension.TrackStatsExtension),
        MovingSpeed("MovingSpeed", KnownExtension.TrackStatsExtension),
        MaxSpeed("MaxSpeed", KnownExtension.TrackStatsExtension),
        MaxElevation("MaxElevation", KnownExtension.TrackStatsExtension),
        MinElevation("MinElevation", KnownExtension.TrackStatsExtension),
        Ascent("Ascent", KnownExtension.TrackStatsExtension),
        Descent("Descent", KnownExtension.TrackStatsExtension),
        AvgAscentRate("AvgAscentRate", KnownExtension.TrackStatsExtension),
        MaxAscentRate("MaxAscentRate", KnownExtension.TrackStatsExtension),
        AvgDescentRate("AvgDescentRate", KnownExtension.TrackStatsExtension),
        MaxDescentRate("MaxDescentRate", KnownExtension.TrackStatsExtension),
        Calories("Calories", KnownExtension.TrackStatsExtension),
        AvgHeartRate("AvgHeartRate", KnownExtension.TrackStatsExtension),
        AvgCadence("AvgCadence", KnownExtension.TrackStatsExtension),
        
        //
        // attributes from gpx_style.xsd
        //
        
        color("color", KnownExtension.Line),
        opacity("opacity", KnownExtension.Line),
        width("width", KnownExtension.Line), // Width, in millimeters, of the line - but everybody uses pixels, see LineStyleWriter
        pattern("pattern", KnownExtension.Line),
        linecap("linecap", KnownExtension.Line),
        dasharray("dasharray", KnownExtension.Line),
        extensions("extensions", KnownExtension.Line),

        //
        // attributes LOCUS
        //
        
        activity("activity", KnownExtension.Locus),
        // those are actually extensions UNDER the line extension
        // extension groups can have their own extensions...
        lsColorBase("lsColorBase", KnownExtension.Locus, KnownExtension.Line),
        lsWidth("lsWidth", KnownExtension.Locus, KnownExtension.Line), // same value as "width"
        lsUnits("lsUnits", KnownExtension.Locus, KnownExtension.Line);
        
        //
        // attributes GPXEditorLine
        //
        // TFE, 20260119: we don't do things this way
//        geWidth("geWidth", KnownExtension.GPXEditorLine, KnownExtension.Line), // width in the geUnits
//        geUnits("geUnits", KnownExtension.GPXEditorLine, KnownExtension.Line);
        
        
        private final String myName;
        private final KnownExtension myExtension;
        // TFE, 20211118: in case of "locus" it can be a child extension of another one...
        private final KnownExtension myParentExtension;
        
        private KnownAttribute(final String name, final KnownExtension ext) {
            this(name, ext, null);
        }
        
        private KnownAttribute(final String name, final KnownExtension ext, final KnownExtension parent) {
            myName = name;
            myExtension = ext;
            myParentExtension = parent;
            
            // a parent can only have separate nodes below otherwise it can't have an own extension
            assert (parent == null || parent.useSeparateNode());
        }
        
        public KnownExtension getExtension() {
            return myExtension;
        }
        
        public KnownExtension getParentExtension() {
            return myParentExtension;
        }
        
        @Override
        public String toString() {
            return DefaultExtensionHolder.nameWithNamespace(myExtension, myName);
        }
    }
    
    private KnownExtensionAttributes() {
    }

    public static KnownExtensionAttributes getInstance() {
        return INSTANCE;
    }
    
    // How does the structure with extensions in gpxparser look like?
    //
    // EVERYTHING is an extension, including gpx, track, route, ...
    // An extension can hold arbitrary extension data as HashMap<String, Object>
    // The String indicates the parser that was used to parse the data
    // Extensions can have an own node <extensions>, e.g. line with the attributes of locus
    // 
    // We always use a DefaultExtensionHolder for all kinds of data. This is done by setting it before parsing a gpx/kml file.
    //
    // So the structure is
    //
    // Extension has extension data
    //   Extension data is of type DefaultExtensionHolder
    //     DefaultExtensionHolder has the nodes, extensions of extensions are found there (one level)
    
    /**
     * @param extension item with extensions, e.g. a track
     * @param attr attribute, might belong to an extension of an extension
     * @return its value, null if the item doesn't have it
     */
    public static String getValueForAttribute(final Extension extension, final KnownAttribute attr) {
        final DefaultExtensionHolder extensionHolder = (DefaultExtensionHolder) extension.getExtensionData(DefaultExtensionParser.getInstance().getId());
        final Node attrNode = (extensionHolder == null) ? null : findAttributeNode(extensionHolder, attr);
        return (attrNode == null) ? null : attrNode.getTextContent();
    }

    private static Node findAttributeNode(final DefaultExtensionHolder extensionHolder, final KnownAttribute attr) {
        if (attr.getParentExtension() != null) {
            // TFE, 20211119: extensions can have their own extensions...
            final Node parentNode = findExtensionNode(extensionHolder, attr.getParentExtension());
            final Node extensionsNode = (parentNode == null) ? null : findChild(parentNode, nameOf(KnownAttribute.extensions, parentNode));
            return (extensionsNode == null) ? null : findChild(extensionsNode, attr.toString());
        } else if (attr.getExtension().useSeparateNode()) {
            final Node extNode = findExtensionNode(extensionHolder, attr.getExtension());
            return (extNode == null) ? null : findChild(extNode, nameOf(attr, extNode));
        } else {
            // TFE, 20211118: for locus we have extension data that is not enclosed in a specific node but directly under <extensions>...
            return extensionHolder.getExtensionNodeForName(attr.toString());
        }
    }
    
    /**
     * Sets the value, adds the attribute and the extension(s) around it if missing.
     * 
     * @param extension item with extensions, e.g. a track
     * @param attr attribute, might belong to an extension of an extension
     * @param text new value
     * @throws UnsupportedOperationException for attributes directly under the extensions of the item, e.g. locus:activity
     */
    public static void setValueForAttribute(final Extension extension, final KnownAttribute attr, final String text) {
        // the extension directly under the item
        final KnownExtension outerExtension = (attr.getParentExtension() != null) ? attr.getParentExtension() : attr.getExtension();
        if (!outerExtension.useSeparateNode()) {
            throw new UnsupportedOperationException("Can't write " + attr);
        }
        
        final DefaultExtensionHolder extensionHolder = (DefaultExtensionHolder) extension.getExtensionData(DefaultExtensionParser.getInstance().getId());

        try {
            Node extNode = (extensionHolder == null) ? null : findExtensionNode(extensionHolder, outerExtension);
            final boolean isNewNode = (extNode == null);
            if (isNewNode) {
                extNode = createExtensionNode(getDocument(extensionHolder), outerExtension);
            }

            Node container = extNode;
            if (attr.getParentExtension() != null) {
                container = findOrInsertChild(extNode, KnownAttribute.extensions, extNode);
            }
            final Node attrNode = findOrInsertChild(container, attr, extNode);
            attrNode.setTextContent(text);

            if (isNewNode) {
                addExtensionNode(extension, extensionHolder, extNode);
            }
            moveGarminBeforeLine((DefaultExtensionHolder) extension.getExtensionData(DefaultExtensionParser.getInstance().getId()));
        } catch (ParserConfigurationException ex) {
            Logger.getLogger(KnownExtensionAttributes.class.getName()).log(Level.SEVERE, null, ex);
        }
    }
    
    /**
     * Removes the attribute and the node around it if that is empty then. Does nothing if the item doesn't have it.
     *
     * @param extension item with extensions, e.g. a track
     * @param attr attribute, might belong to an extension of an extension
     */
    public static void removeAttribute(final Extension extension, final KnownAttribute attr) {
        final DefaultExtensionHolder extensionHolder = (DefaultExtensionHolder) extension.getExtensionData(DefaultExtensionParser.getInstance().getId());
        final Node attrNode = (extensionHolder == null) ? null : findAttributeNode(extensionHolder, attr);
        if (attrNode == null) {
            return;
        }

        final Node container = attrNode.getParentNode();
        container.removeChild(attrNode);
        // the extensions of the item itself stay, the holder has the list of their nodes
        if ((attr.getParentExtension() != null || attr.getExtension().useSeparateNode()) && !hasElements(container)) {
            container.getParentNode().removeChild(container);
        }
        extensionHolder.forgetExtensionNodes();
    }

    private static boolean hasElements(final Node node) {
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param extension item with extensions, e.g. a track or a waypoint
     * @return those of the formats declared in the header that are used as prefix in its extensions, nested ones included
     */
    public static Set<DefaultExtensionHolder.ExtensionClass> usedClasses(final Extension extension) {
        final Set<DefaultExtensionHolder.ExtensionClass> result = EnumSet.noneOf(DefaultExtensionHolder.ExtensionClass.class);
        final DefaultExtensionHolder extensionHolder = (DefaultExtensionHolder) extension.getExtensionData(DefaultExtensionParser.getInstance().getId());
        if (extensionHolder != null && extensionHolder.getNodeList() != null) {
            addUsedClasses(extensionHolder.getNodeList(), result);
        }
        return result;
    }

    private static void addUsedClasses(final NodeList nodeList, final Set<DefaultExtensionHolder.ExtensionClass> result) {
        for (int i = 0; i < nodeList.getLength(); i++) {
            final Node node = nodeList.item(i);
            for (DefaultExtensionHolder.ExtensionClass extensionClass : DECLARED_CLASSES) {
                if (node.getNodeName().startsWith(extensionClass.getNamespace() + ":")) {
                    result.add(extensionClass);
                }
            }
            addUsedClasses(node.getChildNodes(), result);
        }
    }

    // current document - if any
    private static Document getDocument(final DefaultExtensionHolder extensionHolder) throws ParserConfigurationException {
        if (extensionHolder != null && extensionHolder.getNodeList() != null && extensionHolder.getNodeList().getLength() > 0) {
            return extensionHolder.getNodeList().item(0).getOwnerDocument();
        }
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
    }
    
    private static Node createExtensionNode(final Document doc, final KnownExtension ext) {
        final Element result = doc.createElement(ext.toString());

        // set xmnls as attribute in case namespace of the extension is empty, e.g.
        // <line xmlns="http://www.topografix.com/GPX/gpx_style/0/2">#
        // instead of
        // <gpx_style:line>
        if (ext.getNamespace().isEmpty()) {
            result.setAttribute("xmlns", ext.getSchemaDefinition());
        }
        return result;
    }
    
    // TFE, 20261229: by its own name - a converted route has gpxx:TrackExtension but might have no gpxx:RouteExtension
    private static Node findExtensionNode(final DefaultExtensionHolder extensionHolder, final KnownExtension ext) {
        Node result = extensionHolder.getExtensionNodeForName(ext.toString());
        if (result == null && ext == KnownExtension.Line) {
            result = extensionHolder.getExtensionNodeForName(LINE_PREFIX + ext);
        }
        if (result == null) {
            // below another node of the same namespace
            final Node outerNode = extensionHolder.getExtensionNodeForClass(ext);
            result = (outerNode == null) ? null : findChild(outerNode, ext.toString());
        }
        return result;
    }
    
    // name of the attribute in this node of its (parent) extension
    private static String nameOf(final KnownAttribute attr, final Node extNode) {
        final boolean hasPrefix = attr.getExtension() == KnownExtension.Line && extNode.getNodeName().startsWith(LINE_PREFIX);
        return hasPrefix ? LINE_PREFIX + attr : attr.toString();
    }
    
    private static Node findChild(final Node node, final String name) {
        for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (name.equals(child.getNodeName())) {
                return child;
            }
        }
        return null;
    }
    
    private static Node findOrInsertChild(final Node container, final KnownAttribute attr, final Node extNode) {
        final Node child = findChild(container, nameOf(attr, extNode));
        if (child != null) {
            return child;
        }
        
        // TFE, 20261229: the schemas demand a sequence - our attributes are declared in that order
        final Set<String> laterNames = new HashSet<>();
        for (KnownAttribute other : KnownAttribute.values()) {
            if (other.ordinal() > attr.ordinal() 
                    && other.getExtension() == attr.getExtension() 
                    && other.getParentExtension() == attr.getParentExtension()) {
                laterNames.add(nameOf(other, extNode));
            }
        }
        
        Node before = container.getFirstChild();
        while (before != null && !laterNames.contains(before.getNodeName())) {
            before = before.getNextSibling();
        }
        // appends if there is no later one
        return container.insertBefore(container.getOwnerDocument().createElement(nameOf(attr, extNode)), before);
    }
    
    // TFE, 20261229: locus map takes the last element - gpxx:DisplayColor behind the line replaces its exact color and opacity
    private static void moveGarminBeforeLine(final DefaultExtensionHolder extensionHolder) {
        final Node lineNode = findExtensionNode(extensionHolder, KnownExtension.Line);
        if (lineNode == null) {
            return;
        }
        
        final Set<String> garminNames = Set.of(KnownExtension.TrackExtension.toString(), KnownExtension.RouteExtension.toString());
        Node node = lineNode.getNextSibling();
        while (node != null) {
            final Node nextNode = node.getNextSibling();
            if (garminNames.contains(node.getNodeName())) {
                // moves the node, the NodeList of the holder follows
                lineNode.getParentNode().insertBefore(node, lineNode);
            }
            node = nextNode;
        }
    }
    
    private static void addExtensionNode(final Extension extension, final DefaultExtensionHolder extensionHolder, final Node extNode) {
        // there is no way to add to a NodeList :-(
        // so we need to go the way of manipulations to create a new / extended NodeList for the extension
        // WARNING: ugly hack coming up...

        // create new extension and add node to it
        // so that we can get a NodeList from there
        final Document doc = extNode.getOwnerDocument();
        final Node dummy = doc.createElement(GPXConstants.NODE_EXTENSIONS);

        if (extensionHolder != null && extensionHolder.getNodeList() != null) {
            // get the current NodeList first
            final NodeList curList = extensionHolder.getNodeList();
            for (int i = 0; i < curList.getLength(); i++) {
                // https://stackoverflow.com/questions/5786936/create-xml-document-using-nodelist
                dummy.appendChild(doc.importNode(curList.item(i), true));
            }
        }
        dummy.appendChild(extNode);

        if (extensionHolder != null) {
            // we have an extended extension
            extensionHolder.setNodeList(dummy.getChildNodes());
        } else {
            // we have a brand new extension
            extension.addExtensionData(DefaultExtensionParser.getInstance().getId(), new DefaultExtensionHolder(dummy.getChildNodes()));
        }
    }
}
