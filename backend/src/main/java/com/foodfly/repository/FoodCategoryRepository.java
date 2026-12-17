package com.foodfly.repository;

import com.foodfly.entity.FoodCategoryEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class FoodCategoryRepository implements PanacheRepository<FoodCategoryEntity> {

    public List<FoodCategoryEntity> findByRestaurantIdOrdered(Long restaurantId, boolean activeOnly) {
        if (activeOnly) {
            return list("restaurant.id = ?1 AND active = true ORDER BY displayOrder ASC, name ASC", restaurantId);
        }
        return list("restaurant.id = ?1 ORDER BY displayOrder ASC, name ASC", restaurantId);
    }

    public boolean existsByRestaurantAndNameIgnoreCase(Long restaurantId, String name) {
        return count("restaurant.id = ?1 AND LOWER(name) = LOWER(?2)", restaurantId, name) > 0;
    }

    public boolean existsByRestaurantAndNameIgnoreCaseAndIdNot(Long restaurantId, String name, Long excludeId) {
        return count("restaurant.id = ?1 AND LOWER(name) = LOWER(?2) AND id <> ?3", restaurantId, name, excludeId) > 0;
    }
}
