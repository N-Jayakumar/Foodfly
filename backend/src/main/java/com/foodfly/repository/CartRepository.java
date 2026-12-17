package com.foodfly.repository;

import com.foodfly.entity.CartEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class CartRepository implements PanacheRepository<CartEntity> {

    public Optional<CartEntity> findByUserId(Long userId) {
        return find("user.id", userId).firstResultOptional();
    }
}
