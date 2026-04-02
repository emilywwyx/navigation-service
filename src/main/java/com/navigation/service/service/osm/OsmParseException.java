package com.navigation.service.service.osm;

/**
 * Thrown when raw OSM data cannot be parsed due to format errors or I/O failures.
 */
public class OsmParseException extends RuntimeException {

    public OsmParseException(String message) {
        super(message);
    }

    public OsmParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
