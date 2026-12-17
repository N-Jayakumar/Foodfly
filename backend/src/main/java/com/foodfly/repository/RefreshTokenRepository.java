package com.foodfly.repository;

import com.foodfly.entity.RefreshTokenEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.util.Optional;

/**
 * Panache repository for hashed refresh tokens.
 */
@ApplicationScoped
public class RefreshTokenRepository implements PanacheRepository<RefreshTokenEntity> {

    public Optional<RefreshTokenEntity> findByTokenHash(String tokenHash) {
        return find("tokenHash", tokenHash).firstResultOptional();
    }

    public void revokeAllActiveForUser(Long userId, Instant now) {
        update("revoked = true, revokedAt = ?1 WHERE user.id = ?2 AND revoked = false", now, userId);
    }
}
