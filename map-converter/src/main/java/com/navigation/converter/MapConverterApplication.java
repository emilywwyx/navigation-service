package com.navigation.converter;

import com.navigation.converter.config.ConverterConfig;
import com.navigation.converter.task.MapConversionTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Entry point for the map conversion task.
 *
 * <p>This is a <b>non-web Spring Boot application</b>
 * ({@code spring.main.web-application-type=none}). It starts up, runs
 * {@link MapConversionTask#run()}, and exits with:
 * <ul>
 *   <li>{@code 0} on success</li>
 *   <li>{@code 1} on any unhandled exception (Kubernetes Job will retry)</li>
 * </ul>
 *
 * <p>All configuration is supplied via environment variables – see
 * {@link ConverterConfig} for the full list.
 */
@SpringBootApplication
@EnableConfigurationProperties(ConverterConfig.class)
public class MapConverterApplication implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MapConverterApplication.class);

    private final MapConversionTask task;

    public MapConverterApplication(MapConversionTask task) {
        this.task = task;
    }

    public static void main(String[] args) {
        // SpringApplication.exit() propagates the exit code to the OS process,
        // which is what Kubernetes Job controller inspects.
        int exitCode = 0;
        try {
            SpringApplication.run(MapConverterApplication.class, args);
        } catch (Exception e) {
            log.error("Map conversion failed with an unhandled error", e);
            exitCode = 1;
        }
        System.exit(exitCode);
    }

    @Override
    public void run(ApplicationArguments args) {
        task.run();
    }
}
