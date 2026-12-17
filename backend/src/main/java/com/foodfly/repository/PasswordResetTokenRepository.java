package com.foodfly.repository;

import com.foodfly.entity.PasswordResetTokenEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.util.Optional;

/**
 * Panache repository for single-use password reset tokens.
 */
@ApplicationScoped
public class PasswordResetTokenRepository implements PanacheRepository<PasswordResetTokenEntity> {

    public Optional<PasswordResetTokenEntity> findByTokenHash(String tokenHash) {
        return find("tokenHash", tokenHash).firstResultOptional();
    }

    public void invalidateActiveForUser(Long userId, Instant now) {
        update("used = true, usedAt = ?1 WHERE user.id = ?2 AND used = false", now, userId);
    }
}
