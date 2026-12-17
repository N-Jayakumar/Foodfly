package com.foodfly.repository;

import com.foodfly.entity.OrderStatusHistoryEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class OrderStatusHistoryRepository implements PanacheRepository<OrderStatusHistoryEntity> {

    public List<OrderStatusHistoryEntity> findByOrderIdOrdered(Long orderId) {
        return list("order.id = ?1 ORDER BY createdAt ASC, id ASC", orderId);
    }
}
