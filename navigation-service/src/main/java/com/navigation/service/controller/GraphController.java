package com.navigation.service.controller;

import com.navigation.service.model.GraphSummary;
import com.navigation.service.service.GraphService;
import com.navigation.service.service.RouteService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

/**
 * REST API for managing navigation graph lifecycle.
 *
 * <pre>
 * POST   /api/v1/graphs/ingest?filePath=…&regionName=…  – process an OSM file
 * GET    /api/v1/graphs                                  – list available regions
 * GET    /api/v1/graphs/{regionName}                     – get graph summary
 * DELETE /api/v1/graphs/{regionName}                     – delete a stored graph
 * </pre>
 */
@RestController
@RequestMapping("/api/v1/graphs")
@Validated
public class GraphController {

    private final GraphService graphService;
    private final RouteService routeService;

    public GraphController(GraphService graphService, RouteService routeService) {
        this.graphService = graphService;
        this.routeService = routeService;
    }

    /**
     * Trigger ingestion of an OSM file accessible on the server's file system.
     * After ingestion the routing cache for the region is automatically warmed.
     *
     * @param filePath   absolute path to the {@code .osm} or {@code .osm.pbf} file
     * @param regionName identifier used to store and retrieve the resulting graph
     */
    @PostMapping("/ingest")
    public ResponseEntity<GraphSummary> ingest(
            @RequestParam @NotBlank String filePath,
            @RequestParam @NotBlank String regionName) throws IOException {

        GraphSummary summary = graphService.ingestOsmFile(Path.of(filePath), regionName);
        routeService.warmCache(regionName);
        return ResponseEntity.ok(summary);
    }

    /**
     * Return the names of all regions that have a stored navigation graph.
     */
    @GetMapping
    public ResponseEntity<Set<String>> listRegions() {
        return ResponseEntity.ok(graphService.listRegions());
    }

    /**
     * Return the summary metadata for a stored graph.
     *
     * @param regionName the region identifier
     */
    @GetMapping("/{regionName}")
    public ResponseEntity<GraphSummary> getSummary(
            @PathVariable @NotBlank String regionName) {

        return graphService.getSummary(regionName)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Delete the stored graph for a region and evict its routing cache.
     *
     * @param regionName the region identifier
     */
    @DeleteMapping("/{regionName}")
    public ResponseEntity<Void> deleteGraph(
            @PathVariable @NotBlank String regionName) {

        graphService.deleteGraph(regionName);
        routeService.evictCache(regionName);
        return ResponseEntity.noContent().build();
    }
}
