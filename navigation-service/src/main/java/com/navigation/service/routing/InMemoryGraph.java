package com.navigation.service.routing;

import com.navigation.proto.BoundingBox;
import com.navigation.proto.NavigationEdge;
import com.navigation.proto.NavigationGraph;
import com.navigation.proto.NavigationNode;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * An adjacency-list representation of a {@link NavigationGraph}, optimised for
 * repeated shortest-path queries.
 *
 * <p>Built once from the protobuf message and then kept alive for the lifetime
 * of the service process (managed by {@link com.navigation.service.service.RouteService}).
 * Construction is O(N + E); all routing queries operate on this structure.
 *
 * <p><b>Nearest-node lookup:</b> The current {@link #nearestNode} implementation
 * does a linear O(N) scan. For production workloads this should be replaced with
 * a spatial index (e.g. a KD-tree or R-tree over node coordinates).
 */
public class InMemoryGraph {

    private final String regionName;
    private final BoundingBox boundingBox;

    /** node id → NavigationNode */
    private final Map<Long, NavigationNode> nodesById;

    /** node id → outgoing edges (directed) */
    private final Map<Long, List<NavigationEdge>> adjacencyList;

    private InMemoryGraph(String regionName,
                          BoundingBox boundingBox,
                          Map<Long, NavigationNode> nodesById,
                          Map<Long, List<NavigationEdge>> adjacencyList) {
        this.regionName    = regionName;
        this.boundingBox   = boundingBox;
        this.nodesById     = nodesById;
        this.adjacencyList = adjacencyList;
    }

    // ── Factory ───────────────────────────────────────────────────────────────

    /**
     * Build an {@link InMemoryGraph} from a fully constructed {@link NavigationGraph}
     * protobuf message.
     *
     * @param proto the navigation graph
     * @return an in-memory routing graph
     */
    public static InMemoryGraph from(NavigationGraph proto) {
        Map<Long, NavigationNode> nodesById = new HashMap<>(proto.getNodesCount() * 2);
        for (NavigationNode node : proto.getNodesList()) {
            nodesById.put(node.getId(), node);
        }

        Map<Long, List<NavigationEdge>> adjacencyList = new HashMap<>(nodesById.size() * 2);
        for (NavigationEdge edge : proto.getEdgesList()) {
            adjacencyList
                    .computeIfAbsent(edge.getFromNodeId(), k -> new java.util.ArrayList<>())
                    .add(edge);
        }

        // Make adjacency lists unmodifiable for safety
        adjacencyList.replaceAll((k, v) -> Collections.unmodifiableList(v));

        return new InMemoryGraph(
                proto.getRegionName(),
                proto.getBoundingBox(),
                Collections.unmodifiableMap(nodesById),
                Collections.unmodifiableMap(adjacencyList)
        );
    }

    // ── Query API ─────────────────────────────────────────────────────────────

    public String getRegionName() { return regionName; }

    public BoundingBox getBoundingBox() { return boundingBox; }

    public int nodeCount() { return nodesById.size(); }

    public int edgeCount() {
        return adjacencyList.values().stream().mapToInt(List::size).sum();
    }

    /**
     * Look up a node by its OSM-derived ID.
     */
    public Optional<NavigationNode> findNode(long nodeId) {
        return Optional.ofNullable(nodesById.get(nodeId));
    }

    /**
     * Return the outgoing edges from a node (empty list if node has no outgoing edges).
     */
    public List<NavigationEdge> outgoingEdges(long nodeId) {
        return adjacencyList.getOrDefault(nodeId, List.of());
    }

    /**
     * Find the routing node geographically closest to the given coordinate.
     *
     * <p>Current implementation is O(N). For large graphs (>100k nodes) consider
     * replacing with a KD-tree or geohash index.
     *
     * @param lat latitude in decimal degrees
     * @param lon longitude in decimal degrees
     * @return the nearest node, or empty if the graph has no nodes
     */
    public Optional<NavigationNode> nearestNode(double lat, double lon) {
        NavigationNode best = null;
        double bestDist = Double.MAX_VALUE;

        for (NavigationNode node : nodesById.values()) {
            double d = approxDistSq(lat, lon,
                    node.getPosition().getLatitude(),
                    node.getPosition().getLongitude());
            if (d < bestDist) {
                bestDist = d;
                best = node;
            }
        }
        return Optional.ofNullable(best);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Squared equirectangular approximation – cheap and sufficient for nearest-node
     * lookup when comparing relative distances within a small region.
     */
    private static double approxDistSq(double lat1, double lon1, double lat2, double lon2) {
        double dLat = lat2 - lat1;
        double dLon = (lon2 - lon1) * Math.cos(Math.toRadians((lat1 + lat2) / 2));
        return dLat * dLat + dLon * dLon;
    }
}
