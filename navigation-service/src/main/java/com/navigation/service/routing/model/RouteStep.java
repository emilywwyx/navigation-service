package com.navigation.service.routing.model;

import com.navigation.proto.GeoPoint;
import com.navigation.proto.RoadType;

import java.util.List;

/**
 * A single road segment in a computed route.
 *
 * @param edgeId         the {@link com.navigation.proto.NavigationEdge} ID
 * @param fromNodeId     start node of this segment
 * @param toNodeId       end node of this segment
 * @param roadName       human-readable road name (may be empty)
 * @param roadType       road classification
 * @param distanceMeters length of this segment in meters
 * @param maxSpeedKmh    speed limit in km/h (0 means unspecified)
 * @param shape          full geometry of the segment, including both endpoints
 */
public record RouteStep(
        long           edgeId,
        long           fromNodeId,
        long           toNodeId,
        String         roadName,
        RoadType       roadType,
        double         distanceMeters,
        int            maxSpeedKmh,
        List<GeoPoint> shape
) {}
