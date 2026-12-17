package com.foodfly.repository;

import com.foodfly.entity.CartItemCustomizationEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class CartItemCustomizationRepository implements PanacheRepository<CartItemCustomizationEntity> {

    public List<CartItemCustomizationEntity> findByCartItemId(Long cartItemId) {
        return list(
            "SELECT cc FROM CartItemCustomizationEntity cc "
                + "JOIN FETCH cc.option o "
                + "JOIN FETCH o.group g "
                + "WHERE cc.cartItem.id = ?1 "
                + "ORDER BY g.displayOrder ASC, o.displayOrder ASC",
            cartItemId
        );
    }

    public void deleteByCartItemId(Long cartItemId) {
        delete("cartItem.id", cartItemId);
    }
}
