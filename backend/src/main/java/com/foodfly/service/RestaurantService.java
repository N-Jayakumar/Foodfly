package com.foodfly.service;

import com.foodfly.dto.AdminApprovalDecisionRequest;
import com.foodfly.dto.FoodCategoryResponse;
import com.foodfly.dto.FoodItemResponse;
import com.foodfly.dto.PaginationMeta;
import com.foodfly.dto.RestaurantDashboardSummaryResponse;
import com.foodfly.dto.RestaurantDetailResponse;
import com.foodfly.dto.RestaurantDetailResponse.OperatingHourView;
import com.foodfly.dto.RestaurantHoursUpdateRequest;
import com.foodfly.dto.RestaurantRequest;
import com.foodfly.dto.RestaurantResponse;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.RestaurantOperatingHoursEntity;
import com.foodfly.entity.ServiceZoneEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.mapper.RestaurantMapper;
import com.foodfly.repository.FoodCategoryRepository;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.InventoryHistoryRepository;
import com.foodfly.repository.InventoryItemRepository;
import com.foodfly.repository.RestaurantOperatingHoursRepository;
import com.foodfly.repository.RestaurantRepository;
import com.foodfly.repository.ServiceZoneRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.security.RoleConstants;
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
import java.util.UUID;

/**
 * Manages restaurant lifecycle, operating hours, ownership enforcement, admin approvals, and customer discovery.
 */
@ApplicationScoped
public class RestaurantService {

    @Inject
    EntityManager entityManager;

    @Inject
    RestaurantRepository restaurantRepository;

    @Inject
    NotificationService notificationService;

    @Inject
    RestaurantOperatingHoursRepository operatingHoursRepository;

    @Inject
    ServiceZoneRepository serviceZoneRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    FoodCategoryRepository foodCategoryRepository;

    @Inject
    FoodItemRepository foodItemRepository;

    @Inject
    InventoryItemRepository inventoryItemRepository;

    @Inject
    InventoryHistoryRepository inventoryHistoryRepository;

    @Inject
    AuditService auditService;

    @Inject
    com.foodfly.repository.UserAccountRepository userAccountRepository;

    @Transactional
    public RestaurantResponse createRestaurant(UserAccountEntity owner, RestaurantRequest request, String ipAddress) {
        validateOpeningAndClosing(request.openingTime(), request.closingTime());
        UserAccountEntity managedOwner = userAccountRepository.findByIdOptional(owner.getId())
            .orElseThrow(() -> new ApiException(Response.Status.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Owner not found"));

        ServiceZoneEntity zone = serviceZoneRepository.findByCode("CHENNAI_CORE")
            .orElseThrow(() -> new IllegalStateException("Default CHENNAI_CORE service zone is missing"));

        RestaurantEntity entity = new RestaurantEntity();
        entity.setOwner(managedOwner);
        entity.setServiceZone(zone);
        entity.setSlug(generateUniqueSlug(request.name()));
        applyRestaurantFields(entity, request);
        entity.setApprovalStatus(
            request.submitForApproval()
                ? RestaurantApprovalStatus.PENDING_APPROVAL
                : RestaurantApprovalStatus.DRAFT
        );
        entity.setOpen(true);
        entity.setActive(true);
        restaurantRepository.persist(entity);

        initializeDefaultOperatingHours(entity);

        auditService.record(
            owner,
            RoleConstants.RESTAURANT_OWNER,
            "RESTAURANT_CREATED",
            "RESTAURANT",
            entity.getId().toString(),
            ipAddress,
            "{\"approvalStatus\":\"" + entity.getApprovalStatus() + "\"}"
        );

        return RestaurantMapper.toRestaurantResponse(entity, resolveOwnerName(owner.getId()));
    }

    @Transactional
    public RestaurantResponse updateRestaurant(
        UserAccountEntity owner,
        Long restaurantId,
        RestaurantRequest request,
        String ipAddress
    ) {
        validateOpeningAndClosing(request.openingTime(), request.closingTime());
        RestaurantEntity entity = requireOwnedRestaurant(owner, restaurantId);

        applyRestaurantFields(entity, request);
        if (request.submitForApproval()
            && (entity.getApprovalStatus() == RestaurantApprovalStatus.DRAFT
            || entity.getApprovalStatus() == RestaurantApprovalStatus.REJECTED)) {
            entity.setApprovalStatus(RestaurantApprovalStatus.PENDING_APPROVAL);
        }
        restaurantRepository.persist(entity);

        auditService.record(
            owner,
            RoleConstants.RESTAURANT_OWNER,
            "RESTAURANT_UPDATED",
            "RESTAURANT",
            entity.getId().toString(),
            ipAddress,
            null
        );

        return RestaurantMapper.toRestaurantResponse(entity, resolveOwnerName(owner.getId()));
    }

    @Transactional
    public RestaurantResponse submitForApproval(UserAccountEntity owner, Long restaurantId, String ipAddress) {
        RestaurantEntity entity = requireOwnedRestaurant(owner, restaurantId);
        if (entity.getApprovalStatus() == RestaurantApprovalStatus.APPROVED) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Restaurant is already approved"
            );
        }
        entity.setApprovalStatus(RestaurantApprovalStatus.PENDING_APPROVAL);
        restaurantRepository.persist(entity);

        auditService.record(
            owner,
            RoleConstants.RESTAURANT_OWNER,
            "RESTAURANT_SUBMITTED_FOR_APPROVAL",
            "RESTAURANT",
            entity.getId().toString(),
            ipAddress,
            null
        );

        return RestaurantMapper.toRestaurantResponse(entity, resolveOwnerName(owner.getId()));
    }

    @Transactional
    public List<OperatingHourView> updateOperatingHours(
        UserAccountEntity owner,
        Long restaurantId,
        RestaurantHoursUpdateRequest request
    ) {
        RestaurantEntity restaurant = requireOwnedRestaurant(owner, restaurantId);

        if (request.defaultOpeningTime() != null && request.defaultClosingTime() != null) {
            validateOpeningAndClosing(request.defaultOpeningTime(), request.defaultClosingTime());
            restaurant.setOpeningTime(request.defaultOpeningTime());
            restaurant.setClosingTime(request.defaultClosingTime());
            restaurantRepository.persist(restaurant);
        }

        operatingHoursRepository.deleteByRestaurantId(restaurant.getId());
        operatingHoursRepository.flush();

        for (RestaurantHoursUpdateRequest.OperatingHourEntry entry : request.hours()) {
            if (!entry.closed()) {
                validateOpeningAndClosing(entry.openTime(), entry.closeTime());
            }
            RestaurantOperatingHoursEntity hour = new RestaurantOperatingHoursEntity();
            hour.setRestaurant(restaurant);
            hour.setDayOfWeek(entry.dayOfWeek());
            hour.setOpenTime(entry.openTime());
            hour.setCloseTime(entry.closeTime());
            hour.setClosed(entry.closed());
            operatingHoursRepository.persist(hour);
        }

        return operatingHoursRepository.findByRestaurantIdOrdered(restaurant.getId()).stream()
            .map(h -> new OperatingHourView(h.getDayOfWeek(), h.getOpenTime(), h.getCloseTime(), h.isClosed()))
            .toList();
    }

    @Transactional
    public RestaurantResponse updateOpenStatus(UserAccountEntity owner, Long restaurantId, boolean open) {
        RestaurantEntity entity = requireOwnedRestaurant(owner, restaurantId);
        entity.setOpen(open);
        restaurantRepository.persist(entity);
        return RestaurantMapper.toRestaurantResponse(entity, resolveOwnerName(owner.getId()));
    }

    @Transactional
    public RestaurantResponse updateActiveStatusByOwner(
        UserAccountEntity owner,
        Long restaurantId,
        boolean active,
        String ipAddress
    ) {
        RestaurantEntity entity = requireOwnedRestaurant(owner, restaurantId);
        entity.setActive(active);
        restaurantRepository.persist(entity);
        auditService.record(
            owner,
            RoleConstants.RESTAURANT_OWNER,
            active ? "RESTAURANT_ACTIVATED_BY_OWNER" : "RESTAURANT_DEACTIVATED_BY_OWNER",
            "RESTAURANT",
            entity.getId().toString(),
            ipAddress,
            null
        );
        return RestaurantMapper.toRestaurantResponse(entity, resolveOwnerName(owner.getId()));
    }

    public List<RestaurantResponse> listOwnerRestaurants(UserAccountEntity owner) {
        String ownerName = resolveOwnerName(owner.getId());
        return restaurantRepository.findByOwnerId(owner.getId()).stream()
            .map(r -> RestaurantMapper.toRestaurantResponse(r, ownerName))
            .toList();
    }

    public RestaurantDetailResponse getOwnerRestaurantDetail(UserAccountEntity owner, Long restaurantId) {
        RestaurantEntity restaurant = requireOwnedRestaurant(owner, restaurantId);
        return buildRestaurantDetail(restaurant, false);
    }

    public RestaurantDashboardSummaryResponse getOwnerDashboard(UserAccountEntity owner, Long restaurantId) {
        RestaurantEntity restaurant = requireOwnedRestaurant(owner, restaurantId);
        List<FoodCategoryEntity> categories = foodCategoryRepository.findByRestaurantIdOrdered(restaurant.getId(), false);
        List<FoodItemEntity> foods = foodItemRepository.findByRestaurantId(restaurant.getId());
        List<InventoryItemEntity> inventories = inventoryItemRepository.findByRestaurantId(restaurant.getId());
        List<InventoryItemEntity> lowStockItems = inventoryItemRepository.findLowStockByRestaurantId(restaurant.getId());

        Map<Long, InventoryItemEntity> invByFood = new HashMap<>();
        for (InventoryItemEntity inv : inventories) {
            invByFood.put(inv.getFoodItem().getId(), inv);
        }

        long availableFoods = foods.stream()
            .filter(f -> {
                InventoryItemEntity inv = invByFood.get(f.getId());
                return f.isAvailable() && (inv == null || !inv.isOutOfStock());
            })
            .count();

        long outOfStockFoods = inventories.stream()
            .filter(InventoryItemEntity::isOutOfStock)
            .count();

        return new RestaurantDashboardSummaryResponse(
            RestaurantMapper.toRestaurantResponse(restaurant, resolveOwnerName(owner.getId())),
            categories.size(),
            categories.stream().filter(FoodCategoryEntity::isActive).count(),
            foods.size(),
            availableFoods,
            outOfStockFoods,
            lowStockItems.size(),
            lowStockItems.stream().map(RestaurantMapper::toInventoryItemResponse).toList(),
            inventoryHistoryRepository.findByRestaurantId(restaurant.getId(), 0, 10).stream()
                .map(RestaurantMapper::toInventoryHistoryResponse)
                .toList()
        );
    }

    public PagedRestaurantsResult listAdminRestaurants(
        int page,
        int size,
        RestaurantApprovalStatus approvalStatus,
        Boolean active,
        String search
    ) {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        Map<String, Object> params = new HashMap<>();

        if (approvalStatus != null) {
            where.append(" AND r.approvalStatus = :approvalStatus ");
            params.put("approvalStatus", approvalStatus);
        }
        if (active != null) {
            where.append(" AND r.active = :active ");
            params.put("active", active);
        }
        if (search != null && !search.isBlank()) {
            where.append(
                " AND (LOWER(r.name) LIKE :search OR LOWER(r.locality) LIKE :search OR LOWER(r.cuisineCategories) LIKE :search) "
            );
            params.put("search", "%" + search.trim().toLowerCase(Locale.ROOT) + "%");
        }

        TypedQuery<Long> countQ = entityManager.createQuery(
            "SELECT COUNT(r) FROM RestaurantEntity r" + where,
            Long.class
        );
        params.forEach(countQ::setParameter);
        long total = countQ.getSingleResult();

        TypedQuery<RestaurantEntity> dataQ = entityManager.createQuery(
            "SELECT r FROM RestaurantEntity r" + where + " ORDER BY r.updatedAt DESC, r.id DESC",
            RestaurantEntity.class
        );
        params.forEach(dataQ::setParameter);
        dataQ.setFirstResult(page * size);
        dataQ.setMaxResults(size);

        List<RestaurantResponse> items = dataQ.getResultList().stream()
            .map(r -> RestaurantMapper.toRestaurantResponse(r, resolveOwnerName(r.getOwner().getId())))
            .toList();

        int totalPages = (int) Math.ceil((double) total / size);
        return new PagedRestaurantsResult(items, new PaginationMeta(page, size, total, totalPages));
    }

    public RestaurantDetailResponse getAdminRestaurantDetail(Long restaurantId) {
        RestaurantEntity restaurant = restaurantRepository.findByIdOptional(restaurantId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Restaurant not found"
            ));
        return buildRestaurantDetail(restaurant, false);
    }

    @Transactional
    public RestaurantResponse decideApproval(
        UserAccountEntity admin,
        Long restaurantId,
        AdminApprovalDecisionRequest request,
        String ipAddress
    ) {
        RestaurantEntity restaurant = restaurantRepository.findByIdOptional(restaurantId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Restaurant not found"
            ));

        boolean approve = "APPROVE".equals(request.decision());
        restaurant.setApprovalStatus(
            approve ? RestaurantApprovalStatus.APPROVED : RestaurantApprovalStatus.REJECTED
        );
        if (request.notes() != null && !request.notes().isBlank()) {
            restaurant.setVerificationNotes(request.notes().trim());
        }
        restaurantRepository.persist(restaurant);

        auditService.record(
            admin,
            RoleConstants.ADMIN,
            approve ? "ADMIN_RESTAURANT_APPROVED" : "ADMIN_RESTAURANT_REJECTED",
            "RESTAURANT",
            restaurant.getId().toString(),
            ipAddress,
            "{\"decision\":\"" + request.decision() + "\"}"
        );

        notificationService.createAndPush(
            restaurant.getOwner(),
            "ACCOUNT_RESTAURANT_APPROVAL",
            approve ? "Restaurant Approved" : "Restaurant Verification Rejected",
            approve
                ? restaurant.getName() + " is now approved on FoodFly."
                : restaurant.getName() + " was rejected. Check verification notes for details.",
            "RESTAURANT",
            restaurant.getId().toString(),
            "rest-approval-" + restaurant.getId() + "-" + request.decision() + "-" + System.currentTimeMillis()
        );

        return RestaurantMapper.toRestaurantResponse(
            restaurant,
            resolveOwnerName(restaurant.getOwner().getId())
        );
    }

    @Transactional
    public RestaurantResponse updateActiveStatusByAdmin(
        UserAccountEntity admin,
        Long restaurantId,
        boolean active,
        String notes,
        String ipAddress
    ) {
        RestaurantEntity restaurant = restaurantRepository.findByIdOptional(restaurantId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Restaurant not found"
            ));

        restaurant.setActive(active);
        if (notes != null && !notes.isBlank()) {
            restaurant.setVerificationNotes(notes.trim());
        }
        restaurantRepository.persist(restaurant);

        auditService.record(
            admin,
            RoleConstants.ADMIN,
            active ? "ADMIN_RESTAURANT_ACTIVATED" : "ADMIN_RESTAURANT_DEACTIVATED",
            "RESTAURANT",
            restaurant.getId().toString(),
            ipAddress,
            null
        );

        return RestaurantMapper.toRestaurantResponse(
            restaurant,
            resolveOwnerName(restaurant.getOwner().getId())
        );
    }

    public PagedRestaurantsResult listPublicRestaurants(
        int page,
        int size,
        String search,
        String cuisine,
        String locality,
        Boolean openOnly
    ) {
        return listPublicRestaurants(page, size, search, cuisine, locality, openOnly, null);
    }

    public PagedRestaurantsResult listPublicRestaurants(
        int page,
        int size,
        String search,
        String cuisine,
        String locality,
        Boolean openOnly,
        String sortBy
    ) {
        return listPublicRestaurants(page, size, search, cuisine, locality, openOnly, null, null, sortBy);
    }

    public PagedRestaurantsResult listPublicRestaurants(
        int page,
        int size,
        String search,
        String cuisine,
        String locality,
        Boolean openOnly,
        BigDecimal minRating,
        Integer maxDeliveryMinutes,
        String sortBy
    ) {
        StringBuilder where = new StringBuilder(
            " WHERE r.approvalStatus = :approved AND r.active = true "
        );
        Map<String, Object> params = new HashMap<>();
        params.put("approved", RestaurantApprovalStatus.APPROVED);

        if (Boolean.TRUE.equals(openOnly)) {
            where.append(" AND r.open = true ");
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
            where.append(" AND LOWER(r.cuisineCategories) LIKE :cuisine ");
            params.put("cuisine", "%" + cuisine.trim().toLowerCase(Locale.ROOT) + "%");
        }
        if (locality != null && !locality.isBlank()) {
            where.append(" AND LOWER(r.locality) LIKE :locality ");
            params.put("locality", "%" + locality.trim().toLowerCase(Locale.ROOT) + "%");
        }
        boolean hasSearch = search != null && !search.isBlank();
        if (hasSearch) {
            where.append(
                " AND (LOWER(r.name) LIKE :search OR LOWER(r.locality) LIKE :search "
                    + "OR LOWER(r.cuisineCategories) LIKE :search "
                    + "OR EXISTS (SELECT 1 FROM FoodItemEntity f WHERE f.restaurant = r "
                    + "AND f.category.active = true AND (LOWER(f.name) LIKE :search OR LOWER(f.category.name) LIKE :search))) "
            );
            params.put("search", "%" + search.trim().toLowerCase(Locale.ROOT) + "%");
        }

        TypedQuery<Long> countQ = entityManager.createQuery(
            "SELECT COUNT(r) FROM RestaurantEntity r" + where,
            Long.class
        );
        params.forEach(countQ::setParameter);
        long total = countQ.getSingleResult();

        String normalizedSort = sortBy == null ? "" : sortBy.trim().toLowerCase(Locale.ROOT);
        String orderClause;
        if ("relevance".equals(normalizedSort) && hasSearch) {
            orderClause = " ORDER BY CASE WHEN LOWER(r.name) LIKE :prefix THEN 0 WHEN LOWER(r.name) LIKE :search THEN 1 ELSE 2 END ASC, r.open DESC, r.ratingAvg DESC, r.name ASC";
        } else {
            orderClause = switch (normalizedSort) {
                case "rating" -> " ORDER BY r.ratingAvg DESC, r.open DESC, r.name ASC";
                case "prep_time" -> " ORDER BY r.estimatedPrepMinutes ASC, r.open DESC, r.name ASC";
                case "min_order" -> " ORDER BY r.minimumOrderAmount ASC, r.open DESC, r.name ASC";
                case "newest" -> " ORDER BY r.createdAt DESC, r.id DESC";
                case "name" -> " ORDER BY r.name ASC";
                default -> " ORDER BY r.open DESC, r.ratingAvg DESC, r.name ASC";
            };
        }

        TypedQuery<RestaurantEntity> dataQ = entityManager.createQuery(
            "SELECT r FROM RestaurantEntity r" + where + orderClause,
            RestaurantEntity.class
        );
        params.forEach(dataQ::setParameter);
        if ("relevance".equals(normalizedSort) && hasSearch) {
            dataQ.setParameter("prefix", search.trim().toLowerCase(Locale.ROOT) + "%");
        }
        dataQ.setFirstResult(page * size);
        dataQ.setMaxResults(size);

        List<RestaurantResponse> items = dataQ.getResultList().stream()
            .map(r -> RestaurantMapper.toRestaurantResponse(r, null))
            .toList();

        int totalPages = (int) Math.ceil((double) total / size);
        return new PagedRestaurantsResult(items, new PaginationMeta(page, size, total, totalPages));
    }

    public RestaurantDetailResponse getPublicRestaurantDetail(Long restaurantId) {
        RestaurantEntity restaurant = requireDiscoverableRestaurant(restaurantId);
        return buildRestaurantDetail(restaurant, true);
    }

    public RestaurantEntity requireDiscoverableRestaurant(Long restaurantId) {
        RestaurantEntity restaurant = restaurantRepository.findByIdOptional(restaurantId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Restaurant not found"
            ));
        if (restaurant.getApprovalStatus() != RestaurantApprovalStatus.APPROVED || !restaurant.isActive()) {
            throw new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Restaurant is not available"
            );
        }
        return restaurant;
    }

    public RestaurantEntity requireOwnedRestaurant(UserAccountEntity owner, Long restaurantId) {
        RestaurantEntity restaurant = restaurantRepository.findByIdOptional(restaurantId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Restaurant not found"
            ));
        if (!restaurant.getOwner().getId().equals(owner.getId())) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.FORBIDDEN,
                "You do not have permission to access or modify this restaurant"
            );
        }
        return restaurant;
    }

    private RestaurantDetailResponse buildRestaurantDetail(RestaurantEntity restaurant, boolean publicView) {
        List<OperatingHourView> hours = operatingHoursRepository.findByRestaurantIdOrdered(restaurant.getId()).stream()
            .map(h -> new OperatingHourView(h.getDayOfWeek(), h.getOpenTime(), h.getCloseTime(), h.isClosed()))
            .toList();

        List<FoodCategoryEntity> categories = foodCategoryRepository.findByRestaurantIdOrdered(restaurant.getId(), publicView);
        List<FoodItemEntity> foods = foodItemRepository.findByRestaurantId(restaurant.getId()).stream()
            .filter(f -> !publicView || f.getCategory().isActive())
            .toList();

        Map<Long, InventoryItemEntity> invByFood = new HashMap<>();
        for (InventoryItemEntity inv : inventoryItemRepository.findByRestaurantId(restaurant.getId())) {
            invByFood.put(inv.getFoodItem().getId(), inv);
        }

        List<FoodCategoryResponse> categoryDtos = categories.stream()
            .map(c -> RestaurantMapper.toCategoryResponse(c, foodItemRepository.countByCategoryId(c.getId())))
            .toList();

        List<FoodItemResponse> foodDtos = foods.stream()
            .map(f -> RestaurantMapper.toFoodResponse(f, invByFood.get(f.getId()), null))
            .toList();

        return new RestaurantDetailResponse(
            RestaurantMapper.toRestaurantResponse(
                restaurant,
                publicView ? null : resolveOwnerName(restaurant.getOwner().getId())
            ),
            hours,
            categoryDtos,
            foodDtos
        );
    }

    private void applyRestaurantFields(RestaurantEntity entity, RestaurantRequest request) {
        entity.setName(request.name().trim());
        entity.setDescription(request.description().trim());
        entity.setLogoUrl(trimToNull(request.logoUrl()));
        entity.setCoverImageUrl(trimToNull(request.coverImageUrl()));
        entity.setContactPhone(AuthService.normalizeIndianPhone(request.contactPhone()));
        entity.setContactEmail(request.contactEmail().trim().toLowerCase(Locale.ROOT));
        entity.setAddressLine(request.addressLine().trim());
        entity.setLocality(request.locality().trim());
        entity.setCity(request.city().trim());
        entity.setState(request.state().trim());
        entity.setPostalCode(request.postalCode().trim());
        entity.setLatitude(request.latitude());
        entity.setLongitude(request.longitude());
        entity.setCuisineCategories(
            String.join(
                ",",
                request.cuisineCategories().stream().map(String::trim).filter(s -> !s.isEmpty()).toList()
            )
        );
        entity.setOpeningTime(request.openingTime());
        entity.setClosingTime(request.closingTime());
        entity.setEstimatedPrepMinutes(request.estimatedPrepMinutes());
        entity.setMinimumOrderAmount(request.minimumOrderAmount());
    }

    private void initializeDefaultOperatingHours(RestaurantEntity restaurant) {
        for (int day = 1; day <= 7; day++) {
            RestaurantOperatingHoursEntity hour = new RestaurantOperatingHoursEntity();
            hour.setRestaurant(restaurant);
            hour.setDayOfWeek(day);
            hour.setOpenTime(restaurant.getOpeningTime());
            hour.setCloseTime(restaurant.getClosingTime());
            hour.setClosed(false);
            operatingHoursRepository.persist(hour);
        }
    }

    private void validateOpeningAndClosing(java.time.LocalTime open, java.time.LocalTime close) {
        if (open.equals(close)) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Opening time and closing time cannot be identical"
            );
        }
    }

    private String generateUniqueSlug(String name) {
        String base = name.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("(^-|-$)", "");
        if (base.isBlank()) {
            base = "restaurant";
        }
        String candidate = base;
        if (restaurantRepository.existsBySlug(candidate)) {
            candidate = base + "-" + UUID.randomUUID().toString().substring(0, 6);
        }
        return candidate.length() > 140 ? candidate.substring(0, 140) : candidate;
    }

    private String resolveOwnerName(Long userId) {
        return userProfileRepository.findByUserId(userId)
            .map(UserProfileEntity::getFullName)
            .orElse(null);
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record PagedRestaurantsResult(List<RestaurantResponse> items, PaginationMeta meta) {}
}
