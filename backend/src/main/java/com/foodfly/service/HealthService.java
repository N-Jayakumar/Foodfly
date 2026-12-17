package com.foodfly.service;

import com.foodfly.config.FoodFlyConfig;
import com.foodfly.dto.HealthStatusResponse;
import com.foodfly.dto.HealthStatusResponse.DatabaseHealth;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.ServiceZoneRepository;
import io.agroal.api.AgroalDataSource;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationInfoService;
import org.jboss.logging.Logger;

/**
 * Verifies live backend, MySQL connectivity, Flyway migrations, and seeded reference data.
 */
@ApplicationScoped
public class HealthService {

    private static final Logger LOG = Logger.getLogger(HealthService.class);

    @Inject
    AgroalDataSource dataSource;

    @Inject
    Flyway flyway;

    @Inject
    RoleRepository roleRepository;

    @Inject
    ServiceZoneRepository serviceZoneRepository;

    @Inject
    FoodFlyConfig foodFlyConfig;

    @ConfigProperty(name = "quarkus.application.name", defaultValue = "foodfly-backend")
    String applicationName;

    @ConfigProperty(name = "quarkus.application.version", defaultValue = "0.1.0")
    String applicationVersion;

    public HealthStatusResponse checkHealth(boolean includeDetails) {
        DatabaseHealth databaseHealth = probeDatabase(includeDetails);
        String overallStatus = "UP".equals(databaseHealth.status()) ? "UP" : "DOWN";

        return new HealthStatusResponse(
            applicationName,
            overallStatus,
            applicationVersion,
            foodFlyConfig.environment(),
            foodFlyConfig.serviceRegion(),
            Instant.now(),
            databaseHealth
        );
    }

    private DatabaseHealth probeDatabase(boolean includeDetails) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement stmt = connection.prepareStatement("SELECT 1");
             ResultSet rs = stmt.executeQuery()) {

            if (!rs.next() || rs.getInt(1) != 1) {
                return new DatabaseHealth("DOWN", "MySQL", null, null, null, null, "Health query returned unexpected result");
            }

            String engine = connection.getMetaData().getDatabaseProductName()
                + " " + connection.getMetaData().getDatabaseProductVersion();

            if (!includeDetails) {
                return new DatabaseHealth("UP", engine, null, null, null, null, null);
            }

            MigrationInfoService info = flyway.info();
            MigrationInfo current = info.current();
            String schemaVersion = current != null && current.getVersion() != null
                ? current.getVersion().getVersion()
                : "0";
            int appliedCount = info.applied().length;

            long activeRoles = QuarkusTransaction.requiringNew().call(() -> roleRepository.countActiveRoles());
            long activeZones = QuarkusTransaction.requiringNew().call(() -> serviceZoneRepository.countActiveZones());

            return new DatabaseHealth(
                "UP",
                engine,
                schemaVersion,
                appliedCount,
                activeRoles,
                activeZones,
                null
            );
        } catch (Exception ex) {
            LOG.warnf(ex, "Database health check failed");
            return new DatabaseHealth("DOWN", "MySQL", null, null, null, null, ex.getMessage());
        }
    }
}
