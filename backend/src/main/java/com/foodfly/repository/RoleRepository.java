package com.foodfly.repository;

import com.foodfly.entity.RoleEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

/**
 * Panache repository for querying canonical platform roles.
 */
@ApplicationScoped
public class RoleRepository implements PanacheRepository<RoleEntity> {

    public long countActiveRoles() {
        return count("active", true);
    }

    public Optional<RoleEntity> findByCode(String code) {
        return find("code", code).firstResultOptional();
    }
}
