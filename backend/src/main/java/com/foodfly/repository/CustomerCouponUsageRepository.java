package com.foodfly.repository;

import com.foodfly.entity.CustomerCouponUsageEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class CustomerCouponUsageRepository implements PanacheRepository<CustomerCouponUsageEntity> {

    public long countByCouponAndUser(Long couponId, Long userId) {
        return count("coupon.id = ?1 AND user.id = ?2", couponId, userId);
    }

    public boolean existsByCouponAndOrder(Long couponId, Long orderId) {
        return count("coupon.id = ?1 AND order.id = ?2", couponId, orderId) > 0;
    }
}
