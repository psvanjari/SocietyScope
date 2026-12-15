package com.societyscope.infrastructure.health;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class HealthCheckService {

    private static final Logger log= LoggerFactory.getLogger(HealthCheckService.class);

    private static final String SERVICE_NAME="societyscope-backend";

    private final JdbcTemplate jdbcTemplate;

    public HealthCheckService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public HealthResponse checkHealth(){
        try {
            String postgisVersion=jdbcTemplate.queryForObject(
                    "SELECT PostGIS_Version()",
                    String.class
            );

            if (postgisVersion != null && !postgisVersion.isBlank()) {
                return new HealthResponse(
                        "UP",
                        SERVICE_NAME,
                        "UP",
                        postgisVersion,
                        Instant.now()
                );
            }

            return new HealthResponse(
                    "DOWN",
                    SERVICE_NAME,
                    "DOWN",
                    "UNAVAILABLE",
                    Instant.now()
            );
        } catch (DataAccessException ex){
            log.warn(
                    "Database or PostGIS health check failed: {}",
                    ex.getMessage()
            );

            return new HealthResponse(
                    "DOWN",
                    SERVICE_NAME,
                    "DOWN",
                    "UNAVAILABLE",
                    Instant.now()
            );
        }
    }
}
