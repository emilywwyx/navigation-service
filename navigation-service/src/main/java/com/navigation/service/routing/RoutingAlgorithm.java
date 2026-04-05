package com.navigation.service.routing;

import com.navigation.service.routing.model.RouteResult;

/**
 * Strategy interface for shortest-path algorithms operating on an
 * {@link InMemoryGraph}.
 *
 * <p>All implementations must be <b>stateless</b> and thread-safe; a single
 * instance is reused across concurrent routing requests.
 *
 * <p>Available implementations:
 * <ul>
 *   <li>{@link DijkstraRouter} – classic single-source shortest path</li>
 *   <li>{@link AStarRouter}    – Dijkstra + geographic heuristic (faster in practice)</li>
 * </ul>
 */
public interface RoutingAlgorithm {

    /**
     * Compute the shortest path between two nodes in the graph.
     *
     * @param graph        the routing graph for the region
     * @param sourceNodeId start node (must exist in the graph)
     * @param targetNodeId end node (must exist in the graph)
     * @return a {@link RouteResult} describing the path; {@link RouteResult#found()}
     *         is {@code false} when no path exists
     */
    RouteResult findRoute(InMemoryGraph graph, long sourceNodeId, long targetNodeId);
}
