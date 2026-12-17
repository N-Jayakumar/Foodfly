package com.foodfly.repository;

import com.foodfly.entity.InventoryHistoryEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class InventoryHistoryRepository implements PanacheRepository<InventoryHistoryEntity> {

    public boolean existsByIdempotencyKey(String idempotencyKey) {
        return count("idempotencyKey", idempotencyKey) > 0;
    }

    public Optional<InventoryHistoryEntity> findByIdempotencyKey(String idempotencyKey) {
        return find("idempotencyKey", idempotencyKey).firstResultOptional();
    }

    public List<InventoryHistoryEntity> findByRestaurantId(Long restaurantId, int page, int size) {
        return find(
            "SELECT h FROM InventoryHistoryEntity h JOIN FETCH h.foodItem f WHERE f.restaurant.id = ?1 ORDER BY h.createdAt DESC, h.id DESC",
            restaurantId
        ).page(page, size).list();
    }
}
