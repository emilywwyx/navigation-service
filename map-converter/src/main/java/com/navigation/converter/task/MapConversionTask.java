package com.navigation.converter.task;

import com.navigation.converter.config.ConverterConfig;
import com.navigation.converter.osm.OsmConversionException;
import com.navigation.converter.osm.OsmToGraphConverter;
import com.navigation.proto.NavigationGraph;
import com.navigation.converter.s3.S3Uploader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * Orchestrates the full map conversion pipeline for a single OSM region:
 *
 * <pre>
 *   1. Validate input  →  OSM file exists and is readable
 *   2. Convert         →  OSM file → NavigationGraph (protobuf)
 *   3. Serialise       →  NavigationGraph → raw bytes
 *   4. Upload          →  bytes → s3://{bucket}/{prefix}{region}/{version}.pb
 * </pre>
 *
 * <p>This class is deliberately kept thin – each step is delegated to a
 * focused collaborator so that the pipeline remains easy to test and extend.
 *
 * <p><b>Kubernetes Job behaviour:</b>
 * <ul>
 *   <li>Success → task completes normally, Spring exits with code {@code 0}.</li>
 *   <li>Failure → an unchecked exception propagates to
 *       {@link com.navigation.converter.MapConverterApplication}, which logs
 *       the error and calls {@code System.exit(1)}, signalling to the Job
 *       controller that a retry (or backoff) is needed.</li>
 * </ul>
 */
@Component
public class MapConversionTask {

    private static final Logger log = LoggerFactory.getLogger(MapConversionTask.class);

    private final ConverterConfig    config;
    private final OsmToGraphConverter osmConverter;
    private final S3Uploader          s3Uploader;

    public MapConversionTask(ConverterConfig config,
                             OsmToGraphConverter osmConverter,
                             S3Uploader s3Uploader) {
        this.config       = config;
        this.osmConverter  = osmConverter;
        this.s3Uploader    = s3Uploader;
    }

    /**
     * Execute the conversion pipeline.
     * Called once by {@link com.navigation.converter.MapConverterApplication}.
     *
     * @throws OsmConversionException  if the OSM file cannot be parsed
     * @throws S3Uploader.S3UploadException if the S3 upload fails
     */
    public void run() {
        log.info("=== Map Conversion Task starting ===");
        log.info("  region       : {}", config.getRegionName());
        log.info("  input file   : {}", config.getOsmInputPath());
        log.info("  s3 target    : s3://{}/{}{}/<version>.pb",
                config.getS3Bucket(), config.getS3OutputPrefix(), config.getRegionName());

        // ── Phase 0: preflight checks ─────────────────────────────────────────
        s3Uploader.verifyBucketAccess(config.getS3Bucket());

        // ── Phase 1: convert OSM → NavigationGraph ────────────────────────────
        Path osmFile = Path.of(config.getOsmInputPath());
        NavigationGraph graph = osmConverter.convert(osmFile, config.getRegionName());

        logGraphStats(graph);

        // ── Phase 2: serialise to protobuf bytes ──────────────────────────────
        byte[] graphBytes = graph.toByteArray();
        log.info("Serialised NavigationGraph: {} bytes", graphBytes.length);

        // ── Phase 3: upload to S3 ─────────────────────────────────────────────
        // Versioned key – each run adds a new object instead of overwriting.
        String key = config.s3OutputKey(graph.getCreatedAtEpoch());
        s3Uploader.upload(config.getS3Bucket(), key, graphBytes);

        log.info("=== Map Conversion Task completed successfully ===");
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private void logGraphStats(NavigationGraph graph) {
        log.info("Graph stats: region='{}' nodes={} edges={} built_at={}",
                graph.getRegionName(),
                graph.getNodesCount(),
                graph.getEdgesCount(),
                graph.getCreatedAtEpoch());

        if (graph.hasBoundingBox()) {
            var bb = graph.getBoundingBox();
            log.info("Bounding box: lat [{}, {}] lon [{}, {}]",
                    bb.getMinLat(), bb.getMaxLat(),
                    bb.getMinLon(), bb.getMaxLon());
        }
    }
}
