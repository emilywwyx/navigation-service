package com.navigation.service.storage;

import com.navigation.proto.NavigationGraph;

import java.util.Optional;
import java.util.Set;

/**
 * Persistence abstraction for {@link NavigationGraph} instances.
 *
 * <p>Implementations must be thread-safe. The primary production implementation
 * is {@link com.navigation.service.storage.lmdb.LmdbGraphStore}; the default
 * development implementation is {@link InMemoryGraphStore}.
 *
 * <p>Switching implementations requires only a Spring bean swap – no changes to
 * callers are needed.
 */
public interface GraphStore {

    /**
     * Persist or overwrite the graph for the given region.
     *
     * @param regionName unique identifier for the region (used as the key)
     * @param graph      the graph to store
     */
    void save(String regionName, NavigationGraph graph);

    /**
     * Load the graph for a region.
     *
     * @param regionName region identifier
     * @return the stored graph, or empty if no graph exists for this region
     */
    Optional<NavigationGraph> load(String regionName);

    /**
     * Return {@code true} if a graph has been stored for the given region.
     *
     * @param regionName region identifier
     */
    boolean exists(String regionName);

    /**
     * Delete the stored graph for a region, if it exists.
     *
     * @param regionName region identifier
     */
    void delete(String regionName);

    /**
     * Return the names of all regions currently held in the store.
     */
    Set<String> listRegions();
}
