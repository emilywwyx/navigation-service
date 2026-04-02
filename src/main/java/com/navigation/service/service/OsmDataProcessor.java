package com.navigation.service.service;

import com.navigation.service.config.AppConfig;
import com.navigation.service.proto.NavigationGraph;
import com.navigation.service.service.osm.OsmElement;
import com.navigation.service.service.osm.OsmGraphBuilder;
import com.navigation.service.service.osm.OsmParser;
import com.navigation.service.service.osm.OsmPbfParser;
import com.navigation.service.service.osm.OsmXmlParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Orchestrates the end-to-end conversion of an OSM source file into a
 * serialised {@link NavigationGraph} protobuf file.
 *
 * <p>Typical usage:
 * <pre>{@code
 *   NavigationGraph graph = processor.process(Path.of("city.osm.pbf"), "Berlin");
 * }</pre>
 */
@Service
public class OsmDataProcessor {

    private static final Logger log = LoggerFactory.getLogger(OsmDataProcessor.class);

    private final OsmXmlParser xmlParser;
    private final OsmPbfParser pbfParser;
    private final OsmGraphBuilder graphBuilder;
    private final AppConfig appConfig;

    public OsmDataProcessor(OsmXmlParser xmlParser,
                            OsmPbfParser pbfParser,
                            OsmGraphBuilder graphBuilder,
                            AppConfig appConfig) {
        this.xmlParser    = xmlParser;
        this.pbfParser    = pbfParser;
        this.graphBuilder = graphBuilder;
        this.appConfig    = appConfig;
    }

    /**
     * Parse an OSM file and convert it into a {@link NavigationGraph}.
     *
     * @param osmFilePath path to the {@code .osm} or {@code .osm.pbf} file
     * @param regionName  label embedded in the graph metadata
     * @return constructed navigation graph (not yet persisted)
     * @throws IOException if the file cannot be read
     */
    public NavigationGraph process(Path osmFilePath, String regionName) throws IOException {
        log.info("Processing OSM file: {}", osmFilePath);

        OsmParser parser = selectParser(osmFilePath);

        List<OsmElement> elements;
        try (InputStream is = Files.newInputStream(osmFilePath)) {
            elements = parser.parse(is);
        }

        log.info("Parsed {} OSM elements from {}", elements.size(), osmFilePath.getFileName());

        NavigationGraph graph = graphBuilder.build(elements, regionName);

        log.info("Built navigation graph: {} nodes, {} edges",
                graph.getNodesCount(), graph.getEdgesCount());

        return graph;
    }

    /**
     * Persist a {@link NavigationGraph} to the configured output directory as a
     * binary protobuf file named {@code <regionName>.pb}.
     *
     * @param graph      the graph to serialise
     * @param regionName used to derive the output file name
     * @throws IOException if the file cannot be written
     */
    public Path persist(NavigationGraph graph, String regionName) throws IOException {
        Path outputDir = Path.of(appConfig.getGraph().getOutputPath());
        Files.createDirectories(outputDir);

        Path outputFile = outputDir.resolve(regionName + ".pb");
        Files.write(outputFile, graph.toByteArray());

        log.info("Persisted navigation graph to {}", outputFile);
        return outputFile;
    }

    /**
     * Load a previously persisted {@link NavigationGraph} from disk.
     *
     * @param regionName name used when the graph was originally persisted
     * @return the deserialised graph
     * @throws IOException if the file cannot be read or parsed
     */
    public NavigationGraph load(String regionName) throws IOException {
        Path file = Path.of(appConfig.getGraph().getOutputPath(), regionName + ".pb");
        byte[] bytes = Files.readAllBytes(file);
        return NavigationGraph.parseFrom(bytes);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private OsmParser selectParser(Path path) {
        String fileName = path.getFileName().toString().toLowerCase();
        if (fileName.endsWith(".pbf")) {
            return pbfParser;
        }
        return xmlParser;
    }
}
