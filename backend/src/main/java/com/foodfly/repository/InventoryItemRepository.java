package com.foodfly.repository;

import com.foodfly.entity.InventoryItemEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class InventoryItemRepository implements PanacheRepository<InventoryItemEntity> {

    public Optional<InventoryItemEntity> findByFoodItemId(Long foodItemId) {
        return find("foodItem.id", foodItemId).firstResultOptional();
    }

    public List<InventoryItemEntity> findByRestaurantId(Long restaurantId) {
        return list(
            "SELECT i FROM InventoryItemEntity i JOIN FETCH i.foodItem f WHERE f.restaurant.id = ?1 ORDER BY f.name ASC",
            restaurantId
        );
    }

    public List<InventoryItemEntity> findLowStockByRestaurantId(Long restaurantId) {
        return list(
            "SELECT i FROM InventoryItemEntity i JOIN FETCH i.foodItem f "
                + "WHERE f.restaurant.id = ?1 AND i.trackInventory = true "
                + "AND (i.stockQuantity - i.reservedQuantity) <= i.lowStockThreshold "
                + "ORDER BY (i.stockQuantity - i.reservedQuantity) ASC",
            restaurantId
        );
    }
}
