package com.foodfly.repository;

import com.foodfly.entity.FoodItemEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class FoodItemRepository implements PanacheRepository<FoodItemEntity> {

    public long countByCategoryId(Long categoryId) {
        return count("category.id", categoryId);
    }

    public List<FoodItemEntity> findByRestaurantId(Long restaurantId) {
        return list(
            "SELECT f FROM FoodItemEntity f JOIN FETCH f.category WHERE f.restaurant.id = ?1 ORDER BY f.category.displayOrder ASC, f.name ASC",
            restaurantId
        );
    }

    public void reassignCategory(Long fromCategoryId, Long toCategoryId) {
        getEntityManager()
            .createQuery("UPDATE FoodItemEntity f SET f.category.id = :toId WHERE f.category.id = :fromId")
            .setParameter("toId", toCategoryId)
            .setParameter("fromId", fromCategoryId)
            .executeUpdate();
    }
}
