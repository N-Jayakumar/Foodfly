package com.foodfly.repository;

import com.foodfly.entity.RefundRequestEntity;
import com.foodfly.entity.RefundStatus;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class RefundRequestRepository implements PanacheRepository<RefundRequestEntity> {

    public Optional<RefundRequestEntity> findByIdForUpdate(Long id) {
        return find("id", id).withLock(LockModeType.PESSIMISTIC_WRITE).firstResultOptional();
    }

    public boolean existsActiveOrCompletedForPayment(Long paymentId) {
        return count(
            "payment.id = ?1 and status in (?2, ?3, ?4)",
            paymentId,
            RefundStatus.REQUESTED,
            RefundStatus.APPROVED_PENDING_GATEWAY,
            RefundStatus.COMPLETED
        ) > 0;
    }

    public List<RefundRequestEntity> listAllRecent() {
        return find("ORDER BY createdAt DESC").list();
    }

    public Optional<RefundRequestEntity> findLatestByOrderId(Long orderId) {
        return find("order.id = ?1 ORDER BY createdAt DESC, id DESC", orderId).firstResultOptional();
    }
}
