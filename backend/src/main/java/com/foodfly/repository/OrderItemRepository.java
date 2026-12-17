package com.foodfly.repository;

import com.foodfly.entity.OrderItemEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class OrderItemRepository implements PanacheRepository<OrderItemEntity> {

    public List<OrderItemEntity> findByOrderId(Long orderId) {
        return list("order.id = ?1 ORDER BY id ASC", orderId);
    }
}
