package com.navigation.core.export;

import com.navigation.core.osm.OsmGraphBuilder;
import com.navigation.core.osm.OsmParser;
import com.navigation.core.osm.OsmXmlParser;
import com.navigation.core.osm.OsmElement;
import com.navigation.proto.GeoPoint;
import com.navigation.proto.NavigationEdge;
import com.navigation.proto.NavigationGraph;
import com.navigation.proto.NavigationNode;
import com.navigation.proto.RoadType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Converts a {@link NavigationGraph} protobuf into a GeoJSON
 * {@code FeatureCollection} for visualisation in tools like
 * <a href="https://geojson.io">geojson.io</a>, QGIS, or Mapbox.
 *
 * <h2>Output structure</h2>
 * <ul>
 *   <li><b>LineString features</b> – one per directed {@link NavigationEdge}.
 *       Coordinates include the full geometry (from-node → shape points → to-node).</li>
 *   <li><b>Point features</b> – one per {@link NavigationNode} that is a junction
 *       (i.e. connects ≥ 3 edges).  All non-junction nodes are omitted to keep
 *       the file small.</li>
 * </ul>
 *
 * <h2>Running as a standalone tool</h2>
 * <pre>{@code
 * # From the repo root:
 * ./scripts/export-geojson.sh /path/to/map.osm output.geojson
 * }</pre>
 */
public class GraphToGeoJson {

    private static final Logger log = LoggerFactory.getLogger(GraphToGeoJson.class);

    // ── Main entry point ──────────────────────────────────────────────────────

    /**
     * CLI entry point:  {@code GraphToGeoJson <input.osm> <output.geojson>}
     */
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: GraphToGeoJson <input.osm> <output.geojson>");
            System.exit(1);
        }

        Path inputPath  = Path.of(args[0]);
        Path outputPath = Path.of(args[1]);

        log.info("Reading OSM file: {}", inputPath);
        OsmParser parser = new OsmXmlParser();
        List<OsmElement> elements;
        try (FileInputStream fis = new FileInputStream(inputPath.toFile())) {
            elements = parser.parse(fis);
        }

        log.info("Building navigation graph…");
        OsmGraphBuilder builder = new OsmGraphBuilder();
        NavigationGraph graph = builder.build(elements, inputPath.getFileName().toString());

        log.info("Exporting to GeoJSON: {}", outputPath);
        GraphToGeoJson exporter = new GraphToGeoJson();
        String geojson = exporter.toGeoJson(graph);
        Files.writeString(outputPath, geojson, StandardCharsets.UTF_8);

        log.info("Done. Output written to {}", outputPath);
        log.info("  Nodes (junctions) : {}", graph.getNodesList().stream().filter(NavigationNode::getJunction).count());
        log.info("  Edges             : {}", graph.getEdgesCount());
    }

    // ── Conversion API ────────────────────────────────────────────────────────

    /**
     * Convert a {@link NavigationGraph} to a GeoJSON string.
     * Produces a {@code FeatureCollection} with:
     * <ul>
     *   <li>LineString for every edge (full geometry including shape points)</li>
     *   <li>Point for every junction node</li>
     * </ul>
     */
    public String toGeoJson(NavigationGraph graph) {
        // Deduplicate edges: keep only one per (fromId, toId, name) pair when
        // building visualisation output.  For routing we keep both directions,
        // but rendering both makes the map visually cluttered.
        // We collect a "canonical" set keyed by min(from,to) → max(from,to).
        record EdgeKey(long a, long b) {}
        Map<EdgeKey, NavigationEdge> deduped = graph.getEdgesList().stream()
                .collect(Collectors.toMap(
                        e -> new EdgeKey(
                                Math.min(e.getFromNodeId(), e.getToNodeId()),
                                Math.max(e.getFromNodeId(), e.getToNodeId())),
                        e -> e,
                        (existing, replacement) -> existing // keep first
                ));

        // Build a node-id → position lookup for coordinate resolution
        Map<Long, GeoPoint> nodePositions = graph.getNodesList().stream()
                .collect(Collectors.toMap(NavigationNode::getId, NavigationNode::getPosition));

        StringWriter sw = new StringWriter(1024 * 1024);
        PrintWriter w  = new PrintWriter(sw);

        w.println("{");
        w.println("  \"type\": \"FeatureCollection\",");

        // Embed graph metadata as a top-level property (non-standard but widely
        // supported by GeoJSON viewers like geojson.io)
        w.printf("  \"metadata\": { \"region\": %s, \"nodes\": %d, \"edges\": %d },%n",
                jsonString(graph.getRegionName()),
                graph.getNodesCount(),
                graph.getEdgesCount());

        w.println("  \"features\": [");

        boolean firstFeature = true;

        // ── Edge LineStrings ───────────────────────────────────────────────────
        for (NavigationEdge edge : deduped.values()) {
            GeoPoint from = nodePositions.get(edge.getFromNodeId());
            GeoPoint to   = nodePositions.get(edge.getToNodeId());
            if (from == null || to == null) continue;

            if (!firstFeature) w.println(",");
            firstFeature = false;

            w.println("    {");
            w.println("      \"type\": \"Feature\",");
            w.println("      \"geometry\": {");
            w.println("        \"type\": \"LineString\",");
            w.print("        \"coordinates\": [");

            // from-node
            w.printf("[%.7f,%.7f]", from.getLongitude(), from.getLatitude());

            // intermediate shape points
            for (GeoPoint pt : edge.getShapeList()) {
                w.printf(",[%.7f,%.7f]", pt.getLongitude(), pt.getLatitude());
            }

            // to-node
            w.printf(",[%.7f,%.7f]", to.getLongitude(), to.getLatitude());

            w.println("]");
            w.println("      },");
            w.println("      \"properties\": {");
            w.printf( "        \"id\": %d,%n", edge.getId());
            w.printf( "        \"name\": %s,%n", jsonString(edge.getName()));
            w.printf( "        \"road_type\": %s,%n", jsonString(roadTypeLabel(edge.getRoadType())));
            w.printf( "        \"distance_m\": %.1f,%n", edge.getDistanceMeters());
            w.printf( "        \"max_speed_kmh\": %d%n", edge.getMaxSpeedKmh());
            w.println("      }");
            w.print("    }");
        }

        // ── Junction point markers ─────────────────────────────────────────────
        for (NavigationNode node : graph.getNodesList()) {
            if (!node.getJunction()) continue; // skip non-junctions to keep file small

            if (!firstFeature) w.println(",");
            firstFeature = false;

            w.println("    {");
            w.println("      \"type\": \"Feature\",");
            w.println("      \"geometry\": {");
            w.println("        \"type\": \"Point\",");
            w.printf( "        \"coordinates\": [%.7f,%.7f]%n",
                    node.getPosition().getLongitude(),
                    node.getPosition().getLatitude());
            w.println("      },");
            w.println("      \"properties\": {");
            w.printf( "        \"id\": %d,%n", node.getId());
            w.printf( "        \"junction\": true%n");
            w.println("      }");
            w.print("    }");
        }

        w.println();
        w.println("  ]");
        w.println("}");
        w.flush();
        return sw.toString();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Escape a string for embedding in JSON (handles quotes and backslashes). */
    private static String jsonString(String s) {
        if (s == null || s.isEmpty()) return "\"\"";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    /** Human-readable label for road type (strips the "ROAD_TYPE_" prefix). */
    private static String roadTypeLabel(RoadType type) {
        String name = type.name(); // e.g. "ROAD_TYPE_PRIMARY"
        return name.startsWith("ROAD_TYPE_") ? name.substring("ROAD_TYPE_".length()).toLowerCase() : name.toLowerCase();
    }
}
