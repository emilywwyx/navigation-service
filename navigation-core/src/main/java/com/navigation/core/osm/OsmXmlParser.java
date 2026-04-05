package com.navigation.core.osm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SAX-based streaming parser for OpenStreetMap XML ({@code .osm}) files.
 *
 * <p>Uses SAX (Simple API for XML) rather than DOM so that the file is never
 * loaded into memory in its entirety. Only the current element's attributes are
 * kept on the stack at any given time; completed elements are appended to a flat
 * {@code List<OsmElement>} and become eligible for GC once the graph builder
 * processes them.
 *
 * <p>OSM XML schema:
 * <a href="https://wiki.openstreetmap.org/wiki/OSM_XML">OSM wiki – OSM XML</a>
 */
public class OsmXmlParser implements OsmParser {

    private static final Logger log = LoggerFactory.getLogger(OsmXmlParser.class);

    @Override
    public List<OsmElement> parse(InputStream inputStream) {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            // Disable external entity resolution (XXE prevention)
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);

            SAXParser parser = factory.newSAXParser();
            OsmSaxHandler handler = new OsmSaxHandler();
            parser.parse(inputStream, handler);

            List<OsmElement> elements = handler.getElements();
            log.info("Parsed {} OSM elements ({} nodes, {} ways, {} relations)",
                    elements.size(),
                    handler.nodeCount,
                    handler.wayCount,
                    handler.relationCount);
            return elements;

        } catch (OsmParseException e) {
            throw e;
        } catch (Exception e) {
            throw new OsmParseException("Failed to parse OSM XML: " + e.getMessage(), e);
        }
    }

    // ── SAX handler ───────────────────────────────────────────────────────────

    private static class OsmSaxHandler extends DefaultHandler {

        private final List<OsmElement> elements = new ArrayList<>();

        // Counters for logging
        int nodeCount     = 0;
        int wayCount      = 0;
        int relationCount = 0;

        // ── Current element state ─────────────────────────────────────────────
        // Only one of these is "active" at a time, matching the OSM nesting rules
        // (elements cannot be nested inside each other).

        private String currentType; // "node" | "way" | "relation" | null

        private long                    currentId;
        private double                  currentLat;
        private double                  currentLon;
        private Map<String, String>     currentTags;
        private List<Long>              currentNodeRefs;
        private List<OsmElement.Member> currentMembers;

        @Override
        public void startElement(String uri, String localName, String qName,
                                 Attributes attrs) throws SAXException {
            switch (qName) {
                case "node" -> {
                    currentType    = "node";
                    currentId      = parseLong(attrs, "id");
                    currentLat     = parseDouble(attrs, "lat");
                    currentLon     = parseDouble(attrs, "lon");
                    currentTags    = new HashMap<>();
                }
                case "way" -> {
                    currentType     = "way";
                    currentId       = parseLong(attrs, "id");
                    currentTags     = new HashMap<>();
                    currentNodeRefs = new ArrayList<>();
                }
                case "relation" -> {
                    currentType    = "relation";
                    currentId      = parseLong(attrs, "id");
                    currentTags    = new HashMap<>();
                    currentMembers = new ArrayList<>();
                }
                case "nd" -> {
                    // <nd ref="NODE_ID"/> – child of <way>
                    if ("way".equals(currentType)) {
                        currentNodeRefs.add(parseLong(attrs, "ref"));
                    }
                }
                case "tag" -> {
                    // <tag k="KEY" v="VALUE"/> – child of any element
                    if (currentTags != null) {
                        String k = attrs.getValue("k");
                        String v = attrs.getValue("v");
                        if (k != null && v != null) {
                            currentTags.put(k, v);
                        }
                    }
                }
                case "member" -> {
                    // <member type="…" ref="…" role="…"/> – child of <relation>
                    if ("relation".equals(currentType)) {
                        String role = attrs.getValue("role");
                        currentMembers.add(new OsmElement.Member(
                                parseLong(attrs, "ref"),
                                attrs.getValue("type"),
                                role != null ? role : ""));
                    }
                }
                // <osm>, <bounds>, <note>, <meta> – intentionally ignored
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            switch (qName) {
                case "node" -> {
                    elements.add(new OsmElement.Node(
                            currentId, currentLat, currentLon, Map.copyOf(currentTags)));
                    nodeCount++;
                    currentType = null;
                }
                case "way" -> {
                    elements.add(new OsmElement.Way(
                            currentId, List.copyOf(currentNodeRefs), Map.copyOf(currentTags)));
                    wayCount++;
                    currentType = null;
                }
                case "relation" -> {
                    elements.add(new OsmElement.Relation(
                            currentId, List.copyOf(currentMembers), Map.copyOf(currentTags)));
                    relationCount++;
                    currentType = null;
                }
            }
        }

        List<OsmElement> getElements() {
            return Collections.unmodifiableList(elements);
        }

        // ── Attribute helpers ─────────────────────────────────────────────────

        private static long parseLong(Attributes attrs, String name) throws SAXException {
            String v = attrs.getValue(name);
            if (v == null) throw new SAXException("Missing required attribute: " + name);
            try {
                return Long.parseLong(v);
            } catch (NumberFormatException e) {
                throw new SAXException("Invalid long attribute '" + name + "': " + v, e);
            }
        }

        private static double parseDouble(Attributes attrs, String name) throws SAXException {
            String v = attrs.getValue(name);
            if (v == null) throw new SAXException("Missing required attribute: " + name);
            try {
                return Double.parseDouble(v);
            } catch (NumberFormatException e) {
                throw new SAXException("Invalid double attribute '" + name + "': " + v, e);
            }
        }
    }
}
