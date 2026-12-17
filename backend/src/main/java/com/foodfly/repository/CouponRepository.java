package com.foodfly.repository;

import com.foodfly.entity.CouponEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class CouponRepository implements PanacheRepository<CouponEntity> {

    public Optional<CouponEntity> findByCodeIgnoreCase(String code) {
        return find("UPPER(code) = ?1", code.trim().toUpperCase()).firstResultOptional();
    }

    public List<CouponEntity> findActiveCoupons() {
        return list("active = true ORDER BY minOrderAmount ASC, code ASC");
    }
}
