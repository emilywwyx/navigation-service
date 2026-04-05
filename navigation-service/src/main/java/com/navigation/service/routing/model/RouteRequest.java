package com.navigation.service.routing.model;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;

/**
 * Describes a point-to-point routing request.
 *
 * @param regionName  the region whose navigation graph should be used
 * @param fromLat     origin latitude in decimal degrees (−90 to +90)
 * @param fromLon     origin longitude in decimal degrees (−180 to +180)
 * @param toLat       destination latitude in decimal degrees
 * @param toLon       destination longitude in decimal degrees
 * @param algorithm   which routing algorithm to use (defaults to A_STAR)
 */
public record RouteRequest(
        @NotBlank
        String regionName,

        @DecimalMin("-90.0") @DecimalMax("90.0")
        double fromLat,
        @DecimalMin("-180.0") @DecimalMax("180.0")
        double fromLon,

        @DecimalMin("-90.0") @DecimalMax("90.0")
        double toLat,
        @DecimalMin("-180.0") @DecimalMax("180.0")
        double toLon,

        Algorithm algorithm
) {
    public RouteRequest {
        if (algorithm == null) algorithm = Algorithm.A_STAR;
    }

    public enum Algorithm {
        DIJKSTRA,
        A_STAR
    }
}
