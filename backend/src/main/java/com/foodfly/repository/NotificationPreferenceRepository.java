package com.foodfly.repository;

import com.foodfly.entity.NotificationPreferenceEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class NotificationPreferenceRepository implements PanacheRepository<NotificationPreferenceEntity> {

    public Optional<NotificationPreferenceEntity> findByUserId(Long userId) {
        return find("user.id", userId).firstResultOptional();
    }
}
