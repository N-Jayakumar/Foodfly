package com.foodfly.repository;

import com.foodfly.entity.AddressEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

/**
 * Panache repository for customer delivery addresses.
 */
@ApplicationScoped
public class AddressRepository implements PanacheRepository<AddressEntity> {

    public List<AddressEntity> findByUserIdOrdered(Long userId) {
        return list("user.id = ?1 ORDER BY defaultAddress DESC, updatedAt DESC", userId);
    }

    public long countByUserId(Long userId) {
        return count("user.id", userId);
    }

    public void clearDefaultForUser(Long userId) {
        update("defaultAddress = false WHERE user.id = ?1 AND defaultAddress = true", userId);
    }
}
