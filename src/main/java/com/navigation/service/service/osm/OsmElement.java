package com.navigation.service.service.osm;

import java.util.Map;

/**
 * Raw representation of an OSM element (node, way, or relation) as parsed
 * from source data before conversion to the navigation graph.
 */
public sealed interface OsmElement permits OsmElement.Node, OsmElement.Way, OsmElement.Relation {

    long id();
    Map<String, String> tags();

    /**
     * An OSM node – a single geographic point.
     *
     * @param id       OSM node ID
     * @param lat      latitude in decimal degrees
     * @param lon      longitude in decimal degrees
     * @param tags     key-value metadata
     */
    record Node(long id, double lat, double lon, Map<String, String> tags) implements OsmElement {}

    /**
     * An OSM way – an ordered list of node references, representing roads, paths, etc.
     *
     * @param id       OSM way ID
     * @param nodeRefs ordered list of referenced node IDs
     * @param tags     key-value metadata
     */
    record Way(long id, java.util.List<Long> nodeRefs, Map<String, String> tags) implements OsmElement {}

    /**
     * An OSM relation – a grouping of nodes, ways, or other relations.
     *
     * @param id      OSM relation ID
     * @param members member references
     * @param tags    key-value metadata
     */
    record Relation(long id, java.util.List<Member> members, Map<String, String> tags) implements OsmElement {}

    record Member(long ref, String type, String role) {}
}
