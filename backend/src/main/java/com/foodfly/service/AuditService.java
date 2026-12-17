package com.foodfly.service;

import com.foodfly.entity.AuditLogEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.repository.AuditLogRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

/**
 * Records security-sensitive and administrative actions into the immutable audit_logs table.
 */
@ApplicationScoped
public class AuditService {

    @Inject
    AuditLogRepository auditLogRepository;

    @Inject
    EntityManager entityManager;

    @Transactional
    public void record(
        UserAccountEntity actor,
        String actorRole,
        String action,
        String entityType,
        String entityId,
        String ipAddress,
        String detailsJson
    ) {
        AuditLogEntity log = new AuditLogEntity();
        UserAccountEntity managedActor = (actor != null && actor.getId() != null)
            ? entityManager.getReference(UserAccountEntity.class, actor.getId())
            : null;
        log.setActorUser(managedActor);
        log.setActorRole(actorRole);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setIpAddress(ipAddress);
        log.setDetailsJson(detailsJson);
        auditLogRepository.persist(log);
    }
}
