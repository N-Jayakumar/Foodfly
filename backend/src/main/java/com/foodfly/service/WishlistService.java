package com.foodfly.service;

import com.foodfly.dto.WishlistItemResponse;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.WishlistItemEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.InventoryItemRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.WishlistItemRepository;
import com.foodfly.security.RoleConstants;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.util.List;

/**
 * Manages persisted customer wishlist entries, enforcing duplicate prevention and ownership.
 */
@ApplicationScoped
public class WishlistService {

    @Inject
    WishlistItemRepository wishlistItemRepository;

    @Inject
    FoodItemRepository foodItemRepository;

    @Inject
    InventoryItemRepository inventoryItemRepository;

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    AuditService auditService;

    public List<WishlistItemResponse> listMyWishlist(UserAccountEntity customer) {
        return wishlistItemRepository.findByUserIdOrdered(customer.getId()).stream()
            .map(this::toWishlistResponse)
            .toList();
    }

    @Transactional
    public WishlistItemResponse addToWishlist(UserAccountEntity customer, Long foodId, String ipAddress) {
        UserAccountEntity managedCustomer = userAccountRepository.findByIdOptional(customer.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.UNAUTHORIZED,
                "Customer account not found"
            ));

        FoodItemEntity food = foodItemRepository.findByIdOptional(foodId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food item not found"
            ));

        RestaurantEntity restaurant = food.getRestaurant();
        if (restaurant.getApprovalStatus() != RestaurantApprovalStatus.APPROVED
            || !restaurant.isActive()
            || !food.getCategory().isActive()) {
            throw new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food item is not available"
            );
        }

        if (wishlistItemRepository.existsByUserIdAndFoodItemId(managedCustomer.getId(), food.getId())) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Food item is already in your wishlist"
            );
        }

        WishlistItemEntity entity = new WishlistItemEntity();
        entity.setUser(managedCustomer);
        entity.setFoodItem(food);
        wishlistItemRepository.persist(entity);

        auditService.record(
            managedCustomer,
            RoleConstants.CUSTOMER,
            "WISHLIST_ITEM_ADDED",
            "FOOD_ITEM",
            food.getId().toString(),
            ipAddress,
            null
        );

        return toWishlistResponse(entity);
    }

    @Transactional
    public void removeFromWishlistByFoodId(UserAccountEntity customer, Long foodId, String ipAddress) {
        WishlistItemEntity entity = wishlistItemRepository
            .findByUserIdAndFoodItemId(customer.getId(), foodId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Wishlist item not found"
            ));

        wishlistItemRepository.delete(entity);

        auditService.record(
            customer,
            RoleConstants.CUSTOMER,
            "WISHLIST_ITEM_REMOVED",
            "FOOD_ITEM",
            foodId.toString(),
            ipAddress,
            null
        );
    }

    @Transactional
    public void removeWishlistEntryById(UserAccountEntity customer, Long wishlistItemId, String ipAddress) {
        WishlistItemEntity entity = wishlistItemRepository.findByIdOptional(wishlistItemId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Wishlist item not found"
            ));

        if (!entity.getUser().getId().equals(customer.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to remove this wishlist item"
            );
        }

        Long foodId = entity.getFoodItem().getId();
        wishlistItemRepository.delete(entity);

        auditService.record(
            customer,
            RoleConstants.CUSTOMER,
            "WISHLIST_ITEM_REMOVED",
            "FOOD_ITEM",
            foodId.toString(),
            ipAddress,
            null
        );
    }

    private WishlistItemResponse toWishlistResponse(WishlistItemEntity entry) {
        FoodItemEntity food = entry.getFoodItem();
        RestaurantEntity restaurant = food.getRestaurant();
        InventoryItemEntity inv = inventoryItemRepository.findByFoodItemId(food.getId()).orElse(null);

        boolean restaurantApproved = restaurant.getApprovalStatus() == RestaurantApprovalStatus.APPROVED;
        boolean restaurantActive = restaurant.isActive();
        boolean restaurantOpen = restaurant.isOpen();
        boolean trackInv = inv == null || inv.isTrackInventory();
        int availableStock = inv != null ? inv.getAvailableQuantity() : 0;

        String unavailableReason = resolveUnavailableReason(
            restaurantApproved,
            restaurantActive,
            restaurantOpen,
            food.getCategory().isActive(),
            food.isAvailable(),
            trackInv,
            availableStock
        );

        boolean orderable = restaurantApproved
            && restaurantActive
            && food.getCategory().isActive()
            && food.isAvailable()
            && (!trackInv || availableStock > 0);

        return new WishlistItemResponse(
            entry.getId(),
            food.getId(),
            restaurant.getId(),
            restaurant.getName(),
            restaurant.getLocality(),
            restaurantOpen,
            restaurantActive,
            restaurantApproved,
            food.getCategory().getId(),
            food.getCategory().getName(),
            food.getName(),
            food.getDescription(),
            food.getImageUrl(),
            food.getPrice(),
            food.getDiscountPrice(),
            food.getEffectivePrice(),
            food.getDietaryType(),
            food.getPrepTimeMinutes(),
            food.isAvailable(),
            orderable,
            unavailableReason,
            food.isCustomizationEnabled(),
            availableStock,
            trackInv,
            entry.getCreatedAt()
        );
    }

    private String resolveUnavailableReason(
        boolean restaurantApproved,
        boolean restaurantActive,
        boolean restaurantOpen,
        boolean categoryActive,
        boolean foodAvailable,
        boolean trackInventory,
        int availableStock
    ) {
        if (!restaurantApproved || !restaurantActive) {
            return "Restaurant is currently unavailable";
        }
        if (!categoryActive) {
            return "Menu category is currently unavailable";
        }
        if (!foodAvailable) {
            return "Dish is currently marked unavailable";
        }
        if (trackInventory && availableStock <= 0) {
            return "Currently out of stock";
        }
        if (!restaurantOpen) {
            return "Restaurant is currently closed";
        }
        return null;
    }
}
