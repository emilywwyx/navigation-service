package com.navigation.service.routing;

import com.navigation.proto.NavigationNode;
import com.navigation.service.routing.model.RouteResult;
import com.navigation.service.routing.model.RouteStep;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * A* shortest-path algorithm with a Haversine geographic heuristic.
 *
 * <p>A* is equivalent to Dijkstra when the heuristic is admissible (never
 * overestimates the true remaining distance). Using straight-line Haversine
 * distance as {@code h(n)} satisfies admissibility because roads are never
 * shorter than a straight line.
 *
 * <p>In practice A* explores significantly fewer nodes than plain Dijkstra on
 * road networks, especially for long-distance routes.
 *
 * <p><b>Cost function:</b> {@code f(n) = g(n) + h(n)}<br>
 * where {@code g(n)} is the exact distance from source to {@code n} along the
 * best-known path, and {@code h(n)} is the Haversine distance from {@code n}
 * to the target node.
 */
@Component
public class AStarRouter implements RoutingAlgorithm {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    @Override
    public RouteResult findRoute(InMemoryGraph graph, long sourceNodeId, long targetNodeId) {
        NavigationNode target = graph.findNode(targetNodeId).orElse(null);
        if (target == null) {
            return RouteResult.notFound(sourceNodeId, targetNodeId);
        }

        // ── Step 1: initialise cost maps ───────────────────────────────────────
        // g[v]    = exact cost from source to v
        // pred[v] = [predecessorNodeId, edgeId] that achieved g[v]
        Map<Long, Double> g    = new HashMap<>();
        Map<Long, long[]> pred = new HashMap<>(); // [prevNodeId, edgeId]
        g.put(sourceNodeId, 0.0);

        // ── Step 2: open set (min-heap on f = g + h) ──────────────────────────
        // Entry: [f-score, nodeId]
        PriorityQueue<double[]> openSet = new PriorityQueue<>(
                (a, b) -> Double.compare(a[0], b[0]));
        openSet.offer(new double[]{heuristic(graph, sourceNodeId, target), sourceNodeId});

        // ── Step 3: main loop ──────────────────────────────────────────────────
        while (!openSet.isEmpty()) {
            double[] entry  = openSet.poll();
            long     nodeId = (long) entry[1];

            // Target reached
            if (nodeId == targetNodeId) {
                break;
            }

            double gCurrent = g.getOrDefault(nodeId, Double.MAX_VALUE);

            // Stale open-set entry
            if (entry[0] - heuristic(graph, nodeId, target) > gCurrent + 1e-9) {
                continue;
            }

            // TODO: relax outgoing edges
            //   for (NavigationEdge edge : graph.outgoingEdges(nodeId)) {
            //       long   neighbor    = edge.getToNodeId();
            //       double tentativeG  = gCurrent + edge.getDistanceMeters();
            //       if (tentativeG < g.getOrDefault(neighbor, Double.MAX_VALUE)) {
            //           g.put(neighbor, tentativeG);
            //           pred.put(neighbor, new long[]{nodeId, edge.getId()});
            //           double f = tentativeG + heuristic(graph, neighbor, target);
            //           openSet.offer(new double[]{f, neighbor});
            //       }
            //   }
        }

        // ── Step 4: check reachability ─────────────────────────────────────────
        if (!g.containsKey(targetNodeId)) {
            return RouteResult.notFound(sourceNodeId, targetNodeId);
        }

        // ── Step 5: reconstruct path ───────────────────────────────────────────
        // TODO: walk pred[] from targetNodeId back to sourceNodeId,
        //       collect RouteSteps (reuse DijkstraRouter.buildStepShape),
        //       reverse and return.
        List<RouteStep> steps = List.of(); // placeholder

        double totalDist = g.get(targetNodeId);
        long   estSecs   = DijkstraRouter.estimateDuration(steps);

        return new RouteResult(true, sourceNodeId, targetNodeId, totalDist, estSecs, steps);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Admissible heuristic: Haversine distance from {@code nodeId} to {@code target}.
     * Returns 0 when the node is not found (safe fallback; degrades A* to Dijkstra).
     */
    private double heuristic(InMemoryGraph graph, long nodeId, NavigationNode target) {
        return graph.findNode(nodeId)
                .map(n -> haversineMeters(
                        n.getPosition().getLatitude(),
                        n.getPosition().getLongitude(),
                        target.getPosition().getLatitude(),
                        target.getPosition().getLongitude()))
                .orElse(0.0);
    }

    static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_RADIUS_METERS * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
