package com.foodfly.repository;

import com.foodfly.entity.DeliveryEarningEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class DeliveryEarningRepository implements PanacheRepository<DeliveryEarningEntity> {

    public List<DeliveryEarningEntity> findByPartnerOrdered(Long partnerId) {
        return list(
            "SELECT e FROM DeliveryEarningEntity e JOIN FETCH e.order o WHERE e.deliveryPartner.id = ?1 ORDER BY e.earnedAt DESC, e.id DESC",
            partnerId
        );
    }

    public boolean existsByOrderId(Long orderId) {
        return count("order.id", orderId) > 0;
    }
}
