package com.foodfly.repository;

import com.foodfly.entity.FoodCustomizationGroupEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class FoodCustomizationGroupRepository implements PanacheRepository<FoodCustomizationGroupEntity> {

    public List<FoodCustomizationGroupEntity> findByFoodItemIdOrdered(Long foodItemId) {
        return list("foodItem.id = ?1 ORDER BY displayOrder ASC, id ASC", foodItemId);
    }
}
