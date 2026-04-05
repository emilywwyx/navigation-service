package com.navigation.service.controller;

import com.navigation.service.routing.model.RouteRequest;
import com.navigation.service.routing.model.RouteResult;
import com.navigation.service.service.RouteService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API for point-to-point routing.
 *
 * <pre>
 * POST /api/v1/routes  – compute a route between two geographic coordinates
 * </pre>
 *
 * <p>Example request body:
 * <pre>{@code
 * {
 *   "regionName": "lower-manhattan",
 *   "fromLat": 40.7128,
 *   "fromLon": -74.0060,
 *   "toLat":   40.7589,
 *   "toLon":   -73.9851,
 *   "algorithm": "A_STAR"
 * }
 * }</pre>
 */
@RestController
@RequestMapping("/api/v1/routes")
public class RouteController {

    private final RouteService routeService;

    public RouteController(RouteService routeService) {
        this.routeService = routeService;
    }

    /**
     * Compute a shortest-path route between two geographic coordinates.
     *
     * @param request routing parameters (validated)
     * @return the computed route, including geometry and estimated travel time
     */
    @PostMapping
    public ResponseEntity<RouteResult> route(@Valid @RequestBody RouteRequest request) {
        RouteResult result = routeService.route(request);
        return ResponseEntity.ok(result);
    }
}
