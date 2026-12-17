package com.foodfly.repository;

import com.foodfly.entity.OrderEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class OrderRepository implements PanacheRepository<OrderEntity> {

    public List<OrderEntity> findByUserIdOrdered(Long userId) {
        return list(
            "SELECT o FROM OrderEntity o JOIN FETCH o.restaurant WHERE o.user.id = ?1 ORDER BY o.createdAt DESC, o.id DESC",
            userId
        );
    }

    public List<OrderEntity> findByRestaurantIdOrdered(Long restaurantId) {
        return list(
            "SELECT o FROM OrderEntity o WHERE o.restaurant.id = ?1 ORDER BY o.createdAt DESC, o.id DESC",
            restaurantId
        );
    }

    public Optional<OrderEntity> findByIdForUpdate(Long orderId) {
        return find("id", orderId)
            .withLock(LockModeType.PESSIMISTIC_WRITE)
            .firstResultOptional();
    }

    public Optional<OrderEntity> findByOrderNumber(String orderNumber) {
        return find("orderNumber", orderNumber).firstResultOptional();
    }

    public Optional<OrderEntity> findByUserAndIdempotencyKey(Long userId, String key) {
        return find("user.id = ?1 AND idempotencyKey = ?2", userId, key).firstResultOptional();
    }
}
