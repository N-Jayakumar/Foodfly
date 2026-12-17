package com.foodfly.mapper;

import com.foodfly.dto.CustomizationGroupResponse;
import com.foodfly.dto.CustomizationGroupResponse.CustomizationOptionResponse;
import com.foodfly.dto.FoodCategoryResponse;
import com.foodfly.dto.FoodItemResponse;
import com.foodfly.dto.InventoryAdjustRequest.InventoryHistoryResponse;
import com.foodfly.dto.InventoryAdjustRequest.InventoryItemResponse;
import com.foodfly.dto.RestaurantResponse;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodCustomizationGroupEntity;
import com.foodfly.entity.FoodCustomizationOptionEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryHistoryEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.RestaurantEntity;
import java.util.Arrays;
import java.util.List;

/**
 * Domain mappers for Phase 3 restaurants, categories, foods, customizations, and inventory.
 */
public final class RestaurantMapper {

    private RestaurantMapper() {
    }

    public static RestaurantResponse toRestaurantResponse(RestaurantEntity entity, String ownerName) {
        List<String> cuisines = entity.getCuisineCategories() == null
            ? List.of()
            : Arrays.stream(entity.getCuisineCategories().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

        return new RestaurantResponse(
            entity.getId(),
            entity.getOwner().getId(),
            ownerName,
            entity.getSlug(),
            entity.getName(),
            entity.getDescription(),
            entity.getLogoUrl(),
            entity.getCoverImageUrl(),
            entity.getContactPhone(),
            entity.getContactEmail(),
            entity.getAddressLine(),
            entity.getLocality(),
            entity.getCity(),
            entity.getState(),
            entity.getPostalCode(),
            entity.getLatitude(),
            entity.getLongitude(),
            cuisines,
            entity.getOpeningTime(),
            entity.getClosingTime(),
            entity.getEstimatedPrepMinutes(),
            entity.getMinimumOrderAmount(),
            entity.isOpen(),
            entity.isActive(),
            entity.getApprovalStatus(),
            entity.getVerificationNotes(),
            entity.getRatingAvg(),
            entity.getServiceZone() != null ? entity.getServiceZone().getCode() : null,
            entity.getCreatedAt(),
            entity.getUpdatedAt()
        );
    }

    public static FoodCategoryResponse toCategoryResponse(FoodCategoryEntity entity, long itemCount) {
        return new FoodCategoryResponse(
            entity.getId(),
            entity.getRestaurant().getId(),
            entity.getName(),
            entity.getDescription(),
            entity.getImageUrl(),
            entity.getDisplayOrder(),
            entity.isActive(),
            itemCount,
            entity.getCreatedAt(),
            entity.getUpdatedAt()
        );
    }

    public static FoodItemResponse toFoodResponse(
        FoodItemEntity entity,
        InventoryItemEntity inventory,
        List<CustomizationGroupResponse> groups
    ) {
        int stockQty = inventory != null ? inventory.getStockQuantity() : 0;
        int availableStock = inventory != null ? inventory.getAvailableQuantity() : 0;
        int threshold = inventory != null ? inventory.getLowStockThreshold() : 5;
        boolean trackInv = inventory == null || inventory.isTrackInventory();
        boolean lowStock = inventory != null && inventory.isLowStock();
        boolean outOfStock = inventory != null && inventory.isOutOfStock();
        boolean orderable = entity.isAvailable()
            && entity.getCategory().isActive()
            && (!trackInv || availableStock > 0);

        return new FoodItemResponse(
            entity.getId(),
            entity.getRestaurant().getId(),
            entity.getRestaurant().getName(),
            entity.getCategory().getId(),
            entity.getCategory().getName(),
            entity.getName(),
            entity.getDescription(),
            entity.getImageUrl(),
            entity.getPrice(),
            entity.getDiscountPrice(),
            entity.getEffectivePrice(),
            entity.getDietaryType(),
            entity.getPrepTimeMinutes(),
            entity.isAvailable(),
            orderable,
            entity.isBestseller(),
            entity.isFeatured(),
            entity.isCustomizationEnabled(),
            stockQty,
            availableStock,
            threshold,
            trackInv,
            lowStock,
            outOfStock,
            groups,
            entity.getCreatedAt(),
            entity.getUpdatedAt()
        );
    }

    public static CustomizationGroupResponse toCustomizationGroupResponse(
        FoodCustomizationGroupEntity group,
        List<FoodCustomizationOptionEntity> options
    ) {
        List<CustomizationOptionResponse> optionDtos = options.stream()
            .map(o -> new CustomizationOptionResponse(
                o.getId(),
                o.getName(),
                o.getAdditionalPrice(),
                o.isDefaultOption(),
                o.isAvailable(),
                o.getDisplayOrder()
            ))
            .toList();

        return new CustomizationGroupResponse(
            group.getId(),
            group.getFoodItem().getId(),
            group.getName(),
            group.isRequired(),
            group.getMinSelections(),
            group.getMaxSelections(),
            group.getDisplayOrder(),
            optionDtos
        );
    }

    public static InventoryItemResponse toInventoryItemResponse(InventoryItemEntity entity) {
        return new InventoryItemResponse(
            entity.getId(),
            entity.getFoodItem().getId(),
            entity.getFoodItem().getName(),
            entity.getStockQuantity(),
            entity.getReservedQuantity(),
            entity.getAvailableQuantity(),
            entity.getLowStockThreshold(),
            entity.isTrackInventory(),
            entity.isLowStock(),
            entity.isOutOfStock(),
            entity.getFoodItem().isAvailable(),
            entity.getUpdatedAt()
        );
    }

    public static InventoryHistoryResponse toInventoryHistoryResponse(InventoryHistoryEntity entity) {
        return new InventoryHistoryResponse(
            entity.getId(),
            entity.getFoodItem().getId(),
            entity.getFoodItem().getName(),
            entity.getChangeType(),
            entity.getQuantityDelta(),
            entity.getPreviousQuantity(),
            entity.getNewQuantity(),
            entity.getIdempotencyKey(),
            entity.getReferenceId(),
            entity.getNotes(),
            entity.getCreatedAt()
        );
    }
}
