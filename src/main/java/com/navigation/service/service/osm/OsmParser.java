package com.navigation.service.service.osm;

import java.io.InputStream;
import java.util.List;

/**
 * Strategy interface for parsing raw OSM data from a given input stream.
 * <p>
 * Implementations should handle specific formats:
 * <ul>
 *   <li>{@link OsmXmlParser}  – plain {@code .osm} XML files</li>
 *   <li>{@link OsmPbfParser}  – compressed {@code .osm.pbf} binary files</li>
 * </ul>
 */
public interface OsmParser {

    /**
     * Parse all OSM elements from the given stream.
     *
     * @param inputStream raw data stream; the caller is responsible for closing it
     * @return ordered list of parsed {@link OsmElement}s
     * @throws OsmParseException if the data cannot be read or is malformed
     */
    List<OsmElement> parse(InputStream inputStream);
}
