package com.navigation.service.exception;

import com.navigation.service.service.RouteService;
import com.navigation.core.osm.OsmParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.IOException;

/**
 * Translates domain exceptions into RFC 7807 {@link ProblemDetail} responses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(OsmParseException.class)
    public ProblemDetail handleOsmParseException(OsmParseException ex) {
        log.error("OSM parse error", ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
        problem.setTitle("OSM Parse Error");
        return problem;
    }

    @ExceptionHandler(IOException.class)
    public ProblemDetail handleIoException(IOException ex) {
        log.error("I/O error", ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());
        problem.setTitle("I/O Error");
        return problem;
    }

    @ExceptionHandler(RouteService.RegionNotFoundException.class)
    public ProblemDetail handleRegionNotFound(RouteService.RegionNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Region Not Found");
        return problem;
    }
}
