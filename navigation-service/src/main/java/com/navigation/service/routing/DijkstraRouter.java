package com.navigation.service.routing;

import com.navigation.proto.GeoPoint;
import com.navigation.proto.NavigationEdge;
import com.navigation.proto.NavigationNode;
import com.navigation.service.routing.model.RouteResult;
import com.navigation.service.routing.model.RouteStep;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Classic Dijkstra shortest-path algorithm.
 *
 * <p>Edge weight: {@link NavigationEdge#getDistanceMeters()} (geographic distance).
 *
 * <p>Time complexity: O((N + E) log N) with a binary heap priority queue.
 *
 * <p>When performance is critical on large graphs, prefer {@link AStarRouter},
 * which uses a geographic heuristic to reduce the number of nodes explored.
 */
@Component
public class DijkstraRouter implements RoutingAlgorithm {

    @Override
    public RouteResult findRoute(InMemoryGraph graph, long sourceNodeId, long targetNodeId) {
        // ── Step 1: initialise distance and predecessor maps ───────────────────
        // dist[v]  = best known distance from source to v  (∞ initially)
        // pred[v]  = (predecessor node id, edge used to reach v)
        Map<Long, Double>              dist = new HashMap<>();
        Map<Long, long[]>              pred = new HashMap<>(); // [prevNodeId, edgeId]
        dist.put(sourceNodeId, 0.0);

        // ── Step 2: min-heap priority queue keyed on tentative distance ────────
        // Entry: [distanceFromSource, nodeId]
        PriorityQueue<double[]> queue = new PriorityQueue<>(
                (a, b) -> Double.compare(a[0], b[0]));
        queue.offer(new double[]{0.0, sourceNodeId});

        // ── Step 3: main relaxation loop ───────────────────────────────────────
        while (!queue.isEmpty()) {
            double[] entry  = queue.poll();
            double   d      = entry[0];
            long     nodeId = (long) entry[1];

            // Stale entry – a shorter path was already found
            if (d > dist.getOrDefault(nodeId, Double.MAX_VALUE)) {
                continue;
            }

            // Target reached – stop early
            if (nodeId == targetNodeId) {
                break;
            }

            // TODO: relax outgoing edges
            //   for (NavigationEdge edge : graph.outgoingEdges(nodeId)) {
            //       long   neighbor    = edge.getToNodeId();
            //       double tentative   = d + edge.getDistanceMeters();
            //       if (tentative < dist.getOrDefault(neighbor, Double.MAX_VALUE)) {
            //           dist.put(neighbor, tentative);
            //           pred.put(neighbor, new long[]{nodeId, edge.getId()});
            //           queue.offer(new double[]{tentative, neighbor});
            //       }
            //   }
        }

        // ── Step 4: check reachability ─────────────────────────────────────────
        if (!dist.containsKey(targetNodeId)) {
            return RouteResult.notFound(sourceNodeId, targetNodeId);
        }

        // ── Step 5: reconstruct path from predecessor map ──────────────────────
        // TODO: walk pred[] back from targetNodeId to sourceNodeId,
        //       collect RouteStep objects, reverse the list, compute totals.
        List<RouteStep> steps = reconstructPath(graph, pred, sourceNodeId, targetNodeId);

        double totalDist = dist.get(targetNodeId);
        long   estSecs   = estimateDuration(steps);

        return new RouteResult(true, sourceNodeId, targetNodeId, totalDist, estSecs, steps);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private List<RouteStep> reconstructPath(InMemoryGraph graph,
                                            Map<Long, long[]> pred,
                                            long sourceNodeId,
                                            long targetNodeId) {
        // TODO: implement path reconstruction
        //   List<RouteStep> steps = new ArrayList<>();
        //   long cur = targetNodeId;
        //   while (cur != sourceNodeId) {
        //       long[] p      = pred.get(cur);
        //       long   prevId = p[0];
        //       long   edgeId = p[1];
        //       NavigationEdge edge = findEdge(graph, prevId, edgeId);
        //       steps.add(toRouteStep(edge));
        //       cur = prevId;
        //   }
        //   Collections.reverse(steps);
        //   return steps;
        return List.of();
    }

    /**
     * Build the full geometry for a step: [fromNode position] + shape + [toNode position].
     */
    static List<GeoPoint> buildStepShape(InMemoryGraph graph, NavigationEdge edge) {
        List<GeoPoint> shape = new ArrayList<>();
        graph.findNode(edge.getFromNodeId())
                .ifPresent(n -> shape.add(n.getPosition()));
        shape.addAll(edge.getShapeList());
        graph.findNode(edge.getToNodeId())
                .ifPresent(n -> shape.add(n.getPosition()));
        return Collections.unmodifiableList(shape);
    }

    /**
     * Rough travel-time estimate: sum of (distance / assumed speed) for each step.
     * Speed is derived from the road type's typical limit.
     */
    static long estimateDuration(List<RouteStep> steps) {
        double totalSeconds = 0;
        for (RouteStep step : steps) {
            double speedMs = typicalSpeedMs(step.maxSpeedKmh());
            totalSeconds += step.distanceMeters() / speedMs;
        }
        return Math.round(totalSeconds);
    }

    private static double typicalSpeedMs(int maxSpeedKmh) {
        // Fall back to a conservative 30 km/h if no speed limit is known
        int kmh = maxSpeedKmh > 0 ? maxSpeedKmh : 30;
        return kmh / 3.6;
    }
}
