package com.foodfly.repository;

import com.foodfly.entity.DeliveryPartnerLocationEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class DeliveryPartnerLocationRepository implements PanacheRepository<DeliveryPartnerLocationEntity> {

    public Optional<DeliveryPartnerLocationEntity> findByPartnerUserId(Long partnerUserId) {
        return find("partnerUserId", partnerUserId).firstResultOptional();
    }

    public Optional<DeliveryPartnerLocationEntity> findActiveByAssignmentId(Long assignmentId) {
        return find("assignment.id = ?1 and activeTracking = true", assignmentId).firstResultOptional();
    }
}
