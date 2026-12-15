package com.societyscope.infrastructure.health;

import java.time.Instant;

public record HealthResponse(
        String status,
        String service,
        String database,
        String postgisVersion,
        Instant timestamp
) {
}
