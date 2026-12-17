package com.foodfly.service;

import com.foodfly.dto.CheckoutDtos.CouponSummaryView;
import com.foodfly.entity.CouponEntity;
import com.foodfly.entity.CustomerCouponUsageEntity;
import com.foodfly.entity.DiscountType;
import com.foodfly.entity.OrderEntity;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.CouponRepository;
import com.foodfly.repository.CustomerCouponUsageRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

/**
 * Validates promotional coupons, calculates discounts, and records idempotent redemptions.
 */
@ApplicationScoped
public class CouponService {

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    @Inject
    CouponRepository couponRepository;

    @Inject
    CustomerCouponUsageRepository usageRepository;

    public List<CouponSummaryView> listAvailableCoupons(Long restaurantId) {
        Instant now = Instant.now();
        return couponRepository.findActiveCoupons().stream()
            .filter(c -> !now.isBefore(c.getStartsAt()) && !now.isAfter(c.getExpiresAt()))
            .filter(c -> c.getUsageLimit() == null || c.getUsedCount() < c.getUsageLimit())
            .filter(c -> c.getRestaurant() == null || (restaurantId != null && c.getRestaurant().getId().equals(restaurantId)))
            .map(CouponService::toSummaryView)
            .toList();
    }

    public ValidatedCoupon validateCouponForSubtotal(
        UserAccountEntity customer,
        RestaurantEntity restaurant,
        String rawCode,
        BigDecimal netItemSubtotal
    ) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Coupon code is required"
            );
        }

        CouponEntity coupon = couponRepository.findByCodeIgnoreCase(rawCode.trim())
            .orElseThrow(() -> new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Invalid coupon code '" + rawCode.trim().toUpperCase() + "'"
            ));

        Instant now = Instant.now();
        if (!coupon.isActive()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Coupon '" + coupon.getCode() + "' is no longer active"
            );
        }
        if (now.isBefore(coupon.getStartsAt()) || now.isAfter(coupon.getExpiresAt())) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Coupon '" + coupon.getCode() + "' has expired or is not yet active"
            );
        }
        if (coupon.getRestaurant() != null
            && (restaurant == null || !coupon.getRestaurant().getId().equals(restaurant.getId()))) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Coupon '" + coupon.getCode() + "' is not valid for this restaurant"
            );
        }
        if (coupon.getUsageLimit() != null && coupon.getUsedCount() >= coupon.getUsageLimit()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Coupon '" + coupon.getCode() + "' has reached its total usage limit"
            );
        }
        long userUsages = usageRepository.countByCouponAndUser(coupon.getId(), customer.getId());
        if (userUsages >= coupon.getPerCustomerLimit()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "You have already used coupon '" + coupon.getCode() + "' the maximum number of times"
            );
        }
        BigDecimal subtotal = scale(netItemSubtotal);
        BigDecimal minOrder = scale(coupon.getMinOrderAmount());
        if (subtotal.compareTo(minOrder) < 0) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Minimum order amount of INR " + minOrder + " is required to apply '" + coupon.getCode() + "'"
            );
        }

        BigDecimal discount;
        if (coupon.getDiscountType() == DiscountType.FIXED) {
            discount = scale(coupon.getDiscountValue());
        } else {
            discount = subtotal
                .multiply(coupon.getDiscountValue())
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
            if (coupon.getMaxDiscountAmount() != null && discount.compareTo(coupon.getMaxDiscountAmount()) > 0) {
                discount = scale(coupon.getMaxDiscountAmount());
            }
        }
        if (discount.compareTo(subtotal) > 0) {
            discount = subtotal;
        }
        return new ValidatedCoupon(coupon, scale(discount));
    }

    @Transactional
    public void recordRedemptionIdempotent(CouponEntity coupon, UserAccountEntity customer, OrderEntity order) {
        if (coupon == null || order == null) {
            return;
        }
        if (usageRepository.existsByCouponAndOrder(coupon.getId(), order.getId())) {
            return;
        }
        CustomerCouponUsageEntity usage = new CustomerCouponUsageEntity();
        usage.setCoupon(coupon);
        usage.setUser(customer);
        usage.setOrder(order);
        usageRepository.persist(usage);

        coupon.setUsedCount(coupon.getUsedCount() + 1);
    }

    public static CouponSummaryView toSummaryView(CouponEntity coupon) {
        return new CouponSummaryView(
            coupon.getCode(),
            coupon.getDescription(),
            coupon.getDiscountType(),
            scale(coupon.getDiscountValue()),
            scale(coupon.getMinOrderAmount()),
            coupon.getMaxDiscountAmount() == null ? null : scale(coupon.getMaxDiscountAmount()),
            coupon.getExpiresAt()
        );
    }

    private static BigDecimal scale(BigDecimal value) {
        return value == null
            ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            : value.setScale(2, RoundingMode.HALF_UP);
    }

    public record ValidatedCoupon(CouponEntity coupon, BigDecimal discountAmount) {}
}
