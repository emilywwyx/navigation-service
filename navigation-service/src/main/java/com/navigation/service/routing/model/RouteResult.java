package com.navigation.service.routing.model;

import java.util.List;

/**
 * The result of a routing computation.
 *
 * @param found                  whether a path exists between source and target
 * @param sourceNodeId           the graph node snapped from the origin coordinate
 * @param targetNodeId           the graph node snapped from the destination coordinate
 * @param totalDistanceMeters    cumulative length of the route in meters
 * @param estimatedDurationSecs  rough travel-time estimate in seconds (based on road speed limits)
 * @param steps                  ordered list of road segments from source to target;
 *                               empty when {@code found} is {@code false}
 */
public record RouteResult(
        boolean        found,
        long           sourceNodeId,
        long           targetNodeId,
        double         totalDistanceMeters,
        long           estimatedDurationSecs,
        List<RouteStep> steps
) {
    /** Convenience factory for a "no path found" result. */
    public static RouteResult notFound(long sourceNodeId, long targetNodeId) {
        return new RouteResult(false, sourceNodeId, targetNodeId, 0.0, 0L, List.of());
    }
}
