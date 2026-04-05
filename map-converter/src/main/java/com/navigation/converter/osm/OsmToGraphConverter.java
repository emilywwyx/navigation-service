package com.navigation.converter.osm;

import com.navigation.core.osm.OsmElement;
import com.navigation.core.osm.OsmGraphBuilder;
import com.navigation.core.osm.OsmParseException;
import com.navigation.core.osm.OsmParser;
import com.navigation.core.osm.OsmXmlParser;
import com.navigation.proto.NavigationGraph;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Converts a raw OSM XML file ({@code .osm}) into a {@link NavigationGraph}
 * protobuf message using {@code navigation-core}.
 */
@Component
public class OsmToGraphConverter {

    private static final Logger log = LoggerFactory.getLogger(OsmToGraphConverter.class);

    private final OsmXmlParser   xmlParser    = new OsmXmlParser();
    private final OsmGraphBuilder graphBuilder = new OsmGraphBuilder();

    /**
     * Convert the OSM file at {@code osmFilePath} into a {@link NavigationGraph}.
     *
     * @param osmFilePath absolute path to the input file inside the container
     * @param regionName  label embedded in the graph metadata
     * @return the constructed navigation graph (not yet uploaded)
     * @throws OsmConversionException if the file cannot be read or parsed
     */
    public NavigationGraph convert(Path osmFilePath, String regionName) {
        validateInputFile(osmFilePath);

        log.info("Starting OSM conversion: file={} region={}", osmFilePath, regionName);
        long startMs = System.currentTimeMillis();

        OsmParser parser = xmlParser;

        List<OsmElement> elements;
        try (InputStream is = Files.newInputStream(osmFilePath)) {
            elements = parser.parse(is);
        } catch (IOException e) {
            throw new OsmConversionException("Failed to read OSM file: " + osmFilePath, e);
        } catch (OsmParseException e) {
            throw new OsmConversionException("Failed to parse OSM file: " + osmFilePath, e);
        }

        log.info("Parsed {} OSM elements", elements.size());

        NavigationGraph graph = graphBuilder.build(elements, regionName);

        long elapsedMs = System.currentTimeMillis() - startMs;
        log.info("Conversion complete in {} ms: {} nodes, {} edges",
                elapsedMs, graph.getNodesCount(), graph.getEdgesCount());

        return graph;
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private void validateInputFile(Path path) {
        if (!Files.exists(path)) {
            throw new OsmConversionException("OSM input file not found: " + path);
        }
        if (!Files.isReadable(path)) {
            throw new OsmConversionException("OSM input file is not readable: " + path);
        }
        String name = path.getFileName().toString().toLowerCase();
        if (!name.endsWith(".osm")) {
            throw new OsmConversionException(
                    "Unrecognised OSM file extension: " + name + " (expected .osm)");
        }
    }
}
