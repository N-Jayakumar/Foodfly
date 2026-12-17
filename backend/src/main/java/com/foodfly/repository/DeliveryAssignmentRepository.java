package com.foodfly.repository;

import com.foodfly.entity.DeliveryAssignmentEntity;
import com.foodfly.entity.DeliveryAssignmentStatus;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class DeliveryAssignmentRepository implements PanacheRepository<DeliveryAssignmentEntity> {

    public Optional<DeliveryAssignmentEntity> findByIdForUpdate(Long id) {
        return find("id", id)
            .withLock(LockModeType.PESSIMISTIC_WRITE)
            .firstResultOptional();
    }

    public List<DeliveryAssignmentEntity> findByPartnerOrdered(Long partnerId) {
        return list(
            "SELECT a FROM DeliveryAssignmentEntity a JOIN FETCH a.order o JOIN FETCH o.restaurant "
                + "WHERE a.deliveryPartner.id = ?1 ORDER BY a.createdAt DESC, a.id DESC",
            partnerId
        );
    }

    public List<DeliveryAssignmentEntity> findOpenPoolAssignments() {
        return list(
            "SELECT a FROM DeliveryAssignmentEntity a JOIN FETCH a.order o JOIN FETCH o.restaurant "
                + "WHERE a.deliveryPartner IS NULL AND a.status = ?1 ORDER BY a.createdAt ASC",
            DeliveryAssignmentStatus.ASSIGNED
        );
    }

    public Optional<DeliveryAssignmentEntity> findActiveForPartner(Long partnerId) {
        return find(
            "deliveryPartner.id = ?1 AND status IN (?2, ?3)",
            partnerId,
            DeliveryAssignmentStatus.ACCEPTED,
            DeliveryAssignmentStatus.PICKED_UP
        ).firstResultOptional();
    }

    public boolean existsActiveOrCompletedForOrder(Long orderId) {
        return count(
            "order.id = ?1 AND status IN (?2, ?3, ?4)",
            orderId,
            DeliveryAssignmentStatus.ACCEPTED,
            DeliveryAssignmentStatus.PICKED_UP,
            DeliveryAssignmentStatus.DELIVERED
        ) > 0;
    }
}
