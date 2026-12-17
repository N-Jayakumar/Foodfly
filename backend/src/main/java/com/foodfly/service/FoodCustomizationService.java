package com.foodfly.service;

import com.foodfly.dto.CustomizationGroupRequest;
import com.foodfly.dto.CustomizationGroupRequest.CustomizationOptionRequest;
import com.foodfly.dto.CustomizationGroupResponse;
import com.foodfly.dto.PriceQuoteRequest;
import com.foodfly.dto.PriceQuoteRequest.PriceQuoteResponse;
import com.foodfly.dto.PriceQuoteRequest.PriceQuoteResponse.SelectedOptionSummary;
import com.foodfly.entity.FoodCustomizationGroupEntity;
import com.foodfly.entity.FoodCustomizationOptionEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.mapper.RestaurantMapper;
import com.foodfly.repository.FoodCustomizationGroupRepository;
import com.foodfly.repository.FoodCustomizationOptionRepository;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.InventoryItemRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Manages food customization groups/options and authoritative backend price calculations.
 */
@ApplicationScoped
public class FoodCustomizationService {

    @Inject
    RestaurantService restaurantService;

    @Inject
    FoodItemRepository foodItemRepository;

    @Inject
    FoodCustomizationGroupRepository groupRepository;

    @Inject
    FoodCustomizationOptionRepository optionRepository;

    @Inject
    InventoryItemRepository inventoryItemRepository;

    public List<CustomizationGroupResponse> listGroupsForFood(Long foodItemId) {
        return listGroupsForFoods(List.of(foodItemId)).getOrDefault(foodItemId, List.of());
    }

    public Map<Long, List<CustomizationGroupResponse>> listGroupsForFoods(List<Long> foodItemIds) {
        if (foodItemIds == null || foodItemIds.isEmpty()) {
            return Map.of();
        }
        List<FoodCustomizationGroupEntity> groups = groupRepository.find(
            "foodItem.id IN ?1 ORDER BY displayOrder ASC, id ASC",
            foodItemIds
        ).list();
        if (groups.isEmpty()) {
            return Map.of();
        }
        List<Long> groupIds = groups.stream().map(FoodCustomizationGroupEntity::getId).toList();
        List<FoodCustomizationOptionEntity> allOptions = optionRepository.find(
            "group.id IN ?1 ORDER BY displayOrder ASC, id ASC",
            groupIds
        ).list();
        Map<Long, List<FoodCustomizationOptionEntity>> optionsByGroup = new HashMap<>();
        for (FoodCustomizationOptionEntity opt : allOptions) {
            optionsByGroup.computeIfAbsent(opt.getGroup().getId(), k -> new ArrayList<>()).add(opt);
        }
        Map<Long, List<CustomizationGroupResponse>> result = new HashMap<>();
        for (FoodCustomizationGroupEntity g : groups) {
            Long fId = g.getFoodItem().getId();
            result.computeIfAbsent(fId, k -> new ArrayList<>()).add(
                RestaurantMapper.toCustomizationGroupResponse(
                    g,
                    optionsByGroup.getOrDefault(g.getId(), List.of())
                )
            );
        }
        return result;
    }

    @Transactional
    public CustomizationGroupResponse createGroup(
        UserAccountEntity owner,
        Long restaurantId,
        Long foodId,
        CustomizationGroupRequest request
    ) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodItemEntity food = requireFoodInRestaurant(restaurantId, foodId);
        validateGroupConstraints(request);

        FoodCustomizationGroupEntity group = new FoodCustomizationGroupEntity();
        group.setFoodItem(food);
        applyGroupFields(group, request);
        groupRepository.persist(group);

        List<FoodCustomizationOptionEntity> savedOptions = saveOptions(group, request.options());
        food.setCustomizationEnabled(true);
        foodItemRepository.persist(food);

        return RestaurantMapper.toCustomizationGroupResponse(group, savedOptions);
    }

    @Transactional
    public CustomizationGroupResponse updateGroup(
        UserAccountEntity owner,
        Long restaurantId,
        Long foodId,
        Long groupId,
        CustomizationGroupRequest request
    ) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodItemEntity food = requireFoodInRestaurant(restaurantId, foodId);
        FoodCustomizationGroupEntity group = requireGroupForFood(food.getId(), groupId);
        validateGroupConstraints(request);

        applyGroupFields(group, request);
        groupRepository.persist(group);

        optionRepository.deleteByGroupId(group.getId());
        optionRepository.flush();
        List<FoodCustomizationOptionEntity> savedOptions = saveOptions(group, request.options());

        return RestaurantMapper.toCustomizationGroupResponse(group, savedOptions);
    }

    @Transactional
    public void deleteGroup(UserAccountEntity owner, Long restaurantId, Long foodId, Long groupId) {
        restaurantService.requireOwnedRestaurant(owner, restaurantId);
        FoodItemEntity food = requireFoodInRestaurant(restaurantId, foodId);
        FoodCustomizationGroupEntity group = requireGroupForFood(food.getId(), groupId);
        groupRepository.delete(group);

        if (groupRepository.findByFoodItemIdOrdered(food.getId()).isEmpty()) {
            food.setCustomizationEnabled(false);
            foodItemRepository.persist(food);
        }
    }

    /**
     * Computes authoritative unit and line-item totals strictly from database prices.
     * Rejects invalid, unavailable, or constraint-violating customization selections.
     */
    public PriceQuoteResponse calculatePriceQuote(Long foodId, PriceQuoteRequest request) {
        FoodItemEntity food = foodItemRepository.findByIdOptional(foodId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Food item not found"
            ));

        if (food.getRestaurant().getApprovalStatus() != RestaurantApprovalStatus.APPROVED
            || !food.getRestaurant().isActive()) {
            throw new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Restaurant is not available"
            );
        }

        InventoryItemEntity inv = inventoryItemRepository.findByFoodItemId(food.getId()).orElse(null);
        boolean orderable = food.isAvailable()
            && food.getCategory().isActive()
            && (inv == null || !inv.isOutOfStock());
        if (!orderable) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Food item is currently unavailable or out of stock and cannot be ordered"
            );
        }
        if (inv != null && inv.isTrackInventory() && request.quantity() > inv.getAvailableQuantity()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Only " + inv.getAvailableQuantity() + " item(s) currently available in stock"
            );
        }

        List<FoodCustomizationGroupEntity> groups = groupRepository.findByFoodItemIdOrdered(food.getId());
        List<FoodCustomizationOptionEntity> allOptions = optionRepository.findByFoodItemId(food.getId());

        Map<Long, FoodCustomizationOptionEntity> optionsById = new HashMap<>();
        for (FoodCustomizationOptionEntity opt : allOptions) {
            optionsById.put(opt.getId(), opt);
        }

        Set<Long> selectedIds = request.selectedOptionIds() == null
            ? Set.of()
            : new HashSet<>(request.selectedOptionIds());

        Map<Long, List<FoodCustomizationOptionEntity>> selectedByGroup = new HashMap<>();
        for (Long optionId : selectedIds) {
            FoodCustomizationOptionEntity opt = optionsById.get(optionId);
            if (opt == null) {
                throw new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Selected customization option " + optionId + " does not belong to this food item"
                );
            }
            if (!opt.isAvailable()) {
                throw new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.BAD_REQUEST,
                    "Customization option '" + opt.getName() + "' is currently unavailable"
                );
            }
            selectedByGroup
                .computeIfAbsent(opt.getGroup().getId(), k -> new ArrayList<>())
                .add(opt);
        }

        BigDecimal customizationTotal = BigDecimal.ZERO;
        List<SelectedOptionSummary> selectedSummaries = new ArrayList<>();

        for (FoodCustomizationGroupEntity group : groups) {
            List<FoodCustomizationOptionEntity> chosen = selectedByGroup.getOrDefault(group.getId(), List.of());
            int minRequired = group.isRequired() ? Math.max(1, group.getMinSelections()) : group.getMinSelections();

            if (chosen.size() < minRequired) {
                throw new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Group '" + group.getName() + "' requires at least " + minRequired + " selection(s)"
                );
            }
            if (chosen.size() > group.getMaxSelections()) {
                throw new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Group '" + group.getName() + "' allows at most " + group.getMaxSelections() + " selection(s)"
                );
            }

            for (FoodCustomizationOptionEntity opt : chosen) {
                customizationTotal = customizationTotal.add(opt.getAdditionalPrice());
                selectedSummaries.add(new SelectedOptionSummary(
                    opt.getId(),
                    group.getName(),
                    opt.getName(),
                    opt.getAdditionalPrice()
                ));
            }
        }

        BigDecimal baseUnitPrice = food.getEffectivePrice();
        BigDecimal unitPrice = baseUnitPrice.add(customizationTotal);
        BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(request.quantity()));

        return new PriceQuoteResponse(
            food.getId(),
            food.getName(),
            true,
            baseUnitPrice,
            customizationTotal,
            unitPrice,
            request.quantity(),
            lineTotal,
            selectedSummaries
        );
    }

    private FoodItemEntity requireFoodInRestaurant(Long restaurantId, Long foodId) {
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

    private FoodCustomizationGroupEntity requireGroupForFood(Long foodId, Long groupId) {
        FoodCustomizationGroupEntity group = groupRepository.findByIdOptional(groupId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Customization group not found"
            ));
        if (!group.getFoodItem().getId().equals(foodId)) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "Customization group does not belong to this food item"
            );
        }
        return group;
    }

    private void validateGroupConstraints(CustomizationGroupRequest request) {
        int min = request.required() ? Math.max(1, request.minSelections()) : request.minSelections();
        if (min > request.maxSelections()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Minimum selections cannot exceed maximum selections"
            );
        }
        if (request.options().size() < min) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Number of options cannot be less than minimum required selections"
            );
        }
    }

    private void applyGroupFields(FoodCustomizationGroupEntity group, CustomizationGroupRequest request) {
        group.setName(request.name().trim());
        group.setRequired(request.required());
        group.setMinSelections(request.required() ? Math.max(1, request.minSelections()) : request.minSelections());
        group.setMaxSelections(request.maxSelections());
        group.setDisplayOrder(request.displayOrder());
    }

    private List<FoodCustomizationOptionEntity> saveOptions(
        FoodCustomizationGroupEntity group,
        List<CustomizationOptionRequest> optionRequests
    ) {
        List<FoodCustomizationOptionEntity> saved = new ArrayList<>();
        Set<String> seenNames = new HashSet<>();
        for (CustomizationOptionRequest optReq : optionRequests) {
            String optName = optReq.name().trim();
            if (!seenNames.add(optName.toLowerCase())) {
                throw new ApiException(
                    Response.Status.BAD_REQUEST,
                    ErrorCode.VALIDATION_ERROR,
                    "Duplicate customization option name: " + optName
                );
            }
            FoodCustomizationOptionEntity opt = new FoodCustomizationOptionEntity();
            opt.setGroup(group);
            opt.setName(optName);
            opt.setAdditionalPrice(optReq.additionalPrice());
            opt.setDefaultOption(optReq.defaultOption());
            opt.setAvailable(optReq.available());
            opt.setDisplayOrder(optReq.displayOrder());
            optionRepository.persist(opt);
            saved.add(opt);
        }
        return saved;
    }
}
