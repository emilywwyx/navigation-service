package com.navigation.service.service;

import com.navigation.service.model.GraphSummary;
import com.navigation.proto.NavigationGraph;
import com.navigation.service.storage.GraphStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;

/**
 * Application service for managing the lifecycle of {@link NavigationGraph}s.
 *
 * <p>Responsibilities:
 * <ol>
 *   <li>Orchestrate OSM → NavigationGraph conversion via {@link OsmDataProcessor}.</li>
 *   <li>Delegate persistence to {@link GraphStore} (LMDB in production,
 *       in-memory during development).</li>
 *   <li>Expose lightweight {@link GraphSummary} metadata to the REST layer.</li>
 * </ol>
 *
 * <p>Routing queries are handled by {@link RouteService}, which manages its own
 * in-memory adjacency-list cache independently of this service.
 */
@Service
public class GraphService {

    private static final Logger log = LoggerFactory.getLogger(GraphService.class);

    private final OsmDataProcessor osmDataProcessor;
    private final GraphStore       graphStore;

    public GraphService(OsmDataProcessor osmDataProcessor, GraphStore graphStore) {
        this.osmDataProcessor = osmDataProcessor;
        this.graphStore       = graphStore;
    }

    /**
     * Parse an OSM file, build a {@link NavigationGraph}, and persist it.
     *
     * @param osmFilePath path to the {@code .osm} or {@code .osm.pbf} file
     * @param regionName  identifier used to store and retrieve the graph
     * @return summary of the ingested graph
     * @throws IOException if the OSM file cannot be read
     */
    public GraphSummary ingestOsmFile(Path osmFilePath, String regionName) throws IOException {
        NavigationGraph graph = osmDataProcessor.process(osmFilePath, regionName);
        graphStore.save(regionName, graph);
        log.info("Graph for region '{}' ingested and persisted ({} nodes, {} edges)",
                regionName, graph.getNodesCount(), graph.getEdgesCount());
        return toSummary(graph);
    }

    /**
     * Retrieve a stored graph.
     *
     * @param regionName region identifier
     * @return the graph, or empty if no graph is stored for this region
     */
    public Optional<NavigationGraph> getGraph(String regionName) {
        return graphStore.load(regionName);
    }

    /**
     * Return a lightweight summary for a stored graph.
     *
     * @param regionName region identifier
     * @return the summary, or empty if no graph is stored for this region
     */
    public Optional<GraphSummary> getSummary(String regionName) {
        return graphStore.load(regionName).map(this::toSummary);
    }

    /**
     * Return the names of all regions currently held in the store.
     */
    public Set<String> listRegions() {
        return graphStore.listRegions();
    }

    /**
     * Delete the stored graph for a region.
     *
     * @param regionName region identifier
     */
    public void deleteGraph(String regionName) {
        graphStore.delete(regionName);
        log.info("Graph for region '{}' deleted", regionName);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private GraphSummary toSummary(NavigationGraph graph) {
        return new GraphSummary(
                graph.getRegionName(),
                graph.getNodesCount(),
                graph.getEdgesCount(),
                graph.getCreatedAtEpoch(),
                graph.getOsmVersion()
        );
    }
}
