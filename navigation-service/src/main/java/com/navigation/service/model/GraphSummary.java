package com.navigation.service.model;

/**
 * Lightweight DTO returned by the REST API to describe a loaded navigation graph
 * without serialising the full protobuf payload.
 *
 * @param regionName       human-readable region label
 * @param nodeCount        number of routing nodes
 * @param edgeCount        number of directed edges
 * @param createdAtEpoch   Unix timestamp when the graph was built
 * @param osmVersion       OSM data source version string
 */
public record GraphSummary(
        String regionName,
        int    nodeCount,
        int    edgeCount,
        long   createdAtEpoch,
        String osmVersion
) {}
