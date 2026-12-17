package com.foodfly.repository;

import com.foodfly.entity.DeliveryPartnerAvailabilityEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class DeliveryPartnerAvailabilityRepository implements PanacheRepository<DeliveryPartnerAvailabilityEntity> {

    public Optional<DeliveryPartnerAvailabilityEntity> findByUserId(Long userId) {
        return find("userId", userId).firstResultOptional();
    }
}
