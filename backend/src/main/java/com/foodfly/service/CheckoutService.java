package com.foodfly.service;

import com.foodfly.config.FoodFlyConfig;
import com.foodfly.dto.AddressResponse;
import com.foodfly.dto.CartDtos.CartItemView;
import com.foodfly.dto.CartDtos.CartResponse;
import com.foodfly.dto.CheckoutDtos.BillSummaryView;
import com.foodfly.dto.CheckoutDtos.CheckoutQuoteRequest;
import com.foodfly.dto.CheckoutDtos.CheckoutQuoteResponse;
import com.foodfly.dto.CheckoutDtos.CouponSummaryView;
import com.foodfly.dto.CheckoutDtos.TaxBreakdownItem;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.repository.RestaurantRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Computes authoritative checkout quotes, delivery fees, CGST/SGST tax breakdown, and validations.
 */
@ApplicationScoped
public class CheckoutService {

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    @Inject
    CartService cartService;

    @Inject
    CouponService couponService;

    @Inject
    CustomerAddressService addressService;

    @Inject
    RestaurantRepository restaurantRepository;

    @Inject
    FoodFlyConfig foodFlyConfig;

    @Inject
    LoyaltyService loyaltyService;

    @Transactional
    public CheckoutQuoteResponse quoteCheckout(UserAccountEntity customer, CheckoutQuoteRequest request) {
        CartResponse cart = cartService.getCart(customer);
        List<AddressResponse> addresses = addressService.listMyAddresses(customer);

        AddressResponse selectedAddress = resolveSelectedAddress(customer, addresses, request == null ? null : request.addressId());
        List<String> validationMessages = new ArrayList<>();

        if (cart.items().isEmpty() || cart.restaurant() == null) {
            validationMessages.add("Your cart is empty.");
        }
        if (selectedAddress == null) {
            validationMessages.add("Please select or add a delivery address.");
        }

        RestaurantEntity restaurant = cart.restaurant() == null
            ? null
            : restaurantRepository.findByIdOptional(cart.restaurant().id()).orElse(null);

        if (cart.restaurant() != null) {
            if (!cart.restaurant().active()) {
                validationMessages.add("Restaurant is currently unavailable.");
            } else if (!cart.restaurant().open()) {
                validationMessages.add("Restaurant is currently closed for orders.");
            }
            if (cart.hasUnavailableItems()) {
                validationMessages.add("Some items in your cart are unavailable or exceed stock.");
            }
        }

        String couponCode = request != null && request.couponCode() != null
            ? request.couponCode().trim()
            : cart.appliedCouponCode();

        CouponSummaryView appliedCoupon = null;
        BigDecimal couponDiscount = scale(BigDecimal.ZERO);

        if (couponCode != null && !couponCode.isBlank() && !cart.items().isEmpty() && restaurant != null) {
            try {
                CouponService.ValidatedCoupon validated = couponService.validateCouponForSubtotal(
                    customer,
                    restaurant,
                    couponCode,
                    cart.subtotalAmount()
                );
                appliedCoupon = CouponService.toSummaryView(validated.coupon());
                couponDiscount = validated.discountAmount();
            } catch (ApiException ex) {
                validationMessages.add(ex.getMessage());
            }
        }

        List<CouponSummaryView> availableCoupons = couponService.listAvailableCoupons(
            restaurant == null ? null : restaurant.getId()
        );

        int requestedPoints = request != null && request.redeemPoints() != null ? request.redeemPoints() : 0;
        BillSummaryView bill = calculateBill(customer, cart, couponDiscount, requestedPoints, validationMessages);

        return new CheckoutQuoteResponse(
            validationMessages.isEmpty(),
            validationMessages,
            cart.restaurant(),
            selectedAddress,
            cart.items(),
            appliedCoupon,
            availableCoupons,
            bill
        );
    }

    private AddressResponse resolveSelectedAddress(
        UserAccountEntity customer,
        List<AddressResponse> addresses,
        Long requestedAddressId
    ) {
        if (requestedAddressId != null) {
            return addressService.getMyAddress(customer, requestedAddressId);
        }
        return addresses.stream()
            .filter(AddressResponse::defaultAddress)
            .findFirst()
            .orElse(addresses.isEmpty() ? null : addresses.get(0));
    }

    private BillSummaryView calculateBill(
        UserAccountEntity customer,
        CartResponse cart,
        BigDecimal couponDiscount,
        int requestedPoints,
        List<String> validationMessages
    ) {
        if (cart.items().isEmpty()) {
            BigDecimal zero = scale(BigDecimal.ZERO);
            BigDecimal threshold = scale(foodFlyConfig.checkout().freeDeliveryThreshold());
            return new BillSummaryView(
                zero,
                zero,
                zero,
                zero,
                zero,
                0,
                0,
                0,
                zero,
                zero,
                zero,
                zero,
                List.of(
                    new TaxBreakdownItem("CGST", scale(foodFlyConfig.checkout().cgstRatePercent()), zero),
                    new TaxBreakdownItem("SGST", scale(foodFlyConfig.checkout().sgstRatePercent()), zero)
                ),
                zero,
                zero,
                false,
                threshold
            );
        }

        BigDecimal itemSubtotal = scale(cart.originalItemsTotal());
        BigDecimal itemDiscount = scale(cart.itemDiscountTotal());
        BigDecimal customizationTotal = scale(
            cart.items().stream()
                .map(i -> i.customizationTotalPerUnit().multiply(BigDecimal.valueOf(i.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
        );
        BigDecimal netItemSubtotal = scale(cart.subtotalAmount());
        BigDecimal safeCouponDiscount = scale(couponDiscount).min(netItemSubtotal);
        BigDecimal subtotalAfterCoupon = netItemSubtotal.subtract(safeCouponDiscount).max(BigDecimal.ZERO);

        LoyaltyService.RedemptionCalculation loyaltyCalc = loyaltyService.previewRedemption(
            customer,
            requestedPoints,
            subtotalAfterCoupon
        );
        if (loyaltyCalc.validationError() != null) {
            validationMessages.add(loyaltyCalc.validationError());
        }
        BigDecimal safeLoyaltyDiscount = scale(loyaltyCalc.discountAmount()).min(subtotalAfterCoupon);

        BigDecimal freeThreshold = scale(foodFlyConfig.checkout().freeDeliveryThreshold());
        boolean freeDeliveryApplied = netItemSubtotal.compareTo(freeThreshold) >= 0;
        BigDecimal deliveryFee = freeDeliveryApplied
            ? scale(BigDecimal.ZERO)
            : scale(foodFlyConfig.checkout().baseDeliveryFee());
        BigDecimal packagingFee = scale(foodFlyConfig.checkout().packagingFee());

        BigDecimal taxableAmount = scale(
            subtotalAfterCoupon
                .subtract(safeLoyaltyDiscount)
                .add(packagingFee)
                .max(BigDecimal.ZERO)
        );

        BigDecimal cgstRate = scale(foodFlyConfig.checkout().cgstRatePercent());
        BigDecimal sgstRate = scale(foodFlyConfig.checkout().sgstRatePercent());
        BigDecimal cgstAmount = taxableAmount.multiply(cgstRate).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal sgstAmount = taxableAmount.multiply(sgstRate).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal totalTax = scale(cgstAmount.add(sgstAmount));

        BigDecimal finalPayable = scale(
            subtotalAfterCoupon
                .subtract(safeLoyaltyDiscount)
                .add(deliveryFee)
                .add(packagingFee)
                .add(totalTax)
                .max(BigDecimal.ZERO)
        );

        return new BillSummaryView(
            itemSubtotal,
            itemDiscount,
            customizationTotal,
            netItemSubtotal,
            safeCouponDiscount,
            loyaltyCalc.availablePoints(),
            loyaltyCalc.maxRedeemablePoints(),
            loyaltyCalc.approvedPoints(),
            safeLoyaltyDiscount,
            deliveryFee,
            packagingFee,
            taxableAmount,
            List.of(
                new TaxBreakdownItem("CGST", cgstRate, cgstAmount),
                new TaxBreakdownItem("SGST", sgstRate, sgstAmount)
            ),
            totalTax,
            finalPayable,
            freeDeliveryApplied,
            freeThreshold
        );
    }

    private static BigDecimal scale(BigDecimal value) {
        return value == null
            ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            : value.setScale(2, RoundingMode.HALF_UP);
    }
}
