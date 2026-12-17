package com.foodfly.repository;

import com.foodfly.entity.CartItemEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class CartItemRepository implements PanacheRepository<CartItemEntity> {

    public List<CartItemEntity> findByCartIdOrdered(Long cartId) {
        return list(
            "SELECT ci FROM CartItemEntity ci "
                + "JOIN FETCH ci.foodItem f "
                + "JOIN FETCH f.category c "
                + "JOIN FETCH f.restaurant r "
                + "WHERE ci.cart.id = ?1 "
                + "ORDER BY ci.createdAt ASC, ci.id ASC",
            cartId
        );
    }

    public Optional<CartItemEntity> findByCartFoodAndSignature(
        Long cartId,
        Long foodItemId,
        String signature
    ) {
        return find(
            "cart.id = ?1 AND foodItem.id = ?2 AND selectionSignature = ?3",
            cartId,
            foodItemId,
            signature
        ).firstResultOptional();
    }

    public void deleteByCartId(Long cartId) {
        delete("cart.id", cartId);
    }
}
