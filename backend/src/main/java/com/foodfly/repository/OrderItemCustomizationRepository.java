package com.foodfly.repository;

import com.foodfly.entity.OrderItemCustomizationEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class OrderItemCustomizationRepository implements PanacheRepository<OrderItemCustomizationEntity> {

    public List<OrderItemCustomizationEntity> findByOrderItemId(Long orderItemId) {
        return list("orderItem.id = ?1 ORDER BY id ASC", orderItemId);
    }
}
