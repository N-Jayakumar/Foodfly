package com.foodfly;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.ServiceZoneEntity;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.ServiceZoneRepository;
import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;

@QuarkusTest
class DatabaseAndFlywayTest {

    @Inject
    AgroalDataSource dataSource;

    @Inject
    Flyway flyway;

    @Inject
    RoleRepository roleRepository;

    @Inject
    ServiceZoneRepository serviceZoneRepository;

    @Test
    void mysqlConnectionExecutesQuerySuccessfully() throws Exception {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1");
             ResultSet rs = stmt.executeQuery()) {
            assertTrue(rs.next());
            assertEquals(1, rs.getInt(1));
            assertTrue(conn.getMetaData().getDatabaseProductName().toLowerCase().contains("mysql"));
        }
    }

    @Test
    void flywayMigrationsAreAppliedAndReferenceSeedDataExists() {
        MigrationInfo[] applied = flyway.info().applied();
        assertTrue(applied.length >= 17, "Expected V1 through V17 Flyway migrations to be applied");
        assertEquals("17", flyway.info().current().getVersion().getVersion());

        List<String> roleCodes = roleRepository.listAll().stream()
            .map(RoleEntity::getCode)
            .toList();
        assertTrue(roleCodes.containsAll(List.of("CUSTOMER", "RESTAURANT_OWNER", "DELIVERY_PARTNER", "ADMIN")));

        ServiceZoneEntity chennai = serviceZoneRepository.findByCode("CHENNAI_CORE").orElse(null);
        assertNotNull(chennai, "Expected CHENNAI_CORE service zone to be seeded by V2 migration");
        assertEquals("Chennai", chennai.getCity());
        assertEquals("INR", chennai.getCurrencyCode());
        assertEquals("Asia/Kolkata", chennai.getTimezone());
        assertTrue(chennai.isActive());
    }
}
