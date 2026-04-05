package com.navigation.service.service;

import com.navigation.proto.NavigationGraph;
import com.navigation.core.osm.OsmElement;
import com.navigation.core.osm.OsmGraphBuilder;
import com.navigation.core.osm.OsmParser;
import com.navigation.core.osm.OsmXmlParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Single-responsibility service: converts a raw OSM XML file into a
 * {@link NavigationGraph} protobuf message.
 *
 * <p>Persistence is intentionally out of scope here – callers are responsible
 * for storing the returned graph via
 * {@link com.navigation.service.storage.GraphStore}.
 */
@Service
public class OsmDataProcessor {

    private static final Logger log = LoggerFactory.getLogger(OsmDataProcessor.class);

    private final OsmXmlParser   xmlParser;
    private final OsmGraphBuilder graphBuilder;

    public OsmDataProcessor(OsmXmlParser xmlParser,
                            OsmGraphBuilder graphBuilder) {
        this.xmlParser    = xmlParser;
        this.graphBuilder = graphBuilder;
    }

    /**
     * Parse an OSM XML file and build a {@link NavigationGraph}.
     *
     * @param osmFilePath path to the {@code .osm} file
     * @param regionName  label embedded in the graph metadata
     * @return the constructed navigation graph (not persisted)
     * @throws IOException if the file cannot be read
     */
    public NavigationGraph process(Path osmFilePath, String regionName) throws IOException {
        log.info("Processing OSM file: {}", osmFilePath);

        OsmParser parser = xmlParser;

        List<OsmElement> elements;
        try (InputStream is = Files.newInputStream(osmFilePath)) {
            elements = parser.parse(is);
        }

        log.info("Parsed {} OSM elements from {}", elements.size(), osmFilePath.getFileName());

        NavigationGraph graph = graphBuilder.build(elements, regionName);

        log.info("Built navigation graph for '{}': {} nodes, {} edges",
                regionName, graph.getNodesCount(), graph.getEdgesCount());

        return graph;
    }
}
