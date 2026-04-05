package com.navigation.service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Top-level application configuration, bound from the {@code navigation} prefix
 * in {@code application.yml}.
 */
@Configuration
@ConfigurationProperties(prefix = "navigation")
public class AppConfig {

    private Osm   osm   = new Osm();
    private Graph graph = new Graph();

    public Osm getOsm() { return osm; }
    public void setOsm(Osm osm) { this.osm = osm; }

    public Graph getGraph() { return graph; }
    public void setGraph(Graph graph) { this.graph = graph; }

    // ── Inner config classes ──────────────────────────────────────────────────

    public static class Osm {
        /** Directory containing raw OSM source files ({@code .osm} or {@code .osm.pbf}). */
        private String dataPath = "data/osm";

        public String getDataPath() { return dataPath; }
        public void setDataPath(String dataPath) { this.dataPath = dataPath; }
    }

    public static class Graph {
        /**
         * Whether to automatically rebuild graphs from the OSM data directory
         * on application startup.
         */
        private boolean buildOnStartup = false;

        public boolean isBuildOnStartup() { return buildOnStartup; }
        public void setBuildOnStartup(boolean buildOnStartup) { this.buildOnStartup = buildOnStartup; }
    }
}
