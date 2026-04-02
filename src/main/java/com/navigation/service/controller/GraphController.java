package com.navigation.service.controller;

import com.navigation.service.model.GraphSummary;
import com.navigation.service.service.GraphService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Path;

/**
 * REST API for managing navigation graph lifecycle.
 *
 * <pre>
 * POST /api/v1/graphs/ingest?filePath=…&regionName=…  – process an OSM file
 * GET  /api/v1/graphs/{regionName}                    – get graph summary
 * </pre>
 */
@RestController
@RequestMapping("/api/v1/graphs")
@Validated
public class GraphController {

    private final GraphService graphService;

    public GraphController(GraphService graphService) {
        this.graphService = graphService;
    }

    /**
     * Trigger ingestion of an OSM file that is accessible on the server's file system.
     *
     * @param filePath   absolute path to the {@code .osm} or {@code .osm.pbf} file
     * @param regionName identifier used to store and retrieve the resulting graph
     */
    @PostMapping("/ingest")
    public ResponseEntity<GraphSummary> ingest(
            @RequestParam @NotBlank String filePath,
            @RequestParam @NotBlank String regionName) throws IOException {

        GraphSummary summary = graphService.ingestOsmFile(Path.of(filePath), regionName);
        return ResponseEntity.ok(summary);
    }

    /**
     * Return the summary metadata for a previously ingested graph.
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
}
