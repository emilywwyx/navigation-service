package com.navigation.service.storage.lmdb;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * LMDB environment settings, bound from the {@code navigation.lmdb} prefix
 * in {@code application.yml}.
 *
 * <pre>{@code
 * navigation:
 *   lmdb:
 *     path: data/lmdb
 *     map-size-bytes: 10737418240   # 10 GiB
 *     max-dbs: 4
 * }</pre>
 */
@Configuration
@ConfigurationProperties(prefix = "navigation.lmdb")
public class LmdbConfig {

    /** Directory where the LMDB data files ({@code data.mdb}, {@code lock.mdb}) are stored. */
    private String path = "data/lmdb";

    /**
     * Maximum size of the LMDB memory-map in bytes.
     * <p>LMDB pre-allocates address space (not physical memory) up to this limit.
     * Must be a multiple of the OS page size. Default: 10 GiB.
     */
    private long mapSizeBytes = 10L * 1024 * 1024 * 1024;

    /**
     * Maximum number of named databases within the environment.
     * Each {@link com.navigation.service.storage.lmdb.LmdbGraphStore} uses one.
     */
    private int maxDbs = 4;

    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }

    public long getMapSizeBytes() { return mapSizeBytes; }
    public void setMapSizeBytes(long mapSizeBytes) { this.mapSizeBytes = mapSizeBytes; }

    public int getMaxDbs() { return maxDbs; }
    public void setMaxDbs(int maxDbs) { this.maxDbs = maxDbs; }
}
