package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

/**
 * Response payload for GET /api/v1/health reporting live application, database, and Flyway state.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record HealthStatusResponse(
    String service,
    String status,
    String version,
    String environment,
    String serviceRegion,
    Instant timestamp,
    DatabaseHealth database
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DatabaseHealth(
        String status,
        String engine,
        String schemaVersion,
        Integer appliedMigrations,
        Long activeRolesCount,
        Long activeServiceZonesCount,
        String error
    ) {}
}
