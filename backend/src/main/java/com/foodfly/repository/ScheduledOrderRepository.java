package com.foodfly.repository;

import com.foodfly.entity.ScheduledOrderEntity;
import com.foodfly.entity.ScheduledOrderStatus;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class ScheduledOrderRepository implements PanacheRepository<ScheduledOrderEntity> {

    public List<ScheduledOrderEntity> findForCustomer(Long customerUserId) {
        return list("customer.id = ?1 ORDER BY scheduledFor DESC", customerUserId);
    }

    public List<Long> findDueIds(Instant now) {
        return getEntityManager()
            .createQuery(
                "SELECT s.id FROM ScheduledOrderEntity s WHERE s.status = :status AND s.scheduledFor <= :now ORDER BY s.scheduledFor ASC",
                Long.class
            )
            .setParameter("status", ScheduledOrderStatus.SCHEDULED)
            .setParameter("now", now)
            .setMaxResults(25)
            .getResultList();
    }

    public Optional<ScheduledOrderEntity> findByIdForUpdate(Long id) {
        return find("id", id).withLock(LockModeType.PESSIMISTIC_WRITE).firstResultOptional();
    }
}
