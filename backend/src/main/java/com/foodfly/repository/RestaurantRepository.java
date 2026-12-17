package com.foodfly.repository;

import com.foodfly.entity.RestaurantEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class RestaurantRepository implements PanacheRepository<RestaurantEntity> {

    public List<RestaurantEntity> findByOwnerId(Long ownerId) {
        return list("owner.id = ?1 ORDER BY updatedAt DESC", ownerId);
    }

    public Optional<RestaurantEntity> findBySlug(String slug) {
        return find("slug", slug).firstResultOptional();
    }

    public boolean existsBySlug(String slug) {
        return count("slug", slug) > 0;
    }
}
