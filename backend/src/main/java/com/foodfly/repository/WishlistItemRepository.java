package com.foodfly.repository;

import com.foodfly.entity.WishlistItemEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class WishlistItemRepository implements PanacheRepository<WishlistItemEntity> {

    public List<WishlistItemEntity> findByUserIdOrdered(Long userId) {
        return list(
            "SELECT w FROM WishlistItemEntity w "
                + "JOIN FETCH w.foodItem f "
                + "JOIN FETCH f.category c "
                + "JOIN FETCH f.restaurant r "
                + "WHERE w.user.id = ?1 "
                + "ORDER BY w.createdAt DESC, w.id DESC",
            userId
        );
    }

    public Optional<WishlistItemEntity> findByUserIdAndFoodItemId(Long userId, Long foodItemId) {
        return find("user.id = ?1 AND foodItem.id = ?2", userId, foodItemId).firstResultOptional();
    }

    public boolean existsByUserIdAndFoodItemId(Long userId, Long foodItemId) {
        return count("user.id = ?1 AND foodItem.id = ?2", userId, foodItemId) > 0;
    }
}
