package com.foodfly.repository;

import com.foodfly.entity.ServiceZoneEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

/**
 * Panache repository for querying active geographic operating zones.
 */
@ApplicationScoped
public class ServiceZoneRepository implements PanacheRepository<ServiceZoneEntity> {

    public long countActiveZones() {
        return count("active", true);
    }

    public Optional<ServiceZoneEntity> findByCode(String code) {
        return find("code", code).firstResultOptional();
    }
}
