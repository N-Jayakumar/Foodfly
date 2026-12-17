package com.foodfly.repository;

import com.foodfly.entity.DeliveryAssignmentLogEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class DeliveryAssignmentLogRepository implements PanacheRepository<DeliveryAssignmentLogEntity> {

    public List<DeliveryAssignmentLogEntity> findByOrderId(Long orderId) {
        return list("order.id = ?1 ORDER BY createdAt DESC, id DESC", orderId);
    }
}
