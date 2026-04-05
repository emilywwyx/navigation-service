package com.navigation.service.service;

import com.navigation.proto.NavigationGraph;
import com.navigation.proto.NavigationNode;
import com.navigation.service.routing.AStarRouter;
import com.navigation.service.routing.DijkstraRouter;
import com.navigation.service.routing.InMemoryGraph;
import com.navigation.service.routing.RoutingAlgorithm;
import com.navigation.service.routing.model.RouteRequest;
import com.navigation.service.routing.model.RouteResult;
import com.navigation.service.storage.GraphStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orchestrates routing requests: loads the appropriate graph, snaps
 * origin/destination coordinates to graph nodes, and delegates to a
 * {@link RoutingAlgorithm} implementation.
 *
 * <p>{@link InMemoryGraph} instances are built lazily from the raw
 * {@link NavigationGraph} protobuf and then cached for the process lifetime –
 * rebuilding them on every request would be prohibitively expensive.
 */
@Service
public class RouteService {

    private static final Logger log = LoggerFactory.getLogger(RouteService.class);

    private final GraphStore     graphStore;
    private final DijkstraRouter dijkstraRouter;
    private final AStarRouter    aStarRouter;

    /** Cache: region name → optimised in-memory routing graph */
    private final Map<String, InMemoryGraph> routingGraphCache = new ConcurrentHashMap<>();

    public RouteService(GraphStore graphStore,
                        DijkstraRouter dijkstraRouter,
                        AStarRouter aStarRouter) {
        this.graphStore     = graphStore;
        this.dijkstraRouter = dijkstraRouter;
        this.aStarRouter    = aStarRouter;
    }

    /**
     * Compute a route according to the given {@link RouteRequest}.
     *
     * @param request the routing request
     * @return the computed route, or a "not found" result if no path exists
     * @throws RegionNotFoundException if no graph is available for the requested region
     */
    public RouteResult route(RouteRequest request) {
        InMemoryGraph graph = getOrBuildGraph(request.regionName());

        // Snap origin and destination coordinates to the nearest graph nodes
        NavigationNode source = graph.nearestNode(request.fromLat(), request.fromLon())
                .orElseThrow(() -> new IllegalStateException(
                        "Graph for region '" + request.regionName() + "' has no nodes"));

        NavigationNode target = graph.nearestNode(request.toLat(), request.toLon())
                .orElseThrow(() -> new IllegalStateException(
                        "Graph for region '" + request.regionName() + "' has no nodes"));

        log.debug("Routing in '{}': node {} → node {} (algorithm: {})",
                request.regionName(), source.getId(), target.getId(), request.algorithm());

        RoutingAlgorithm algorithm = selectAlgorithm(request.algorithm());
        RouteResult result = algorithm.findRoute(graph, source.getId(), target.getId());

        log.debug("Route {}: {} steps, {:.0f} m",
                result.found() ? "found" : "not found",
                result.steps().size(),
                result.totalDistanceMeters());

        return result;
    }

    /**
     * Pre-warm the routing graph cache for a region.
     * Useful to call immediately after {@link GraphService#ingestOsmFile}.
     *
     * @param regionName region to load into the routing cache
     */
    public void warmCache(String regionName) {
        getOrBuildGraph(regionName);
        log.info("Routing graph warmed for region '{}'", regionName);
    }

    /**
     * Evict the cached routing graph for a region (e.g. after the graph is updated).
     *
     * @param regionName region to evict
     */
    public void evictCache(String regionName) {
        routingGraphCache.remove(regionName);
        log.info("Routing graph cache evicted for region '{}'", regionName);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private InMemoryGraph getOrBuildGraph(String regionName) {
        return routingGraphCache.computeIfAbsent(regionName, name -> {
            NavigationGraph proto = graphStore.load(name)
                    .orElseThrow(() -> new RegionNotFoundException(
                            "No navigation graph found for region: " + name));
            log.info("Building in-memory routing graph for region '{}'", name);
            return InMemoryGraph.from(proto);
        });
    }

    private RoutingAlgorithm selectAlgorithm(RouteRequest.Algorithm algorithm) {
        if (algorithm == null || algorithm == RouteRequest.Algorithm.A_STAR) {
            return aStarRouter;
        }
        return dijkstraRouter;
    }

    // ── Exception types ───────────────────────────────────────────────────────

    public static class RegionNotFoundException extends RuntimeException {
        public RegionNotFoundException(String message) {
            super(message);
        }
    }
}
