package com.navigation.service.service.osm;

import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses OpenStreetMap data in the standard XML ({@code .osm}) format.
 * <p>
 * The OSM XML schema is documented at
 * <a href="https://wiki.openstreetmap.org/wiki/OSM_XML">OSM wiki – OSM XML</a>.
 *
 * <p><b>TODO:</b> Implement SAX-based streaming parsing for memory efficiency
 * on large datasets (avoid loading the entire DOM into memory).
 */
@Component
public class OsmXmlParser implements OsmParser {

    @Override
    public List<OsmElement> parse(InputStream inputStream) {
        // TODO: implement SAX streaming parser
        //   1. Parse <node> elements → OsmElement.Node
        //   2. Parse <way>  elements → OsmElement.Way  (collect <nd ref="…"> children)
        //   3. Parse <relation> elements → OsmElement.Relation
        //   4. Collect <tag k="…" v="…"> children into a Map for each element
        return new ArrayList<>();
    }
}
