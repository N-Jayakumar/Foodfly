package com.foodfly.service;

import com.foodfly.dto.CustomerHomeResponse;
import com.foodfly.dto.CustomerHomeResponse.CuisineSummary;
import com.foodfly.dto.FoodItemResponse;
import com.foodfly.dto.PaginationMeta;
import com.foodfly.dto.RestaurantResponse;
import com.foodfly.entity.DietaryType;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.mapper.RestaurantMapper;
import com.foodfly.service.FoodCatalogService.PagedFoodsResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Provides cross-restaurant food search, sorting, and real-time Customer Home discovery feeds.
 */
@ApplicationScoped
public class CustomerDiscoveryService {

    public record FoodSuggestion(
        Long id,
        String name,
        String imageUrl,
        BigDecimal effectivePrice,
        Long restaurantId,
        String restaurantName,
        DietaryType dietaryType
    ) {}

    public record RestaurantSuggestion(
        Long id,
        String name,
        String locality,
        String logoUrl,
        List<String> cuisines,
        BigDecimal ratingAvg,
        Integer estimatedPrepMinutes,
        boolean open
    ) {}

    public record SearchSuggestionsResponse(
        String query,
        List<FoodSuggestion> foods,
        List<RestaurantSuggestion> restaurants
    ) {}

    @Inject
    EntityManager entityManager;

    @Inject
    FoodCustomizationService foodCustomizationService;

    public CustomerHomeResponse getHomeFeed() {
        List<RestaurantEntity> approvedRestaurants = entityManager.createQuery(
            "SELECT r FROM RestaurantEntity r "
                + "WHERE r.approvalStatus = :approved AND r.active = true "
                + "ORDER BY r.open DESC, r.ratingAvg DESC, r.createdAt DESC, r.id DESC",
            RestaurantEntity.class
        )
            .setParameter("approved", RestaurantApprovalStatus.APPROVED)
            .getResultList();

        Map<String, Long> cuisineCounts = new LinkedHashMap<>();
        for (RestaurantEntity restaurant : approvedRestaurants) {
            if (restaurant.getCuisineCategories() == null) {
                continue;
            }
            Arrays.stream(restaurant.getCuisineCategories().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .forEach(c -> cuisineCounts.merge(c, 1L, Long::sum));
        }

        List<CuisineSummary> cuisines = cuisineCounts.entrySet().stream()
            .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
            .limit(10)
            .map(e -> new CuisineSummary(e.getKey(), e.getValue()))
            .toList();

        List<RestaurantResponse> featuredRestaurants = approvedRestaurants.stream()
            .limit(6)
            .map(r -> RestaurantMapper.toRestaurantResponse(r, null))
            .toList();

        List<RestaurantResponse> newlyAddedRestaurants = entityManager.createQuery(
            "SELECT r FROM RestaurantEntity r "
                + "WHERE r.approvalStatus = :approved AND r.active = true "
                + "ORDER BY r.createdAt DESC, r.id DESC",
            RestaurantEntity.class
        )
            .setParameter("approved", RestaurantApprovalStatus.APPROVED)
            .setMaxResults(6)
            .getResultList()
            .stream()
            .map(r -> RestaurantMapper.toRestaurantResponse(r, null))
            .toList();

        List<FoodItemResponse> popularFoods = queryFoodsAcrossRestaurants(
            0,
            8,
            null,
            null,
            null,
            true,
            false,
            false,
            "recommended"
        ).items();

        List<FoodItemResponse> discountedFoods = queryFoodsAcrossRestaurants(
            0,
            8,
            null,
            null,
            null,
            false,
            true,
            false,
            "recommended"
        ).items();

        return new CustomerHomeResponse(
            cuisines,
            featuredRestaurants,
            newlyAddedRestaurants,
            popularFoods,
            discountedFoods
        );
    }

    public SearchSuggestionsResponse getSuggestions(String query, int limit) {
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            return new SearchSuggestionsResponse("", List.of(), List.of());
        }
        int safeLimit = Math.max(1, Math.min(limit, 12));
        String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
        String prefix = trimmed.toLowerCase(Locale.ROOT) + "%";

        List<FoodItemEntity> foodRows = entityManager.createQuery(
            "SELECT f FROM FoodItemEntity f JOIN FETCH f.category c JOIN FETCH f.restaurant r "
                + "WHERE r.approvalStatus = :approved AND r.active = true AND c.active = true AND f.available = true "
                + "AND (LOWER(f.name) LIKE :pattern OR LOWER(f.description) LIKE :pattern OR LOWER(c.name) LIKE :pattern) "
                + "ORDER BY CASE WHEN LOWER(f.name) LIKE :prefix THEN 0 ELSE 1 END ASC, r.open DESC, f.bestseller DESC, f.name ASC",
            FoodItemEntity.class
        )
            .setParameter("approved", RestaurantApprovalStatus.APPROVED)
            .setParameter("pattern", pattern)
            .setParameter("prefix", prefix)
            .setMaxResults(safeLimit)
            .getResultList();

        List<FoodSuggestion> foods = foodRows.stream()
            .map(f -> new FoodSuggestion(
                f.getId(),
                f.getName(),
                f.getImageUrl(),
                f.getDiscountPrice() != null && f.getDiscountPrice().compareTo(f.getPrice()) < 0
                    ? f.getDiscountPrice()
                    : f.getPrice(),
                f.getRestaurant().getId(),
                f.getRestaurant().getName(),
                f.getDietaryType()
            ))
            .toList();

        List<RestaurantEntity> restRows = entityManager.createQuery(
            "SELECT r FROM RestaurantEntity r "
                + "WHERE r.approvalStatus = :approved AND r.active = true "
                + "AND (LOWER(r.name) LIKE :pattern OR LOWER(r.cuisineCategories) LIKE :pattern OR LOWER(r.locality) LIKE :pattern) "
                + "ORDER BY CASE WHEN LOWER(r.name) LIKE :prefix THEN 0 ELSE 1 END ASC, r.open DESC, r.ratingAvg DESC, r.name ASC",
            RestaurantEntity.class
        )
            .setParameter("approved", RestaurantApprovalStatus.APPROVED)
            .setParameter("pattern", pattern)
            .setParameter("prefix", prefix)
            .setMaxResults(safeLimit)
            .getResultList();

        List<RestaurantSuggestion> restaurants = restRows.stream()
            .map(r -> new RestaurantSuggestion(
                r.getId(),
                r.getName(),
                r.getLocality(),
                r.getLogoUrl(),
                r.getCuisineCategories() == null
                    ? List.of()
                    : Arrays.stream(r.getCuisineCategories().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList(),
                r.getRatingAvg(),
                r.getEstimatedPrepMinutes(),
                r.isOpen()
            ))
            .toList();

        return new SearchSuggestionsResponse(trimmed, foods, restaurants);
    }

    public PagedFoodsResult searchPublicFoods(
        int page,
        int size,
        String search,
        String cuisine,
        DietaryType dietaryType,
        Boolean availableOnly,
        Boolean discountedOnly,
        Boolean bestsellerOnly,
        String sortBy
    ) {
        return searchPublicFoods(
            page,
            size,
            search,
            cuisine,
            dietaryType,
            availableOnly,
            discountedOnly,
            bestsellerOnly,
            null,
            null,
            null,
            null,
            null,
            sortBy
        );
    }

    public PagedFoodsResult searchPublicFoods(
        int page,
        int size,
        String search,
        String cuisine,
        DietaryType dietaryType,
        Boolean availableOnly,
        Boolean discountedOnly,
        Boolean bestsellerOnly,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        BigDecimal minRating,
        Integer maxDeliveryMinutes,
        Boolean openOnly,
        String sortBy
    ) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Minimum price cannot exceed maximum price"
            );
        }
        return queryFoodsAcrossRestaurants(
            page,
            size,
            search,
            cuisine,
            dietaryType,
            Boolean.TRUE.equals(availableOnly),
            Boolean.TRUE.equals(discountedOnly),
            Boolean.TRUE.equals(bestsellerOnly),
            minPrice,
            maxPrice,
            minRating,
            maxDeliveryMinutes,
            Boolean.TRUE.equals(openOnly),
            sortBy
        );
    }

    private PagedFoodsResult queryFoodsAcrossRestaurants(
        int page,
        int size,
        String search,
        String cuisine,
        DietaryType dietaryType,
        boolean availableOnly,
        boolean discountedOnly,
        boolean bestsellerOnly,
        String sortBy
    ) {
        return queryFoodsAcrossRestaurants(
            page,
            size,
            search,
            cuisine,
            dietaryType,
            availableOnly,
            discountedOnly,
            bestsellerOnly,
            null,
            null,
            null,
            null,
            false,
            sortBy
        );
    }

    private PagedFoodsResult queryFoodsAcrossRestaurants(
        int page,
        int size,
        String search,
        String cuisine,
        DietaryType dietaryType,
        boolean availableOnly,
        boolean discountedOnly,
        boolean bestsellerOnly,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        BigDecimal minRating,
        Integer maxDeliveryMinutes,
        boolean openOnly,
        String sortBy
    ) {
        StringBuilder where = new StringBuilder(
            " WHERE r.approvalStatus = :approved AND r.active = true AND c.active = true "
        );
        Map<String, Object> params = new HashMap<>();
        params.put("approved", RestaurantApprovalStatus.APPROVED);

        if (openOnly) {
            where.append(" AND r.open = true ");
        }
        if (availableOnly) {
            where.append(
                " AND f.available = true AND NOT EXISTS ("
                    + "SELECT 1 FROM InventoryItemEntity inv WHERE inv.foodItem = f "
                    + "AND inv.trackInventory = true AND (inv.stockQuantity - inv.reservedQuantity) <= 0"
                    + ") "
            );
        }
        if (discountedOnly) {
            where.append(" AND f.discountPrice IS NOT NULL AND f.discountPrice < f.price ");
        }
        if (bestsellerOnly) {
            where.append(" AND f.bestseller = true ");
        }
        if (dietaryType != null) {
            where.append(" AND f.dietaryType = :dietaryType ");
            params.put("dietaryType", dietaryType);
        }
        if (minPrice != null) {
            where.append(" AND COALESCE(f.discountPrice, f.price) >= :minPrice ");
            params.put("minPrice", minPrice);
        }
        if (maxPrice != null) {
            where.append(" AND COALESCE(f.discountPrice, f.price) <= :maxPrice ");
            params.put("maxPrice", maxPrice);
        }
        if (minRating != null) {
            where.append(" AND r.ratingAvg >= :minRating ");
            params.put("minRating", minRating);
        }
        if (maxDeliveryMinutes != null) {
            where.append(" AND r.estimatedPrepMinutes <= :maxDeliveryMinutes ");
            params.put("maxDeliveryMinutes", maxDeliveryMinutes);
        }
        if (cuisine != null && !cuisine.isBlank()) {
            where.append(" AND (LOWER(r.cuisineCategories) LIKE :cuisine OR LOWER(c.name) LIKE :cuisine) ");
            params.put("cuisine", "%" + cuisine.trim().toLowerCase(Locale.ROOT) + "%");
        }
        boolean hasSearch = search != null && !search.isBlank();
        if (hasSearch) {
            where.append(
                " AND (LOWER(f.name) LIKE :search OR LOWER(f.description) LIKE :search "
                    + "OR LOWER(c.name) LIKE :search OR LOWER(r.name) LIKE :search "
                    + "OR LOWER(r.cuisineCategories) LIKE :search) "
            );
            params.put("search", "%" + search.trim().toLowerCase(Locale.ROOT) + "%");
        }

        TypedQuery<Long> countQ = entityManager.createQuery(
            "SELECT COUNT(f) FROM FoodItemEntity f JOIN f.category c JOIN f.restaurant r" + where,
            Long.class
        );
        params.forEach(countQ::setParameter);
        long total = countQ.getSingleResult();

        String normalizedSort = sortBy == null ? "" : sortBy.trim().toLowerCase(Locale.ROOT);
        String orderClause;
        if ("relevance".equals(normalizedSort) && hasSearch) {
            orderClause = " ORDER BY CASE WHEN LOWER(f.name) LIKE :prefix THEN 0 WHEN LOWER(f.name) LIKE :search THEN 1 ELSE 2 END ASC, r.open DESC, f.bestseller DESC, f.name ASC";
        } else {
            orderClause = switch (normalizedSort) {
                case "price_asc" -> " ORDER BY COALESCE(f.discountPrice, f.price) ASC, f.name ASC";
                case "price_desc" -> " ORDER BY COALESCE(f.discountPrice, f.price) DESC, f.name ASC";
                case "rating_desc" -> " ORDER BY r.ratingAvg DESC, r.open DESC, f.bestseller DESC, f.name ASC";
                case "prep_time" -> " ORDER BY r.estimatedPrepMinutes ASC, f.prepTimeMinutes ASC, f.name ASC";
                case "newest" -> " ORDER BY f.createdAt DESC, f.id DESC";
                default -> " ORDER BY r.open DESC, f.bestseller DESC, f.featured DESC, f.createdAt DESC, f.id DESC";
            };
        }

        TypedQuery<FoodItemEntity> dataQ = entityManager.createQuery(
            "SELECT f FROM FoodItemEntity f JOIN FETCH f.category c JOIN FETCH f.restaurant r"
                + where
                + orderClause,
            FoodItemEntity.class
        );
        params.forEach(dataQ::setParameter);
        if ("relevance".equals(normalizedSort) && hasSearch) {
            dataQ.setParameter("prefix", search.trim().toLowerCase(Locale.ROOT) + "%");
        }
        dataQ.setFirstResult(page * size);
        dataQ.setMaxResults(size);

        List<FoodItemEntity> entities = dataQ.getResultList();
        Map<Long, InventoryItemEntity> invByFood = new HashMap<>();
        Map<Long, List<com.foodfly.dto.CustomizationGroupResponse>> custByFood = new HashMap<>();
        if (!entities.isEmpty()) {
            List<Long> foodIds = entities.stream().map(FoodItemEntity::getId).toList();
            List<InventoryItemEntity> invRows = entityManager.createQuery(
                "SELECT inv FROM InventoryItemEntity inv WHERE inv.foodItem.id IN :foodIds",
                InventoryItemEntity.class
            )
                .setParameter("foodIds", foodIds)
                .getResultList();
            for (InventoryItemEntity inv : invRows) {
                invByFood.put(inv.getFoodItem().getId(), inv);
            }
            List<Long> customizableIds = entities.stream()
                .filter(FoodItemEntity::isCustomizationEnabled)
                .map(FoodItemEntity::getId)
                .toList();
            if (!customizableIds.isEmpty()) {
                custByFood.putAll(foodCustomizationService.listGroupsForFoods(customizableIds));
            }
        }

        List<FoodItemResponse> items = entities.stream()
            .map(f -> RestaurantMapper.toFoodResponse(
                f,
                invByFood.get(f.getId()),
                f.isCustomizationEnabled() ? custByFood.getOrDefault(f.getId(), List.of()) : null
            ))
            .toList();

        int totalPages = (int) Math.ceil((double) total / size);
        return new PagedFoodsResult(items, new PaginationMeta(page, size, total, totalPages));
    }
}
