package com.navigation.service.config;

import com.navigation.core.osm.OsmGraphBuilder;
import com.navigation.core.osm.OsmXmlParser;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the OSM parsing and graph-building classes from
 * {@code navigation-core} as Spring beans.
 *
 * <p>{@code navigation-core} is a plain Java library with no Spring dependency,
 * so its classes have no {@code @Component} annotations. This configuration
 * class bridges the two, making them available for injection throughout the
 * service (primarily into {@link com.navigation.service.service.OsmDataProcessor}).
 */
@Configuration
public class OsmConfig {

    @Bean
    public OsmXmlParser osmXmlParser() {
        return new OsmXmlParser();
    }

    @Bean
    public OsmGraphBuilder osmGraphBuilder() {
        return new OsmGraphBuilder();
    }
}
