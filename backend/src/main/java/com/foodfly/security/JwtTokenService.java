package com.foodfly.security;

import com.foodfly.config.FoodFlyConfig;
import com.foodfly.entity.UserAccountEntity;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Issues signed RS256 JWT access tokens containing user identity, roles, and token version.
 */
@ApplicationScoped
public class JwtTokenService {

    @Inject
    FoodFlyConfig foodFlyConfig;

    @ConfigProperty(name = "mp.jwt.verify.issuer", defaultValue = "https://foodfly.local")
    String issuer;

    public String generateAccessToken(UserAccountEntity user, List<String> roleCodes) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(foodFlyConfig.auth().accessTokenTtlSeconds());

        return Jwt.issuer(issuer)
            .subject(user.getUuid())
            .upn(user.getEmail())
            .groups(new HashSet<>(roleCodes))
            .claim("uid", user.getId())
            .claim("tv", user.getTokenVersion())
            .issuedAt(now)
            .expiresAt(expiresAt)
            .sign();
    }
}
