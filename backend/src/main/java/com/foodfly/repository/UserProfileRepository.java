package com.foodfly.repository;

import com.foodfly.entity.UserProfileEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

/**
 * Panache repository for 1:1 user profile records.
 */
@ApplicationScoped
public class UserProfileRepository implements PanacheRepository<UserProfileEntity> {

    public Optional<UserProfileEntity> findByUserId(Long userId) {
        return find("user.id", userId).firstResultOptional();
    }
}
