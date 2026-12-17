package com.foodfly.service;

import com.foodfly.dto.CustomizationGroupResponse;
import com.foodfly.dto.FoodCategoryRequest;
import com.foodfly.dto.FoodCategoryResponse;
import com.foodfly.dto.FoodItemRequest;
import com.foodfly.dto.FoodItemResponse;
import com.foodfly.dto.PaginationMeta;
import com.foodfly.entity.DietaryType;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryChangeType;
import com.foodfly.entity.InventoryHistoryEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.mapper.RestaurantMapper;
import com.foodfly.repository.FoodCategoryRepository;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.InventoryHistoryRepository;
import com.foodfly.repository.InventoryItemRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Manages restaurant food categories, menu items, pricing validations, and customer menu browsing.
 */
@ApplicationScoped
public class FoodCatalogService {

    @Inject
    EntityManager entityManager;

    @Inject
    RestaurantService restaurantService;

    @Inject
    FoodCategoryRepository foodCategoryRepository;

    @Inject
    FoodItemRepository foodItemRepository;

    @Inject
    InventoryItemRepository inventoryItemRepository;

    @Inject
    InventoryHistoryRepository inventoryHistoryRepository;

    @Inject
    FoodCustomizationService foodCustomizationService;

    @Inject
    com.foodfly.repository.UserAccountRepository userAccountRepository;

    // -------------------------------------------------------------------------
    // Category CRUD
    // -------------------------------------------------------------------------

    public List<FoodCategoryResponse> listOwnerCategories(UserAccountEntity owner, Long restaurantId) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        return foodCategoryRepository.findByRestaurantIdOrdered(restaurant.getId(), false).stream()
            .map(c -> RestaurantMapper.toCategoryResponse(c, foodItemRepository.countByCategoryId(c.getId())))
            .toList();
    }

    @Transactional
    public FoodCategoryResponse createCategory(
        UserAccountEntity owner,
        Long restaurantId,
        FoodCategoryRequest request
    ) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        String name = request.name().trim();
        if (foodCategoryRepository.existsByRestaurantAndNameIgnoreCase(restaurant.getId(), name)) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "A category with this name already exists in your restaurant"
            );
        }

        FoodCategoryEntity entity = new FoodCategoryEntity();
        entity.setRestaurant(restaurant);
        entity.setName(name);
        entity.setDescription(trimToNull(request.description()));
        entity.setImageUrl(trimToNull(request.imageUrl()));
        entity.setDisplayOrder(request.displayOrder());
        entity.setActive(request.active());
        foodCategoryRepository.persist(entity);
        return RestaurantMapper.toCategoryResponse(entity, 0L);
    }

    @Transactional
    public FoodCategoryResponse updateCategory(
        UserAccountEntity owner,
        Long restaurantId,
        Long categoryId,
        FoodCategoryRequest request
    ) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodCategoryEntity category = requireOwnedCategory(restaurant.getId(), categoryId);
        String name = request.name().trim();

        if (foodCategoryRepository.existsByRestaurantAndNameIgnoreCaseAndIdNot(
            restaurant.getId(),
            name,
            categoryId
        )) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.CONFLICT,
                "Another category with this name already exists in your restaurant"
            );
        }

        category.setName(name);
        category.setDescription(trimToNull(request.description()));
        category.setImageUrl(trimToNull(request.imageUrl()));
        category.setDisplayOrder(request.displayOrder());
        category.setActive(request.active());
        foodCategoryRepository.persist(category);
        return RestaurantMapper.toCategoryResponse(category, foodItemRepository.countByCategoryId(category.getId()));
    }

    @Transactional
    public FoodCategoryResponse setCategoryActive(
        UserAccountEntity owner,
        Long restaurantId,
        Long categoryId,
        boolean active
    ) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodCategoryEntity category = requireOwnedCategory(restaurant.getId(), categoryId);
        category.setActive(active);
        foodCategoryRepository.persist(category);
        return RestaurantMapper.toCategoryResponse(category, foodItemRepository.countByCategoryId(category.getId()));
    }

    @Transactional
    public void deleteCategory(
        UserAccountEntity owner,
        Long restaurantId,
        Long categoryId,
        Long reassignToCategoryId
    ) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodCategoryEntity category = requireOwnedCategory(restaurant.getId(), categoryId);

        long itemCount = foodItemRepository.countByCategoryId(category.getId());
        if (itemCount > 0) {
            if (reassignToCategoryId == null) {
                throw new ApiException(
                    Response.Status.CONFLICT,
                    ErrorCode.CONFLICT,
                    "Category contains " + itemCount
                        + " food item(s). Reassign items to another category before deleting."
                );
            }
            if (reassignToCategoryId.equals(category.getId())) {
                throw new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.BAD_REQUEST,
                    "Target reassignment category must differ from the deleted category"
                );
            }
            FoodCategoryEntity targetCategory = requireOwnedCategory(restaurant.getId(), reassignToCategoryId);
            foodItemRepository.reassignCategory(category.getId(), targetCategory.getId());
        }

        foodCategoryRepository.delete(category);
    }

    // -------------------------------------------------------------------------
    // Food Item CRUD
    // -------------------------------------------------------------------------

    @Transactional
    public FoodItemResponse createFoodItem(
        UserAccountEntity owner,
        Long restaurantId,
        FoodItemRequest request
    ) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodCategoryEntity category = requireOwnedCategory(restaurant.getId(), request.categoryId());
        validatePrices(request.price(), request.discountPrice());

        FoodItemEntity food = new FoodItemEntity();
        food.setRestaurant(restaurant);
        applyFoodFields(food, category, request);
        foodItemRepository.persist(food);

        InventoryItemEntity inventory = new InventoryItemEntity();
        inventory.setFoodItem(food);
        inventory.setStockQuantity(request.stockQuantity());
        inventory.setReservedQuantity(0);
        inventory.setLowStockThreshold(request.lowStockThreshold());
        inventory.setTrackInventory(request.trackInventory());
        inventoryItemRepository.persist(inventory);

        if (request.trackInventory() && request.stockQuantity() <= 0) {
            food.setAvailable(false);
            foodItemRepository.persist(food);
        }

        UserAccountEntity managedActor = owner != null && owner.getId() != null
            ? userAccountRepository.findById(owner.getId())
            : null;
        InventoryHistoryEntity history = new InventoryHistoryEntity();
        history.setInventoryItem(inventory);
        history.setFoodItem(food);
        history.setActorUser(managedActor);
        history.setChangeType(InventoryChangeType.INITIAL_STOCK);
        history.setQuantityDelta(request.stockQuantity());
        history.setPreviousQuantity(0);
        history.setNewQuantity(request.stockQuantity());
        history.setNotes("Initial stock created with menu item");
        inventoryHistoryRepository.persist(history);

        return RestaurantMapper.toFoodResponse(food, inventory, List.of());
    }

    @Transactional
    public FoodItemResponse updateFoodItem(
        UserAccountEntity owner,
        Long restaurantId,
        Long foodId,
        FoodItemRequest request
    ) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodItemEntity food = requireOwnedFood(restaurant.getId(), foodId);
        FoodCategoryEntity category = requireOwnedCategory(restaurant.getId(), request.categoryId());
        validatePrices(request.price(), request.discountPrice());

        applyFoodFields(food, category, request);
        foodItemRepository.persist(food);

        InventoryItemEntity inventory = inventoryItemRepository.findByFoodItemId(food.getId())
            .orElseGet(() -> {
                InventoryItemEntity created = new InventoryItemEntity();
                created.setFoodItem(food);
                return created;
            });

        int prevQty = inventory.getStockQuantity();
        inventory.setStockQuantity(request.stockQuantity());
        inventory.setLowStockThreshold(request.lowStockThreshold());
        inventory.setTrackInventory(request.trackInventory());
        inventoryItemRepository.persist(inventory);

        if (prevQty != request.stockQuantity()) {
            UserAccountEntity managedActor = owner != null && owner.getId() != null
                ? userAccountRepository.findById(owner.getId())
                : null;
            InventoryHistoryEntity history = new InventoryHistoryEntity();
            history.setInventoryItem(inventory);
            history.setFoodItem(food);
            history.setActorUser(managedActor);
            history.setChangeType(InventoryChangeType.MANUAL_ADJUSTMENT);
            history.setQuantityDelta(request.stockQuantity() - prevQty);
            history.setPreviousQuantity(prevQty);
            history.setNewQuantity(request.stockQuantity());
            history.setNotes("Updated via food item edit");
            inventoryHistoryRepository.persist(history);
        }

        if (inventory.isOutOfStock()) {
            food.setAvailable(false);
            foodItemRepository.persist(food);
        }

        List<CustomizationGroupResponse> groups = foodCustomizationService.listGroupsForFood(food.getId());
        return RestaurantMapper.toFoodResponse(food, inventory, groups);
    }

    @Transactional
    public FoodItemResponse updateFoodAvailability(
        UserAccountEntity owner,
        Long restaurantId,
        Long foodId,
        boolean available
    ) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodItemEntity food = requireOwnedFood(restaurant.getId(), foodId);
        InventoryItemEntity inventory = inventoryItemRepository.findByFoodItemId(food.getId()).orElse(null);

        if (available && inventory != null && inventory.isOutOfStock()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Cannot mark an out-of-stock item as available. Increase stock quantity first."
            );
        }

        food.setAvailable(available);
        foodItemRepository.persist(food);
        List<CustomizationGroupResponse> groups = foodCustomizationService.listGroupsForFood(food.getId());
        return RestaurantMapper.toFoodResponse(food, inventory, groups);
    }

    @Transactional
    public void deleteFoodItem(UserAccountEntity owner, Long restaurantId, Long foodId) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodItemEntity food = requireOwnedFood(restaurant.getId(), foodId);
        foodItemRepository.delete(food);
    }

    public PagedFoodsResult listOwnerFoods(
        UserAccountEntity owner,
        Long restaurantId,
        int page,
        int size,
        Long categoryId,
        DietaryType dietaryType,
        Boolean availableOnly,
        String search
    ) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);
        return queryRestaurantFoods(restaurantId, page, size, categoryId, dietaryType, availableOnly, search, false);
    }

    public FoodItemResponse getOwnerFoodDetail(UserAccountEntity owner, Long restaurantId, Long foodId) {
        RestaurantEntity restaurant = restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodItemEntity food = requireOwnedFood(restaurant.getId(), foodId);
        InventoryItemEntity inventory = inventoryItemRepository.findByFoodItemId(food.getId()).orElse(null);
        List<CustomizationGroupResponse> groups = foodCustomizationService.listGroupsForFood(food.getId());
        return RestaurantMapper.toFoodResponse(food, inventory, groups);
    }

    // -------------------------------------------------------------------------
    // Customer-Facing Public Menu & Food Details
    // -------------------------------------------------------------------------

    public PagedFoodsResult listPublicMenu(
        Long restaurantId,
        int page,
        int size,
        Long categoryId,
        DietaryType dietaryType,
        Boolean availableOnly,
        String search
    ) {
        restaurantService.requireDiscoverableRestaurant(restaurantId);
        return queryRestaurantFoods(restaurantId, page, size, categoryId, dietaryType, availableOnly, search, true);
    }

    public FoodItemResponse getPublicFoodDetail(Long foodId) {
        FoodItemEntity food = foodItemRepository.findByIdOptional(foodId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food item not found"
            ));
        restaurantService.requireDiscoverableRestaurant(food.getRestaurant().getId());
        if (!food.getCategory().isActive()) {
            throw new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food item is not available"
            );
        }

        InventoryItemEntity inventory = inventoryItemRepository.findByFoodItemId(food.getId()).orElse(null);
        List<CustomizationGroupResponse> groups = foodCustomizationService.listGroupsForFood(food.getId());
        return RestaurantMapper.toFoodResponse(food, inventory, groups);
    }

    public FoodItemEntity requireOwnedFood(Long restaurantId, Long foodId) {
        FoodItemEntity food = foodItemRepository.findByIdOptional(foodId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food item not found"
            ));
        if (!food.getRestaurant().getId().equals(restaurantId)) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "Food item does not belong to the specified restaurant"
            );
        }
        return food;
    }

    private FoodCategoryEntity requireOwnedCategory(Long restaurantId, Long categoryId) {
        FoodCategoryEntity category = foodCategoryRepository.findByIdOptional(categoryId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food category not found"
            ));
        if (!category.getRestaurant().getId().equals(restaurantId)) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "Food category does not belong to the specified restaurant"
            );
        }
        return category;
    }

    private PagedFoodsResult queryRestaurantFoods(
        Long restaurantId,
        int page,
        int size,
        Long categoryId,
        DietaryType dietaryType,
        Boolean availableOnly,
        String search,
        boolean activeCategoriesOnly
    ) {
        StringBuilder where = new StringBuilder(" WHERE f.restaurant.id = :restaurantId ");
        Map<String, Object> params = new HashMap<>();
        params.put("restaurantId", restaurantId);

        if (activeCategoriesOnly) {
            where.append(" AND f.category.active = true ");
        }
        if (categoryId != null) {
            where.append(" AND f.category.id = :categoryId ");
            params.put("categoryId", categoryId);
        }
        if (dietaryType != null) {
            where.append(" AND f.dietaryType = :dietaryType ");
            params.put("dietaryType", dietaryType);
        }
        if (Boolean.TRUE.equals(availableOnly)) {
            where.append(
                " AND f.available = true AND NOT EXISTS ("
                    + "SELECT 1 FROM InventoryItemEntity inv WHERE inv.foodItem = f "
                    + "AND inv.trackInventory = true AND (inv.stockQuantity - inv.reservedQuantity) <= 0"
                    + ") "
            );
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (LOWER(f.name) LIKE :search OR LOWER(f.description) LIKE :search) ");
            params.put("search", "%" + search.trim().toLowerCase(Locale.ROOT) + "%");
        }

        TypedQuery<Long> countQ = entityManager.createQuery(
            "SELECT COUNT(f) FROM FoodItemEntity f" + where,
            Long.class
        );
        params.forEach(countQ::setParameter);
        long total = countQ.getSingleResult();

        TypedQuery<FoodItemEntity> dataQ = entityManager.createQuery(
            "SELECT f FROM FoodItemEntity f JOIN FETCH f.category JOIN FETCH f.restaurant"
                + where
                + " ORDER BY f.category.displayOrder ASC, f.bestseller DESC, f.name ASC",
            FoodItemEntity.class
        );
        params.forEach(dataQ::setParameter);
        dataQ.setFirstResult(page * size);
        dataQ.setMaxResults(size);

        Map<Long, InventoryItemEntity> invByFood = new HashMap<>();
        for (InventoryItemEntity inv : inventoryItemRepository.findByRestaurantId(restaurantId)) {
            invByFood.put(inv.getFoodItem().getId(), inv);
        }

        List<FoodItemResponse> items = dataQ.getResultList().stream()
            .map(f -> RestaurantMapper.toFoodResponse(
                f,
                invByFood.get(f.getId()),
                f.isCustomizationEnabled() ? foodCustomizationService.listGroupsForFood(f.getId()) : null
            ))
            .toList();

        int totalPages = (int) Math.ceil((double) total / size);
        return new PagedFoodsResult(items, new PaginationMeta(page, size, total, totalPages));
    }

    private void validatePrices(BigDecimal price, BigDecimal discountPrice) {
        if (price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Price must be non-negative"
            );
        }
        if (discountPrice != null) {
            if (discountPrice.compareTo(BigDecimal.ZERO) < 0) {
                throw new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Discount price cannot be negative"
                );
            }
            if (discountPrice.compareTo(price) > 0) {
                throw new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Discount price cannot exceed the original price"
                );
            }
        }
    }

    private void applyFoodFields(FoodItemEntity food, FoodCategoryEntity category, FoodItemRequest request) {
        food.setCategory(category);
        food.setName(request.name().trim());
        food.setDescription(request.description().trim());
        food.setImageUrl(trimToNull(request.imageUrl()));
        food.setPrice(request.price());
        food.setDiscountPrice(request.discountPrice());
        food.setDietaryType(request.dietaryType());
        food.setPrepTimeMinutes(request.prepTimeMinutes());
        food.setAvailable(request.available());
        food.setBestseller(request.bestseller());
        food.setFeatured(request.featured());
        food.setCustomizationEnabled(request.customizationEnabled());
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record PagedFoodsResult(List<FoodItemResponse> items, PaginationMeta meta) {}
}
