package com.foodfly.service;

import com.foodfly.dto.CartDtos.AddCartItemRequest;
import com.foodfly.dto.CartDtos.CartCustomizationView;
import com.foodfly.dto.CartDtos.CartItemView;
import com.foodfly.dto.CartDtos.CartResponse;
import com.foodfly.dto.CartDtos.CartRestaurantSummary;
import com.foodfly.dto.CartDtos.UpdateCartItemRequest;
import com.foodfly.dto.PriceQuoteRequest;
import com.foodfly.dto.PriceQuoteRequest.PriceQuoteResponse;
import com.foodfly.dto.PriceQuoteRequest.PriceQuoteResponse.SelectedOptionSummary;
import com.foodfly.entity.CartEntity;
import com.foodfly.entity.CartItemCustomizationEntity;
import com.foodfly.entity.CartItemEntity;
import com.foodfly.entity.FoodCustomizationOptionEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.CartItemCustomizationRepository;
import com.foodfly.repository.CartItemRepository;
import com.foodfly.repository.CartRepository;
import com.foodfly.repository.FoodCustomizationOptionRepository;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.InventoryItemRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Manages persistent single-restaurant customer shopping carts and real-time item validation.
 */
@ApplicationScoped
public class CartService {

    private static final int MAX_ITEM_QUANTITY = 50;

    @Inject
    CartRepository cartRepository;

    @Inject
    CartItemRepository cartItemRepository;

    @Inject
    CartItemCustomizationRepository cartItemCustomizationRepository;

    @Inject
    FoodItemRepository foodItemRepository;

    @Inject
    FoodCustomizationOptionRepository optionRepository;

    @Inject
    InventoryItemRepository inventoryItemRepository;

    @Inject
    FoodCustomizationService foodCustomizationService;

    @Inject
    CouponService couponService;

    @Transactional
    public CartResponse getCart(UserAccountEntity customer) {
        Optional<CartEntity> cartOpt = cartRepository.findByUserId(customer.getId());
        if (cartOpt.isEmpty()) {
            return emptyCartResponse();
        }
        return buildCartResponse(cartOpt.get());
    }

    @Transactional
    public CartResponse addItem(UserAccountEntity customer, AddCartItemRequest request) {
        FoodItemEntity food = foodItemRepository.findByIdOptional(request.foodItemId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food item not found"
            ));

        CartEntity cart = getOrCreateCart(customer);
        List<CartItemEntity> existingItems = cartItemRepository.findByCartIdOrdered(cart.getId());

        if (!existingItems.isEmpty()
            && cart.getRestaurant() != null
            && !cart.getRestaurant().getId().equals(food.getRestaurant().getId())) {
            if (!Boolean.TRUE.equals(request.replaceExistingCart())) {
                throw new ApiException(
                    Response.Status.CONFLICT,
                    ErrorCode.CONFLICT,
                    "Your cart contains items from "
                        + cart.getRestaurant().getName()
                        + ". Replace your cart to add items from "
                        + food.getRestaurant().getName()
                        + "."
                );
            }
            clearCartItemsInternal(cart);
        }

        List<Long> normalizedOptionIds = normalizeOptionIds(request.selectedOptionIds());
        String signature = toSignature(normalizedOptionIds);

        Optional<CartItemEntity> matchingItemOpt = cartItemRepository.findByCartFoodAndSignature(
            cart.getId(),
            food.getId(),
            signature
        );

        int targetQuantity = matchingItemOpt
            .map(existing -> existing.getQuantity() + request.quantity())
            .orElse(request.quantity());

        if (targetQuantity > MAX_ITEM_QUANTITY) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Quantity for a single item cannot exceed " + MAX_ITEM_QUANTITY
            );
        }

        PriceQuoteResponse quote = foodCustomizationService.calculatePriceQuote(
            food.getId(),
            new PriceQuoteRequest(normalizedOptionIds, targetQuantity)
        );

        cart.setRestaurant(food.getRestaurant());

        if (matchingItemOpt.isPresent()) {
            CartItemEntity existing = matchingItemOpt.get();
            existing.setQuantity(targetQuantity);
        } else {
            CartItemEntity newItem = new CartItemEntity();
            newItem.setCart(cart);
            newItem.setFoodItem(food);
            newItem.setQuantity(targetQuantity);
            newItem.setSelectionSignature(signature);
            cartItemRepository.persist(newItem);
            persistCustomizations(newItem, quote.selectedOptions());
        }

        return buildCartResponse(cart);
    }

    @Transactional
    public CartResponse updateItem(
        UserAccountEntity customer,
        Long cartItemId,
        UpdateCartItemRequest request
    ) {
        CartItemEntity item = requireOwnedCartItem(customer, cartItemId);
        CartEntity cart = item.getCart();

        List<Long> optionIds = request.selectedOptionIds() != null
            ? normalizeOptionIds(request.selectedOptionIds())
            : cartItemCustomizationRepository.findByCartItemId(item.getId()).stream()
                .map(cc -> cc.getOption().getId())
                .sorted()
                .toList();

        String newSignature = toSignature(optionIds);
        FoodItemEntity food = item.getFoodItem();

        Optional<CartItemEntity> duplicateOpt = cartItemRepository.findByCartFoodAndSignature(
            cart.getId(),
            food.getId(),
            newSignature
        );

        if (duplicateOpt.isPresent() && !duplicateOpt.get().getId().equals(item.getId())) {
            CartItemEntity duplicate = duplicateOpt.get();
            int mergedQuantity = duplicate.getQuantity() + request.quantity();
            if (mergedQuantity > MAX_ITEM_QUANTITY) {
                throw new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Quantity for a single item cannot exceed " + MAX_ITEM_QUANTITY
                );
            }
            foodCustomizationService.calculatePriceQuote(
                food.getId(),
                new PriceQuoteRequest(optionIds, mergedQuantity)
            );
            duplicate.setQuantity(mergedQuantity);
            cartItemCustomizationRepository.deleteByCartItemId(item.getId());
            cartItemRepository.delete(item);
        } else {
            PriceQuoteResponse quote = foodCustomizationService.calculatePriceQuote(
                food.getId(),
                new PriceQuoteRequest(optionIds, request.quantity())
            );
            item.setQuantity(request.quantity());
            if (!newSignature.equals(item.getSelectionSignature())) {
                item.setSelectionSignature(newSignature);
                cartItemCustomizationRepository.deleteByCartItemId(item.getId());
                cartItemCustomizationRepository.flush();
                persistCustomizations(item, quote.selectedOptions());
            }
        }

        return buildCartResponse(cart);
    }

    @Transactional
    public CartResponse removeItem(UserAccountEntity customer, Long cartItemId) {
        CartItemEntity item = requireOwnedCartItem(customer, cartItemId);
        CartEntity cart = item.getCart();

        cartItemCustomizationRepository.deleteByCartItemId(item.getId());
        cartItemRepository.delete(item);
        cartItemRepository.flush();

        if (cartItemRepository.findByCartIdOrdered(cart.getId()).isEmpty()) {
            cart.setRestaurant(null);
            cart.setAppliedCouponCode(null);
        }

        return buildCartResponse(cart);
    }

    @Transactional
    public CartResponse clearCart(UserAccountEntity customer) {
        Optional<CartEntity> cartOpt = cartRepository.findByUserId(customer.getId());
        if (cartOpt.isEmpty()) {
            return emptyCartResponse();
        }
        CartEntity cart = cartOpt.get();
        clearCartItemsInternal(cart);
        return buildCartResponse(cart);
    }

    @Transactional
    public CartResponse applyCoupon(UserAccountEntity customer, String rawCouponCode) {
        CartEntity cart = cartRepository.findByUserId(customer.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Add items to your cart before applying a coupon"
            ));

        if (rawCouponCode == null || rawCouponCode.isBlank()) {
            cart.setAppliedCouponCode(null);
            return buildCartResponse(cart);
        }

        CartResponse snapshot = buildCartResponse(cart);
        if (snapshot.items().isEmpty() || cart.getRestaurant() == null) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Add items to your cart before applying a coupon"
            );
        }

        CouponService.ValidatedCoupon validated = couponService.validateCouponForSubtotal(
            customer,
            cart.getRestaurant(),
            rawCouponCode,
            snapshot.subtotalAmount()
        );
        cart.setAppliedCouponCode(validated.coupon().getCode());
        return buildCartResponse(cart);
    }

    @Transactional
    public void clearCartAfterVerifiedOrder(UserAccountEntity customer) {
        cartRepository.findByUserId(customer.getId()).ifPresent(this::clearCartItemsInternal);
    }

    public CartResponse buildCartResponse(CartEntity cart) {
        List<CartItemEntity> items = cartItemRepository.findByCartIdOrdered(cart.getId());
        if (items.isEmpty()) {
            if (cart.getRestaurant() != null || cart.getAppliedCouponCode() != null) {
                cart.setRestaurant(null);
                cart.setAppliedCouponCode(null);
            }
            return emptyCartResponse(cart.getId(), cart.getUpdatedAt());
        }

        RestaurantEntity restaurant = cart.getRestaurant() != null
            ? cart.getRestaurant()
            : items.get(0).getFoodItem().getRestaurant();

        CartRestaurantSummary restaurantSummary = new CartRestaurantSummary(
            restaurant.getId(),
            restaurant.getName(),
            restaurant.getLocality(),
            restaurant.getLogoUrl(),
            restaurant.isOpen(),
            restaurant.isActive() && restaurant.getApprovalStatus() == RestaurantApprovalStatus.APPROVED,
            scale(restaurant.getMinimumOrderAmount()),
            restaurant.getEstimatedPrepMinutes()
        );

        List<CartItemView> itemViews = new ArrayList<>();
        int totalItemsCount = 0;
        BigDecimal originalItemsTotal = BigDecimal.ZERO;
        BigDecimal itemDiscountTotal = BigDecimal.ZERO;
        BigDecimal subtotalAmount = BigDecimal.ZERO;
        boolean hasUnavailableItems = false;

        for (CartItemEntity item : items) {
            FoodItemEntity food = item.getFoodItem();
            List<CartItemCustomizationEntity> customizations = cartItemCustomizationRepository.findByCartItemId(item.getId());

            BigDecimal customizationPerUnit = BigDecimal.ZERO;
            List<CartCustomizationView> customizationViews = new ArrayList<>();
            boolean optionUnavailable = false;
            String unavailableReason = null;

            for (CartItemCustomizationEntity cc : customizations) {
                FoodCustomizationOptionEntity opt = cc.getOption();
                BigDecimal additionalPrice = scale(opt.getAdditionalPrice());
                customizationPerUnit = customizationPerUnit.add(additionalPrice);
                customizationViews.add(new CartCustomizationView(
                    opt.getId(),
                    opt.getGroup().getName(),
                    opt.getName(),
                    additionalPrice
                ));
                if (!opt.isAvailable()) {
                    optionUnavailable = true;
                    unavailableReason = "Option '" + opt.getName() + "' is currently unavailable";
                }
            }

            InventoryItemEntity inventory = inventoryItemRepository.findByFoodItemId(food.getId()).orElse(null);
            boolean trackInventory = inventory != null && inventory.isTrackInventory();
            int availableStock = inventory == null ? 0 : Math.max(0, inventory.getStockQuantity() - inventory.getReservedQuantity());

            boolean orderable = true;
            if (!restaurant.isActive() || restaurant.getApprovalStatus() != RestaurantApprovalStatus.APPROVED) {
                orderable = false;
                unavailableReason = "Restaurant is currently unavailable";
            } else if (!restaurant.isOpen()) {
                orderable = false;
                unavailableReason = "Restaurant is currently closed";
            } else if (!food.isAvailable() || !food.getCategory().isActive()) {
                orderable = false;
                unavailableReason = "This dish is currently unavailable";
            } else if (optionUnavailable) {
                orderable = false;
            } else if (trackInventory && availableStock < item.getQuantity()) {
                orderable = false;
                unavailableReason = availableStock <= 0
                    ? "Out of stock"
                    : "Only " + availableStock + " left in stock";
            }

            if (!orderable) {
                hasUnavailableItems = true;
            }

            BigDecimal originalPrice = scale(food.getPrice());
            BigDecimal effectiveBasePrice = scale(food.getEffectivePrice());
            BigDecimal unitPrice = scale(effectiveBasePrice.add(customizationPerUnit));
            BigDecimal lineTotal = scale(unitPrice.multiply(BigDecimal.valueOf(item.getQuantity())));

            BigDecimal lineOriginal = scale(originalPrice.multiply(BigDecimal.valueOf(item.getQuantity())));
            BigDecimal lineBaseEffective = scale(effectiveBasePrice.multiply(BigDecimal.valueOf(item.getQuantity())));

            totalItemsCount += item.getQuantity();
            originalItemsTotal = originalItemsTotal.add(lineOriginal);
            itemDiscountTotal = itemDiscountTotal.add(lineOriginal.subtract(lineBaseEffective).max(BigDecimal.ZERO));
            subtotalAmount = subtotalAmount.add(lineTotal);

            itemViews.add(new CartItemView(
                item.getId(),
                food.getId(),
                food.getName(),
                food.getImageUrl(),
                food.getDietaryType(),
                originalPrice,
                effectiveBasePrice,
                scale(customizationPerUnit),
                unitPrice,
                item.getQuantity(),
                lineTotal,
                orderable,
                unavailableReason,
                availableStock,
                trackInventory,
                customizationViews
            ));
        }

        return new CartResponse(
            cart.getId(),
            restaurantSummary,
            itemViews,
            totalItemsCount,
            scale(originalItemsTotal),
            scale(itemDiscountTotal),
            scale(subtotalAmount),
            cart.getAppliedCouponCode(),
            hasUnavailableItems,
            cart.getUpdatedAt()
        );
    }

    private CartEntity getOrCreateCart(UserAccountEntity customer) {
        return cartRepository.findByUserId(customer.getId())
            .orElseGet(() -> {
                CartEntity created = new CartEntity();
                created.setUser(customer);
                cartRepository.persist(created);
                return created;
            });
    }

    private CartItemEntity requireOwnedCartItem(UserAccountEntity customer, Long cartItemId) {
        CartItemEntity item = cartItemRepository.findByIdOptional(cartItemId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Cart item not found"
            ));
        if (!item.getCart().getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to modify this cart item"
            );
        }
        return item;
    }

    private void clearCartItemsInternal(CartEntity cart) {
        List<CartItemEntity> items = cartItemRepository.findByCartIdOrdered(cart.getId());
        for (CartItemEntity item : items) {
            cartItemCustomizationRepository.deleteByCartItemId(item.getId());
        }
        cartItemRepository.deleteByCartId(cart.getId());
        cartItemRepository.flush();
        cart.setRestaurant(null);
        cart.setAppliedCouponCode(null);
    }

    private void persistCustomizations(CartItemEntity cartItem, List<SelectedOptionSummary> selectedOptions) {
        if (selectedOptions == null || selectedOptions.isEmpty()) {
            return;
        }
        for (SelectedOptionSummary summary : selectedOptions) {
            FoodCustomizationOptionEntity option = optionRepository.findByIdOptional(summary.optionId())
                .orElseThrow(() -> new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Selected customization option not found"
                ));
            CartItemCustomizationEntity link = new CartItemCustomizationEntity();
            link.setCartItem(cartItem);
            link.setOption(option);
            cartItemCustomizationRepository.persist(link);
        }
    }

    private static List<Long> normalizeOptionIds(List<Long> optionIds) {
        if (optionIds == null || optionIds.isEmpty()) {
            return Collections.emptyList();
        }
        return optionIds.stream()
            .filter(id -> id != null && id > 0)
            .distinct()
            .sorted(Comparator.naturalOrder())
            .toList();
    }

    private static String toSignature(List<Long> sortedOptionIds) {
        if (sortedOptionIds == null || sortedOptionIds.isEmpty()) {
            return "";
        }
        return sortedOptionIds.stream()
            .map(String::valueOf)
            .collect(Collectors.joining(","));
    }

    private static CartResponse emptyCartResponse() {
        return emptyCartResponse(null, null);
    }

    private static CartResponse emptyCartResponse(Long cartId, java.time.Instant updatedAt) {
        return new CartResponse(
            cartId,
            null,
            List.of(),
            0,
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
            null,
            false,
            updatedAt
        );
    }

    private static BigDecimal scale(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
