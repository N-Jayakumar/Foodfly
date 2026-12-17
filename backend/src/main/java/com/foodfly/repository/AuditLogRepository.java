package com.foodfly.repository;

import com.foodfly.entity.AuditLogEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

/**
 * Panache repository for immutable platform audit logs.
 */
@ApplicationScoped
public class AuditLogRepository implements PanacheRepository<AuditLogEntity> {

    public List<AuditLogEntity> findRecent(int page, int size) {
        return find("ORDER BY createdAt DESC").page(page, size).list();
    }
}
