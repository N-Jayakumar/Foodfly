package com.foodfly.repository;

import com.foodfly.entity.PaymentEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.util.Optional;

@ApplicationScoped
public class PaymentRepository implements PanacheRepository<PaymentEntity> {

    public Optional<PaymentEntity> findByRazorpayOrderIdForUpdate(String razorpayOrderId) {
        return find("razorpayOrderId", razorpayOrderId)
            .withLock(LockModeType.PESSIMISTIC_WRITE)
            .firstResultOptional();
    }

    public Optional<PaymentEntity> findByOrderId(Long orderId) {
        return find("order.id", orderId).firstResultOptional();
    }

    public Optional<PaymentEntity> findByUserAndIdempotencyKey(Long userId, String idempotencyKey) {
        return find("user.id = ?1 AND idempotencyKey = ?2", userId, idempotencyKey).firstResultOptional();
    }
}
