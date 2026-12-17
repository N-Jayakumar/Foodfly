package com.foodfly.repository;

import com.foodfly.entity.UserRoleEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

/**
 * Panache repository for user-to-role assignments.
 */
@ApplicationScoped
public class UserRoleRepository implements PanacheRepository<UserRoleEntity> {

    public List<UserRoleEntity> findByUserId(Long userId) {
        return list("SELECT ur FROM UserRoleEntity ur JOIN FETCH ur.role WHERE ur.user.id = ?1", userId);
    }

    public List<String> findRoleCodesByUserId(Long userId) {
        return getEntityManager()
            .createQuery(
                "SELECT r.code FROM UserRoleEntity ur JOIN ur.role r WHERE ur.user.id = :userId AND r.active = true",
                String.class
            )
            .setParameter("userId", userId)
            .getResultList();
    }
}
