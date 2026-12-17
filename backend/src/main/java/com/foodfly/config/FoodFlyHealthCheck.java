package com.foodfly.config;

import com.foodfly.dto.HealthStatusResponse;
import com.foodfly.service.HealthService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponseBuilder;
import org.eclipse.microprofile.health.Readiness;

/**
 * Integrates FoodFly's real MySQL and Flyway health check with MicroProfile /q/health/ready.
 */
@Readiness
@ApplicationScoped
public class FoodFlyHealthCheck implements HealthCheck {

    @Inject
    HealthService healthService;

    @Override
    public HealthCheckResponse call() {
        HealthStatusResponse health = healthService.checkHealth(true);
        boolean isUp = "UP".equals(health.status());

        HealthCheckResponseBuilder builder = HealthCheckResponse.named("foodfly-mysql-readiness")
            .status(isUp)
            .withData("environment", health.environment())
            .withData("region", health.serviceRegion())
            .withData("databaseStatus", health.database().status());

        if (health.database().schemaVersion() != null) {
            builder.withData("flywaySchemaVersion", health.database().schemaVersion());
        }
        if (health.database().error() != null) {
            builder.withData("error", health.database().error());
        }

        return builder.build();
    }
}
