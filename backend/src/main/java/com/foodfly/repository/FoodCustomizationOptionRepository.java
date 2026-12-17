package com.foodfly.repository;

import com.foodfly.entity.FoodCustomizationOptionEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class FoodCustomizationOptionRepository implements PanacheRepository<FoodCustomizationOptionEntity> {

    public List<FoodCustomizationOptionEntity> findByGroupIdOrdered(Long groupId) {
        return list("group.id = ?1 ORDER BY displayOrder ASC, id ASC", groupId);
    }

    public List<FoodCustomizationOptionEntity> findByFoodItemId(Long foodItemId) {
        return list("group.foodItem.id = ?1 ORDER BY group.displayOrder ASC, displayOrder ASC", foodItemId);
    }

    public void deleteByGroupId(Long groupId) {
        delete("group.id", groupId);
    }
}
