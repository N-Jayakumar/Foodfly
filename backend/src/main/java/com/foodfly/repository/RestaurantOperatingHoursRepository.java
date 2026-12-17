package com.foodfly.repository;

import com.foodfly.entity.RestaurantOperatingHoursEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class RestaurantOperatingHoursRepository implements PanacheRepository<RestaurantOperatingHoursEntity> {

    public List<RestaurantOperatingHoursEntity> findByRestaurantIdOrdered(Long restaurantId) {
        return list("restaurant.id = ?1 ORDER BY dayOfWeek ASC", restaurantId);
    }

    public void deleteByRestaurantId(Long restaurantId) {
        delete("restaurant.id", restaurantId);
    }
}
