package com.foodfly.repository;

import com.foodfly.entity.OrderReviewEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class OrderReviewRepository implements PanacheRepository<OrderReviewEntity> {

    public Optional<OrderReviewEntity> findByOrderId(Long orderId) {
        return find("order.id", orderId).firstResultOptional();
    }

    public List<OrderReviewEntity> findByRestaurantId(Long restaurantId) {
        return list("restaurant.id = ?1 ORDER BY createdAt DESC", restaurantId);
    }
}
