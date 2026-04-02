package com.navigation.service.service;

import com.navigation.service.model.GraphSummary;
import com.navigation.service.proto.NavigationGraph;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory registry of loaded {@link NavigationGraph}s.
 *
 * <p>Graphs are keyed by region name. Once loaded they are cached so repeated
 * routing queries do not re-read from disk.
 */
@Service
public class GraphService {

    private static final Logger log = LoggerFactory.getLogger(GraphService.class);

    private final OsmDataProcessor osmDataProcessor;

    /** Cache: region name → loaded graph */
    private final Map<String, NavigationGraph> cache = new ConcurrentHashMap<>();

    public GraphService(OsmDataProcessor osmDataProcessor) {
        this.osmDataProcessor = osmDataProcessor;
    }

    /**
     * Process an OSM file and register the resulting graph under {@code regionName}.
     *
     * @param osmFilePath path to the source OSM file
     * @param regionName  region identifier
     * @return summary of the built graph
     * @throws IOException if processing or persistence fails
     */
    public GraphSummary ingestOsmFile(Path osmFilePath, String regionName) throws IOException {
        NavigationGraph graph = osmDataProcessor.process(osmFilePath, regionName);
        osmDataProcessor.persist(graph, regionName);
        cache.put(regionName, graph);
        log.info("Graph ingested and cached for region '{}'", regionName);
        return toSummary(graph);
    }

    /**
     * Retrieve a cached graph, loading from disk if necessary.
     *
     * @param regionName region identifier
     * @return the graph, or empty if not found
     */
    public Optional<NavigationGraph> getGraph(String regionName) {
        if (cache.containsKey(regionName)) {
            return Optional.of(cache.get(regionName));
        }
        try {
            NavigationGraph graph = osmDataProcessor.load(regionName);
            cache.put(regionName, graph);
            return Optional.of(graph);
        } catch (IOException e) {
            log.debug("Graph not found on disk for region '{}'", regionName);
            return Optional.empty();
        }
    }

    /**
     * Return a lightweight summary for a cached/persisted graph without loading the
     * full graph into memory if it is not already cached.
     */
    public Optional<GraphSummary> getSummary(String regionName) {
        return getGraph(regionName).map(this::toSummary);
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
