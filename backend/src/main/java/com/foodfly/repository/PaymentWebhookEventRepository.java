package com.foodfly.repository;

import com.foodfly.entity.PaymentWebhookEventEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class PaymentWebhookEventRepository implements PanacheRepository<PaymentWebhookEventEntity> {

    public Optional<PaymentWebhookEventEntity> findByEventId(String eventId) {
        return find("eventId", eventId).firstResultOptional();
    }
}
