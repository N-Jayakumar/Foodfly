package com.foodfly.repository;

import com.foodfly.entity.UserAccountEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

/**
 * Panache repository for user account lookups and uniqueness checks.
 */
@ApplicationScoped
public class UserAccountRepository implements PanacheRepository<UserAccountEntity> {

    public Optional<UserAccountEntity> findByEmailIgnoreCase(String email) {
        return find("LOWER(email) = LOWER(?1)", email).firstResultOptional();
    }

    public Optional<UserAccountEntity> findByPhone(String phone) {
        return find("phone", phone).firstResultOptional();
    }

    public boolean existsByEmailIgnoreCase(String email) {
        return count("LOWER(email) = LOWER(?1)", email) > 0;
    }

    public boolean existsByPhone(String phone) {
        return count("phone", phone) > 0;
    }

    public boolean existsByPhoneAndIdNot(String phone, Long userId) {
        return count("phone = ?1 AND id <> ?2", phone, userId) > 0;
    }
}
