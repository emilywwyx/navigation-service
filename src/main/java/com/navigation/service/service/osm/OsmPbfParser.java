package com.navigation.service.service.osm;

import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses OpenStreetMap data in the PBF ({@code .osm.pbf}) binary format using
 * the Osmosis osm-binary library.
 * <p>
 * PBF files are block-compressed and significantly smaller and faster to read
 * than XML. They are the preferred format for large regional/planet extracts.
 * <p>
 * Protocol: <a href="https://wiki.openstreetmap.org/wiki/PBF_Format">OSM wiki – PBF Format</a>
 *
 * <p><b>TODO:</b> Implement parallel block decoding using
 * {@code org.openstreetmap.osmosis.osmbinary} primitives.
 */
@Component
public class OsmPbfParser implements OsmParser {

    @Override
    public List<OsmElement> parse(InputStream inputStream) {
        // TODO: implement PBF block decoding
        //   1. Read BlobHeader + Blob pairs from the stream
        //   2. Decode OSMHeader blob (bounding box, required/optional features)
        //   3. Decode OSMData blobs → DenseNodes, Ways, Relations
        //   4. Decompress delta-coded node IDs / lat-lon values
        //   5. Map to OsmElement sealed types
        return new ArrayList<>();
    }
}
