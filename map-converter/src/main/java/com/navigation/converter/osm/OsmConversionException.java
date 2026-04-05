package com.navigation.converter.osm;

/**
 * Thrown when the OSM → NavigationGraph conversion fails.
 * Causes the task to exit with a non-zero code so Kubernetes can retry the Job.
 */
public class OsmConversionException extends RuntimeException {

    public OsmConversionException(String message) {
        super(message);
    }

    public OsmConversionException(String message, Throwable cause) {
        super(message, cause);
    }
}
