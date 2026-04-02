package com.navigation.service.service.osm;

import com.navigation.service.proto.NavigationEdge;
import com.navigation.service.proto.NavigationGraph;
import com.navigation.service.proto.NavigationNode;
import com.navigation.service.proto.RoadType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Converts a flat list of raw {@link OsmElement}s into a {@link NavigationGraph}
 * protobuf message suitable for routing.
 *
 * <p>Conversion steps:
 * <ol>
 *   <li>Index all {@link OsmElement.Node}s by ID.</li>
 *   <li>Filter {@link OsmElement.Way}s to routable road types only.</li>
 *   <li>Identify junction nodes (referenced by ≥2 ways or at way endpoints).</li>
 *   <li>Split ways at junctions into directed {@link NavigationEdge}s.</li>
 *   <li>Calculate Haversine distance for each edge.</li>
 *   <li>Emit bidirectional edges for two-way roads.</li>
 * </ol>
 */
@Component
public class OsmGraphBuilder {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    /**
     * Build a {@link NavigationGraph} from the given OSM elements.
     *
     * @param elements  flat list of parsed OSM elements
     * @param regionName human-readable name for the region (used in metadata)
     * @return the constructed navigation graph
     */
    public NavigationGraph build(List<OsmElement> elements, String regionName) {
        Map<Long, OsmElement.Node> nodeIndex = indexNodes(elements);
        List<OsmElement.Way> routableWays = filterRoutableWays(elements);

        // TODO: step 3 – identify junction nodes
        // TODO: step 4 – split ways at junctions → edges
        // TODO: step 5 – calculate Haversine distances
        // TODO: step 6 – emit bidirectional edges for two-way roads
        // TODO: derive bounding box from node coordinates

        return NavigationGraph.newBuilder()
                .setRegionName(regionName)
                .setCreatedAtEpoch(System.currentTimeMillis() / 1000)
                .build();
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private Map<Long, OsmElement.Node> indexNodes(List<OsmElement> elements) {
        return elements.stream()
                .filter(e -> e instanceof OsmElement.Node)
                .map(e -> (OsmElement.Node) e)
                .collect(Collectors.toMap(OsmElement.Node::id, n -> n));
    }

    private List<OsmElement.Way> filterRoutableWays(List<OsmElement> elements) {
        return elements.stream()
                .filter(e -> e instanceof OsmElement.Way)
                .map(e -> (OsmElement.Way) e)
                .filter(w -> isRoutable(w.tags()))
                .toList();
    }

    /**
     * Returns {@code true} for ways that represent drivable or walkable roads.
     */
    private boolean isRoutable(Map<String, String> tags) {
        String highway = tags.get("highway");
        if (highway == null) return false;
        return switch (highway) {
            case "motorway", "trunk", "primary", "secondary", "tertiary",
                 "residential", "service", "unclassified",
                 "footway", "cycleway", "path", "pedestrian", "living_street" -> true;
            default -> false;
        };
    }

    /**
     * Maps an OSM {@code highway} tag value to the protobuf {@link RoadType} enum.
     */
    static RoadType toRoadType(String highway) {
        if (highway == null) return RoadType.ROAD_TYPE_UNKNOWN;
        return switch (highway) {
            case "motorway"              -> RoadType.ROAD_TYPE_MOTORWAY;
            case "trunk"                 -> RoadType.ROAD_TYPE_TRUNK;
            case "primary"               -> RoadType.ROAD_TYPE_PRIMARY;
            case "secondary"             -> RoadType.ROAD_TYPE_SECONDARY;
            case "tertiary"              -> RoadType.ROAD_TYPE_TERTIARY;
            case "residential",
                 "living_street",
                 "unclassified"          -> RoadType.ROAD_TYPE_RESIDENTIAL;
            case "service"               -> RoadType.ROAD_TYPE_SERVICE;
            case "footway", "pedestrian" -> RoadType.ROAD_TYPE_FOOTWAY;
            case "cycleway"              -> RoadType.ROAD_TYPE_CYCLEWAY;
            case "path"                  -> RoadType.ROAD_TYPE_PATH;
            default                      -> RoadType.ROAD_TYPE_UNKNOWN;
        };
    }

    /**
     * Haversine formula: great-circle distance between two coordinates in meters.
     */
    static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_RADIUS_METERS * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
