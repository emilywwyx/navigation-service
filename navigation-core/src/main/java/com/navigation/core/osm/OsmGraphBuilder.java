package com.navigation.core.osm;

import com.navigation.proto.BoundingBox;
import com.navigation.proto.GeoPoint;
import com.navigation.proto.NavigationEdge;
import com.navigation.proto.NavigationGraph;
import com.navigation.proto.NavigationNode;
import com.navigation.proto.RoadType;

import java.util.List;
import java.util.Map;

/**
 * Converts a flat list of {@link OsmElement}s into a routable
 * {@link NavigationGraph} protobuf.
 *
 * <p><b>Milestone 1 TODO</b>: implement {@link #build(List, String)}.
 *
 * <h2>Suggested algorithm</h2>
 * <pre>
 * Step 1 – Index nodes
 *   Build a Map&lt;Long, OsmElement.Node&gt; so you can look up
 *   coordinates by node ID in O(1).
 *
 * Step 2 – Filter to routable ways
 *   Keep only OsmElement.Way elements whose tags include a routable
 *   "highway" value (use the provided {@link #isRoutable} helper).
 *
 * Step 3 – Detect junction nodes
 *   A node must become a graph vertex if:
 *     a) It is referenced by ≥ 2 distinct ways  (true road intersection), OR
 *     b) It is the first or last node of any way (endpoint / dead-end).
 *
 * Step 4 – Split ways into directed edges
 *   Walk each way's node sequence.  Every time you reach a junction node,
 *   emit a NavigationEdge from the start of the current segment to that node.
 *   Intermediate (non-junction) nodes are NOT graph vertices; store their
 *   coordinates in the edge's {@code shape} field to preserve road geometry.
 *   Use {@link #haversineMeters} to calculate edge distances.
 *
 * Step 5 – Handle directionality
 *   Bidirectional roads → emit two anti-parallel edges (A→B and B→A).
 *   One-way roads       → emit only the legal direction.
 *   Use {@link #isOneWay} / {@link #isOneWayReversed} to decide.
 *
 * Step 6 – Build NavigationNodes
 *   Create a NavigationNode for every junction/endpoint node ID.
 *   Mark it as a junction if its total edge degree (in + out) ≥ 3.
 *
 * Step 7 – Compute the BoundingBox from the graph node coordinates.
 *
 * Step 8 – Assemble and return the NavigationGraph protobuf.
 * </pre>
 *
 * <h2>Provided helpers</h2>
 * <ul>
 *   <li>{@link #haversineMeters}    – great-circle distance between two coordinates</li>
 *   <li>{@link #toRoadType}         – OSM {@code highway} tag → {@link RoadType} enum</li>
 *   <li>{@link #isRoutable}         – should this way appear in the routing graph?</li>
 *   <li>{@link #isOneWay}           – is travel restricted to one direction?</li>
 *   <li>{@link #isOneWayReversed}   – is the legal direction opposite to node order?</li>
 *   <li>{@link #parseMaxSpeedKmh}   – parse {@code "50 mph"} / {@code "80 km/h"} → int</li>
 * </ul>
 */
public class OsmGraphBuilder {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Build a {@link NavigationGraph} from a parsed list of OSM elements.
     *
     * @param elements   output of {@link OsmParser#parse}
     * @param regionName label embedded in the graph metadata (e.g. "lower-manhattan")
     * @return the constructed navigation graph
     */
    public NavigationGraph build(List<OsmElement> elements, String regionName) {
        // Milestone 1 TODO: Implement the OSM → NavigationGraph conversion.
        //
        // Follow the eight-step algorithm described in the class Javadoc above.
        //
        // Protobuf builder pattern quick reference:
        //
        //   NavigationNode node = NavigationNode.newBuilder()
        //       .setId(osmNodeId)
        //       .setPosition(GeoPoint.newBuilder()
        //           .setLatitude(lat)
        //           .setLongitude(lon)
        //           .build())
        //       .setJunction(true)
        //       .build();
        //
        //   NavigationEdge edge = NavigationEdge.newBuilder()
        //       .setId(edgeId)
        //       .setFromNodeId(fromId)
        //       .setToNodeId(toId)
        //       .setDistanceMeters(distanceMeters)
        //       .setRoadType(toRoadType(tags.get("highway")))
        //       .setName(tags.getOrDefault("name", ""))
        //       .setMaxSpeedKmh(parseMaxSpeedKmh(tags.get("maxspeed")))
        //       .addAllShape(intermediateGeoPoints)   // non-junction nodes between from and to
        //       .build();
        //
        //   NavigationGraph graph = NavigationGraph.newBuilder()
        //       .setRegionName(regionName)
        //       .setCreatedAtEpoch(System.currentTimeMillis() / 1000)
        //       .setBoundingBox(bbox)
        //       .addAllNodes(nodes)
        //       .addAllEdges(edges)
        //       .build();

        throw new UnsupportedOperationException(
                "TODO: implement OsmGraphBuilder.build() – see the class Javadoc for guidance");
    }

    // ── Provided helper methods ───────────────────────────────────────────────
    // These are given to you. Use them freely inside your build() implementation.

    /**
     * Returns {@code true} for ways that represent drivable or walkable routes.
     * Ways without a {@code highway} tag (buildings, waterways, etc.) return {@code false}.
     */
    public static boolean isRoutable(Map<String, String> tags) {
        String highway = tags.get("highway");
        if (highway == null) return false;
        return switch (highway) {
            case "motorway", "motorway_link",
                 "trunk", "trunk_link",
                 "primary", "primary_link",
                 "secondary", "secondary_link",
                 "tertiary", "tertiary_link",
                 "residential", "living_street", "unclassified",
                 "service",
                 "pedestrian", "footway", "cycleway", "path",
                 "steps", "track" -> true;
            default -> false;
        };
    }

    /**
     * Returns {@code true} when only one direction of travel is legal on this way.
     * Covers explicit {@code oneway} tags and implicit rules for motorways /
     * roundabouts.
     */
    public static boolean isOneWay(Map<String, String> tags) {
        String oneway   = tags.get("oneway");
        String highway  = tags.get("highway");
        String junction = tags.get("junction");
        if ("yes".equals(oneway) || "true".equals(oneway) || "1".equals(oneway)) return true;
        if ("-1".equals(oneway)) return true;
        if ("motorway".equals(highway) || "motorway_link".equals(highway)) return true;
        if ("roundabout".equals(junction) || "circular".equals(junction)) return true;
        return false;
    }

    /**
     * Returns {@code true} when the legal travel direction is <em>opposite</em>
     * to the way's node order ({@code oneway=-1}).
     */
    public static boolean isOneWayReversed(Map<String, String> tags) {
        return "-1".equals(tags.get("oneway"));
    }

    /**
     * Parse the {@code maxspeed} OSM tag into km/h.
     * Handles {@code "50"}, {@code "30 mph"}, {@code "80 km/h"}.
     * Country codes ({@code "FR:urban"}) and unrecognised values return {@code 0}.
     */
    public static int parseMaxSpeedKmh(String value) {
        if (value == null || value.isBlank()) return 0;
        value = value.strip();
        try {
            if (value.matches("[0-9]+")) return Integer.parseInt(value);
            String lower = value.toLowerCase();
            if (lower.endsWith("mph")) {
                double mph = Double.parseDouble(value.substring(0, lower.indexOf("mph")).strip());
                return (int) Math.round(mph * 1.60934);
            }
            if (lower.endsWith("km/h") || lower.endsWith("kph")) {
                return Integer.parseInt(value.split("[\\s/k]")[0]);
            }
        } catch (NumberFormatException ignored) { }
        return 0;
    }

    /**
     * Maps an OSM {@code highway} tag value to the protobuf {@link RoadType} enum.
     */
    public static RoadType toRoadType(String highway) {
        if (highway == null) return RoadType.ROAD_TYPE_UNKNOWN;
        return switch (highway) {
            case "motorway", "motorway_link"       -> RoadType.ROAD_TYPE_MOTORWAY;
            case "trunk", "trunk_link"             -> RoadType.ROAD_TYPE_TRUNK;
            case "primary", "primary_link"         -> RoadType.ROAD_TYPE_PRIMARY;
            case "secondary", "secondary_link"     -> RoadType.ROAD_TYPE_SECONDARY;
            case "tertiary", "tertiary_link"       -> RoadType.ROAD_TYPE_TERTIARY;
            case "residential", "living_street",
                 "unclassified"                    -> RoadType.ROAD_TYPE_RESIDENTIAL;
            case "service", "track"                -> RoadType.ROAD_TYPE_SERVICE;
            case "footway", "pedestrian", "steps"  -> RoadType.ROAD_TYPE_FOOTWAY;
            case "cycleway"                        -> RoadType.ROAD_TYPE_CYCLEWAY;
            case "path"                            -> RoadType.ROAD_TYPE_PATH;
            default                                -> RoadType.ROAD_TYPE_UNKNOWN;
        };
    }

    /**
     * Haversine formula – great-circle distance between two WGS-84 coordinates,
     * in metres.
     */
    public static double haversineMeters(double lat1, double lon1,
                                         double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_RADIUS_METERS * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
