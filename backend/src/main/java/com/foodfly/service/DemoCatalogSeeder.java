package com.foodfly.service;

import com.foodfly.config.FoodFlyConfig;
import com.foodfly.dto.AdminApprovalDecisionRequest;
import com.foodfly.dto.CustomizationGroupRequest;
import com.foodfly.dto.CustomizationGroupRequest.CustomizationOptionRequest;
import com.foodfly.dto.FoodCategoryRequest;
import com.foodfly.dto.FoodCategoryResponse;
import com.foodfly.dto.FoodItemRequest;
import com.foodfly.dto.FoodItemResponse;
import com.foodfly.dto.RestaurantOwnerRegisterRequest;
import com.foodfly.dto.RestaurantRequest;
import com.foodfly.dto.RestaurantResponse;
import com.foodfly.entity.CouponEntity;
import com.foodfly.entity.DietaryType;
import com.foodfly.entity.DiscountType;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.CouponRepository;
import com.foodfly.repository.FoodCategoryRepository;
import com.foodfly.repository.FoodCustomizationGroupRepository;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.RestaurantRepository;
import com.foodfly.repository.UserAccountRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jboss.logging.Logger;

/**
 * Idempotent Chennai demo catalog seeder executing through existing owner registration,
 * restaurant creation, admin approval, category/menu, and customization services.
 */
@ApplicationScoped
public class DemoCatalogSeeder {

    private static final Logger LOG = Logger.getLogger(DemoCatalogSeeder.class);

    @Inject
    FoodFlyConfig foodFlyConfig;

    @Inject
    EntityManager entityManager;

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    RestaurantRepository restaurantRepository;

    @Inject
    FoodCategoryRepository foodCategoryRepository;

    @Inject
    FoodItemRepository foodItemRepository;

    @Inject
    FoodCustomizationGroupRepository customizationGroupRepository;

    @Inject
    AuthService authService;

    @Inject
    AdminUserService adminUserService;

    @Inject
    RestaurantService restaurantService;

    @Inject
    FoodCatalogService foodCatalogService;

    @Inject
    FoodCustomizationService foodCustomizationService;

    @Transactional
    public SeedSummary seedCatalog() {
        UserAccountEntity adminActor = findActiveAdmin();
        if (adminActor == null) {
            LOG.warn("No ACTIVE ADMIN account found; skipping Phase 4 demo catalog seed.");
            return new SeedSummary(0, 0, false);
        }

        UserAccountEntity demoOwner = ensureApprovedDemoOwner(adminActor);
        List<RestaurantSpec> specs = buildCatalogSpecs();

        int createdRestaurants = 0;
        int createdFoods = 0;

        for (RestaurantSpec spec : specs) {
            RestaurantEntity restaurant = restaurantRepository
                .find("owner.id = ?1 AND name = ?2", demoOwner.getId(), spec.name())
                .firstResultOptional()
                .orElse(null);

            if (restaurant == null) {
                RestaurantRequest req = new RestaurantRequest(
                    spec.name(),
                    spec.description(),
                    "/api/v1/media/files/restaurants/" + spec.logoFilename(),
                    "/api/v1/media/files/restaurants/" + spec.coverFilename(),
                    spec.contactPhone(),
                    spec.contactEmail(),
                    spec.addressLine(),
                    spec.locality(),
                    "Chennai",
                    "Tamil Nadu",
                    spec.postalCode(),
                    spec.latitude(),
                    spec.longitude(),
                    spec.cuisines(),
                    spec.openingTime(),
                    spec.closingTime(),
                    spec.estimatedPrepMinutes(),
                    spec.minimumOrderAmount(),
                    true
                );
                RestaurantResponse created = restaurantService.createRestaurant(demoOwner, req, "127.0.0.1");
                restaurantService.decideApproval(
                    adminActor,
                    created.id(),
                    new AdminApprovalDecisionRequest("APPROVE", "Approved Phase 4 Chennai demo kitchen"),
                    "127.0.0.1"
                );
                if (!spec.open()) {
                    restaurantService.updateOpenStatus(demoOwner, created.id(), false);
                }
                restaurant = restaurantRepository.findByIdOptional(created.id()).orElseThrow();
                createdRestaurants++;
            } else {
                if (restaurant.getApprovalStatus() != RestaurantApprovalStatus.APPROVED) {
                    restaurantService.decideApproval(
                        adminActor,
                        restaurant.getId(),
                        new AdminApprovalDecisionRequest("APPROVE", "Approved Phase 4 Chennai demo kitchen"),
                        "127.0.0.1"
                    );
                }
                if (!restaurant.isActive()) {
                    restaurantService.updateActiveStatusByAdmin(
                        adminActor,
                        restaurant.getId(),
                        true,
                        "Re-activated demo kitchen",
                        "127.0.0.1"
                    );
                }
            }

            Map<String, Long> categoryIds = ensureCategories(demoOwner, restaurant.getId(), spec.items());
            createdFoods += ensureFoodItemsAndCustomizations(demoOwner, restaurant.getId(), categoryIds, spec.items());
        }

        ensureDemoCoupons();

        LOG.infof(
            "Phase 4/5 demo catalog seed verified: +%d restaurants, +%d food items created.",
            createdRestaurants,
            createdFoods
        );
        return new SeedSummary(createdRestaurants, createdFoods, true);
    }

    @Inject
    CouponRepository couponRepository;

    private void ensureDemoCoupons() {
        Instant now = Instant.now();
        Instant expires = now.plus(365, ChronoUnit.DAYS);

        if (couponRepository.findByCodeIgnoreCase("WELCOME50").isEmpty()) {
            CouponEntity welcome = new CouponEntity();
            welcome.setCode("WELCOME50");
            welcome.setDescription("Flat Rs. 50 off on orders above Rs. 199");
            welcome.setDiscountType(DiscountType.FIXED);
            welcome.setDiscountValue(new BigDecimal("50.00"));
            welcome.setMinOrderAmount(new BigDecimal("199.00"));
            welcome.setMaxDiscountAmount(new BigDecimal("50.00"));
            welcome.setStartsAt(now.minus(1, ChronoUnit.DAYS));
            welcome.setExpiresAt(expires);
            welcome.setActive(true);
            welcome.setPerCustomerLimit(5);
            couponRepository.persist(welcome);
        }

        if (couponRepository.findByCodeIgnoreCase("CHENNAI15").isEmpty()) {
            CouponEntity chennai = new CouponEntity();
            chennai.setCode("CHENNAI15");
            chennai.setDescription("15% off up to Rs. 120 on orders above Rs. 299");
            chennai.setDiscountType(DiscountType.PERCENTAGE);
            chennai.setDiscountValue(new BigDecimal("15.00"));
            chennai.setMinOrderAmount(new BigDecimal("299.00"));
            chennai.setMaxDiscountAmount(new BigDecimal("120.00"));
            chennai.setStartsAt(now.minus(1, ChronoUnit.DAYS));
            chennai.setExpiresAt(expires);
            chennai.setActive(true);
            chennai.setPerCustomerLimit(5);
            couponRepository.persist(chennai);
        }
    }

    private UserAccountEntity findActiveAdmin() {
        List<UserAccountEntity> admins = entityManager.createQuery(
            "SELECT ur.user FROM UserRoleEntity ur WHERE ur.role.code = 'ADMIN' AND ur.user.status = :active ORDER BY ur.user.id ASC",
            UserAccountEntity.class
        )
            .setParameter("active", UserStatus.ACTIVE)
            .setMaxResults(1)
            .getResultList();
        return admins.isEmpty() ? null : admins.getFirst();
    }

    private UserAccountEntity ensureApprovedDemoOwner(UserAccountEntity adminActor) {
        String email = foodFlyConfig.demoSeed().ownerEmail().trim().toLowerCase();
        Optional<UserAccountEntity> existingOpt = userAccountRepository.findByEmailIgnoreCase(email);
        if (existingOpt.isPresent()) {
            UserAccountEntity existing = existingOpt.get();
            if (existing.getStatus() == UserStatus.PENDING_APPROVAL || existing.getStatus() == UserStatus.REJECTED) {
                adminUserService.decideOnboarding(
                    adminActor,
                    existing.getId(),
                    new AdminApprovalDecisionRequest("APPROVE", "Approved FoodFly Demo Partner"),
                    "127.0.0.1"
                );
            }
            return existing;
        }

        var summary = authService.registerRestaurantOwner(
            new RestaurantOwnerRegisterRequest(
                "FoodFly Chennai Partner Group",
                email,
                foodFlyConfig.demoSeed().ownerPhone(),
                foodFlyConfig.demoSeed().ownerPassword(),
                "FoodFly Chennai Kitchens",
                "12423008005432"
            ),
            "127.0.0.1"
        );
        adminUserService.decideOnboarding(
            adminActor,
            summary.id(),
            new AdminApprovalDecisionRequest("APPROVE", "Approved FoodFly Demo Partner"),
            "127.0.0.1"
        );
        return userAccountRepository.findByIdOptional(summary.id()).orElseThrow();
    }

    private Map<String, Long> ensureCategories(
        UserAccountEntity owner,
        Long restaurantId,
        List<FoodSpec> items
    ) {
        Map<String, Long> byName = new HashMap<>();
        for (FoodCategoryEntity cat : foodCategoryRepository.findByRestaurantIdOrdered(restaurantId, false)) {
            byName.put(cat.getName(), cat.getId());
        }

        int order = byName.size();
        for (FoodSpec item : items) {
            if (!byName.containsKey(item.categoryName())) {
                FoodCategoryResponse created = foodCatalogService.createCategory(
                    owner,
                    restaurantId,
                    new FoodCategoryRequest(
                        item.categoryName(),
                        item.categoryName() + " curated fresh in our Chennai kitchen",
                        null,
                        order++,
                        true
                    )
                );
                byName.put(created.name(), created.id());
            }
        }
        return byName;
    }

    private int ensureFoodItemsAndCustomizations(
        UserAccountEntity owner,
        Long restaurantId,
        Map<String, Long> categoryIds,
        List<FoodSpec> items
    ) {
        Map<String, FoodItemEntity> existingByName = new HashMap<>();
        for (FoodItemEntity f : foodItemRepository.findByRestaurantId(restaurantId)) {
            existingByName.put(f.getName(), f);
        }

        int createdCount = 0;
        for (FoodSpec spec : items) {
            FoodItemEntity existing = existingByName.get(spec.name());
            Long foodId;
            if (existing == null) {
                FoodItemResponse created = foodCatalogService.createFoodItem(
                    owner,
                    restaurantId,
                    new FoodItemRequest(
                        categoryIds.get(spec.categoryName()),
                        spec.name(),
                        spec.description(),
                        "/api/v1/media/files/foods/" + spec.imageFilename(),
                        spec.price(),
                        spec.discountPrice(),
                        spec.dietaryType(),
                        spec.prepMinutes(),
                        spec.available(),
                        spec.bestseller(),
                        spec.featured(),
                        !spec.customizations().isEmpty(),
                        spec.stockQuantity(),
                        3,
                        true
                    )
                );
                foodId = created.id();
                createdCount++;
            } else {
                foodId = existing.getId();
            }

            if (!spec.customizations().isEmpty()
                && customizationGroupRepository.findByFoodItemIdOrdered(foodId).isEmpty()) {
                int gOrder = 0;
                for (CustomizationSpec grp : spec.customizations()) {
                    List<CustomizationOptionRequest> opts = new java.util.ArrayList<>();
                    for (int i = 0; i < grp.options().size(); i++) {
                        OptionSpec o = grp.options().get(i);
                        opts.add(new CustomizationOptionRequest(
                            o.name(),
                            o.additionalPrice(),
                            o.isDefault(),
                            true,
                            i
                        ));
                    }
                    foodCustomizationService.createGroup(
                        owner,
                        restaurantId,
                        foodId,
                        new CustomizationGroupRequest(
                            grp.name(),
                            grp.required(),
                            grp.minSelections(),
                            grp.maxSelections(),
                            gOrder++,
                            opts
                        )
                    );
                }
            }
        }
        return createdCount;
    }

    private static List<RestaurantSpec> buildCatalogSpecs() {
        return List.of(
            // 1. Chennai Spice House — South Indian Non-Veg
            new RestaurantSpec(
                "Chennai Spice House",
                "Signature wood-fired Chennai dum biryanis, pepper chicken, seafood tawa fries, and traditional South Indian non-veg delicacies.",
                "chennai-spice-house-logo.jpg",
                "chennai-spice-house.jpg",
                "+919840011001",
                "spicehouse@foodfly.local",
                "24 Lattice Bridge Road",
                "Adyar",
                "600020",
                new BigDecimal("13.0067"),
                new BigDecimal("80.2572"),
                List.of("South Indian", "Non-Veg", "Biryani", "Seafood"),
                LocalTime.of(11, 0),
                LocalTime.of(23, 0),
                25,
                new BigDecimal("0.00"),
                true,
                List.of(
                    food("Biryani & Rice", "Chicken Dum Biryani", "Slow-cooked seeraga samba chicken biryani layered with caramelized onions and mint.", "chicken-dum-biryani.jpg", "160.00", "145.00", DietaryType.NON_VEG, 25, true, true, true, 15, List.of(
                        cust("Portion Size", true, 1, 1, List.of(opt("Regular Plate", "0.00", true), opt("Family Bucket (Serves 2)", "140.00", false))),
                        cust("Spice & Extras", false, 0, 2, List.of(opt("Extra Raita & Salna", "25.00", false), opt("Boiled Egg", "20.00", false)))
                    )),
                    food("Biryani & Rice", "Mutton Biryani", "Tender bone-in goat biryani infused with hand-roasted Chennai garam masala.", "mutton-biryani.jpg", "220.00", null, DietaryType.NON_VEG, 30, true, false, true, 10, List.of(
                        cust("Spice Level", true, 1, 1, List.of(opt("Classic Medium", "0.00", true), opt("Fiery Pepper", "0.00", false)))
                    )),
                    food("Starters & Fries", "Chicken 65", "Crisp deep-fried Madras style boneless chicken tossed with curry leaves and garlic.", "chicken-65.jpg", "140.00", "125.00", DietaryType.NON_VEG, 15, true, true, false, 18, List.of()),
                    food("Starters & Fries", "Nethili Fish Fry", "Crispy golden anchovies marinated in red chilli, turmeric, and ginger-garlic paste.", "nethili-fish-fry.jpg", "160.00", null, DietaryType.NON_VEG, 18, true, false, false, 12, List.of()),
                    food("Curries & Gravies", "Madras Pepper Chicken", "Juicy chicken pieces stir-fried with Tellicherry black peppercorn and shallots.", "madras-pepper-chicken.jpg", "165.00", null, DietaryType.NON_VEG, 20, true, false, false, 14, List.of()),
                    food("Breads & Tiffin", "Kothu Parotta", "Flaky layered parotta minced on an iron tawa with chicken, egg, and spicy salna.", "chicken-kothu-parotta.jpg", "120.00", null, DietaryType.NON_VEG, 18, true, true, false, 16, List.of()),
                    food("Curries & Gravies", "Nattu Kozhi Kuzhambu", "Traditional country chicken gravy slow-simmered with fennel, cumin, and roasted coconut.", "nattu-kozhi-kuzhambu.jpg", "180.00", null, DietaryType.NON_VEG, 25, true, false, false, 8, List.of()),
                    food("Seafood Specials", "Prawn Thokku", "Fresh coastal prawns sautéed in rich tomato, garlic, and curry-leaf masala.", "prawn-thokku.jpg", "210.00", null, DietaryType.NON_VEG, 22, true, false, false, 0, List.of()), // Out of stock demo item
                    food("Seafood Specials", "Vanjaram Tawa Fry", "Marinated king seer fish fillet pan-seared in sesame oil on a hot tawa.", "vanjaram-tawa-fry.jpg", "220.00", "195.00", DietaryType.NON_VEG, 20, true, false, false, 9, List.of()),
                    food("Desserts", "Elaneer Payasam", "Chilled tender coconut milk pudding garnished with toasted cashews and cardamom.", "elaneer-payasam.jpg", "75.00", null, DietaryType.VEG, 8, true, false, false, 20, List.of())
                )
            ),

            // 2. Madras Tiffin Corner — Pure Veg
            new RestaurantSpec(
                "Madras Tiffin Corner",
                "Beloved Mylapore Pure Veg tiffin hall serving crisp ghee podi dosas, steaming idlis, fluffy vadas, and brass-tumbler filter coffee.",
                "madras-tiffin-corner-logo.jpg",
                "madras-tiffin-corner.jpg",
                "+919840011002",
                "madrastiffin@foodfly.local",
                "12 North Mada Street",
                "Mylapore",
                "600004",
                new BigDecimal("13.0338"),
                new BigDecimal("80.2676"),
                List.of("Pure Veg", "South Indian", "Tiffin", "Coffee"),
                LocalTime.of(6, 30),
                LocalTime.of(22, 0),
                15,
                new BigDecimal("0.00"),
                true,
                List.of(
                    food("Dosa & Uttapam", "Ghee Podi Dosa", "Crisp golden dosa smeared with clarified butter and spicy roasted lentil milagai podi.", "ghee-podi-dosa.jpg", "75.00", "65.00", DietaryType.VEG, 12, true, true, true, 25, List.of(
                        cust("Side Accompaniments", false, 0, 2, List.of(opt("Extra Ghee Dip", "20.00", false), opt("Medu Vada (1 pc)", "25.00", false), opt("Extra Tomato Chutney", "15.00", false)))
                    )),
                    food("Dosa & Uttapam", "Masala Dosa", "Classic fermented rice-lentil crepe stuffed with tempered potato-onion masala.", "masala-dosa.jpg", "70.00", null, DietaryType.VEG, 12, true, false, false, 30, List.of()),
                    food("Morning Tiffins", "Idli Sambar Plate", "Three pillowy steamed rice cakes served with piping hot drumstick sambar and three chutneys.", "idli-sambar-plate.jpg", "45.00", null, DietaryType.VEG, 8, true, true, false, 40, List.of()),
                    food("Morning Tiffins", "Medu Vada Pair", "Two crunchy golden urad dal fritters tempered with black pepper and curry leaves.", "medu-vada-pair.jpg", "45.00", null, DietaryType.VEG, 10, true, false, false, 35, List.of()),
                    food("Morning Tiffins", "Ven Pongal Ghee", "Comforting pepper-cumin rice and moong dal melt topped with cashews and cow ghee.", "ven-pongal-ghee.jpg", "65.00", "55.00", DietaryType.VEG, 10, true, false, true, 20, List.of()),
                    food("Desserts & Sweets", "Rava Kesari", "Warm saffron-infused semolina sweet enriched with roasted cashews and raisins.", "rava-kesari.jpg", "50.00", null, DietaryType.VEG, 10, true, false, false, 22, List.of()),
                    food("Dosa & Uttapam", "Onion Uttapam", "Thick spongy rice pancake topped with caramelized onions, green chillies, and coriander.", "onion-uttapam.jpg", "75.00", null, DietaryType.VEG, 14, true, false, false, 18, List.of()),
                    food("Morning Tiffins", "Poori Masala", "Three puffed golden wheat pooris paired with spiced potato-besan curry.", "poori-masala.jpg", "65.00", null, DietaryType.VEG, 14, true, false, false, 15, List.of()),
                    food("Combos", "Mini Tiffin Combo", "Curated tasting platter with 1 idli, 1 vada, mini pongal, mini masala dosa, and kesari.", "mini-tiffin-combo.jpg", "110.00", "95.00", DietaryType.VEG, 15, true, true, false, 12, List.of()),
                    food("Beverages", "Madras Filter Coffee", "Freshly brewed Peaberry chicory decoction whipped with frothy boiled milk.", "madras-filter-coffee.jpg", "30.00", null, DietaryType.VEG, 5, true, true, false, 50, List.of(
                        cust("Sweetness Preference", true, 1, 1, List.of(opt("Regular Sugar", "0.00", true), opt("Less Sugar", "0.00", false), opt("No Sugar", "0.00", false)))
                    ))
                )
            ),

            // 3. Chettinad Kitchen — Chettinad Non-Veg
            new RestaurantSpec(
                "Chettinad Kitchen",
                "Authentic Karaikudi Chettinad culinary kitchen celebrated for freshly ground 18-spice masalas, chukka roasts, and crab delicacies.",
                "chettinad-kitchen-logo.jpg",
                "chettinad-kitchen.jpg",
                "+919840011003",
                "chettinad@foodfly.local",
                "48 2nd Avenue",
                "Anna Nagar",
                "600040",
                new BigDecimal("13.0850"),
                new BigDecimal("80.2101"),
                List.of("Chettinad", "Non-Veg", "Biryani", "South Indian"),
                LocalTime.of(11, 30),
                LocalTime.of(23, 0),
                28,
                new BigDecimal("0.00"),
                true,
                List.of(
                    food("Chettinad Gravies", "Chettinad Chicken Curry", "Aromatic Karaikudi chicken curry cooked with kalpasi, star anise, and roasted coconut.", "chettinad-chicken-curry.jpg", "170.00", "150.00", DietaryType.NON_VEG, 22, true, true, true, 14, List.of(
                        cust("Best Paired With", false, 0, 2, List.of(opt("Ceylon Parotta (2 pcs)", "55.00", false), opt("Steamed Kal Dosa (2 pcs)", "60.00", false)))
                    )),
                    food("Roasts & Fry", "Mutton Chukka Varuval", "Slow-roasted tender mutton cubes coated in black pepper, shallots, and fennel.", "mutton-chukka-varuval.jpg", "210.00", null, DietaryType.NON_VEG, 26, true, true, false, 10, List.of()),
                    food("Seafood Delicacies", "Crab Masala", "Whole cleaned blue crab simmered in bold Chettinad pepper-coriander gravy.", "chettinad-crab-masala.jpg", "240.00", null, DietaryType.NON_VEG, 30, true, false, false, 6, List.of()),
                    food("Biryani", "Seeraga Samba Mutton Biryani", "Traditional short-grain seeraga samba mutton biryani cooked with farm-fresh herbs.", "seeraga-samba-mutton-biryani.jpg", "230.00", "205.00", DietaryType.NON_VEG, 30, true, false, true, 12, List.of()),
                    food("Seafood Delicacies", "Karaikudi Pepper Prawn", "Prawns tossed in crushed black pepper, curry leaves, and cold-pressed gingelly oil.", "karaikudi-pepper-prawn.jpg", "210.00", null, DietaryType.NON_VEG, 20, true, false, false, 9, List.of()),
                    food("Breads & Meals", "Kal Dosa & Chicken Salna", "Two thick spongy griddle dosas paired with rich Chettinad chicken salna.", "kal-dosa-salna.jpg", "125.00", null, DietaryType.NON_VEG, 18, true, false, false, 16, List.of()),
                    food("Breads & Meals", "Egg Kari Dosa", "Madurai-inspired three-layer dosa topped with beaten egg and spiced minced masala.", "egg-kari-dosa.jpg", "110.00", null, DietaryType.EGG, 18, true, false, false, 11, List.of()),
                    food("Breads & Meals", "Ceylon Parotta", "Flaky multi-layered griddle bread served warm with vegetable kurma.", "ceylon-parotta.jpg", "65.00", null, DietaryType.VEG, 12, true, false, false, 24, List.of()),
                    food("Chettinad Gravies", "Nalli Nihari Chettinad", "Overnight slow-braised lamb shanks simmered with whole Chettinad spices.", "nalli-nihari-chettinad.jpg", "250.00", null, DietaryType.NON_VEG, 35, false, false, false, 0, List.of()), // Marked unavailable demo item
                    food("Desserts", "Kavuni Arisi Halwa", "Royal Chettinad black forbidden-rice pudding sweetened with jaggery and ghee.", "kavuni-arisi-halwa.jpg", "85.00", null, DietaryType.VEG, 10, true, false, false, 15, List.of())
                )
            ),

            // 4. Arabian Grill House — Arabian Non-Veg
            new RestaurantSpec(
                "Arabian Grill House",
                "Wood-charcoal Arabian kitchen serving smoky Yemen-inspired mandi platters, alfaham grills, creamy hummus, and hot kunafa.",
                "arabian-grill-house-logo.png",
                "arabian-grill-house.jpg",
                "+919840011004",
                "arabiangrill@foodfly.local",
                "102 Velachery Bypass Road",
                "Velachery",
                "600042",
                new BigDecimal("12.9815"),
                new BigDecimal("80.2180"),
                List.of("Arabian", "Non-Veg", "Mandi", "Grill", "Shawarma"),
                LocalTime.of(12, 0),
                LocalTime.of(23, 30),
                30,
                new BigDecimal("0.00"),
                true,
                List.of(
                    food("Mandi Platters", "Chicken Mandi", "Fragrant smoked basmati rice topped with tender spiced mandi chicken and salsa chutney.", "chicken-mandi.jpg", "180.00", "165.00", DietaryType.NON_VEG, 25, true, true, true, 18, List.of(
                        cust("Platter Size", true, 1, 1, List.of(opt("Quarter (1 pc Chicken)", "0.00", true), opt("Half (2 pcs Chicken)", "160.00", false))),
                        cust("Dip Add-ons", false, 0, 2, List.of(opt("Extra Toum Garlic Mayo", "25.00", false), opt("Extra Spicy Mandi Chutney", "20.00", false)))
                    )),
                    food("Mandi Platters", "Mutton Mandi", "Slow-roasted aromatic lamb over saffron-infused Yemeni mandi rice.", "mutton-mandi.jpg", "250.00", null, DietaryType.NON_VEG, 30, true, false, true, 10, List.of()),
                    food("Charcoal Grills", "Alfaham Charcoal Chicken", "Charcoal-flame grilled chicken marinated in crushed Arabic pepper, cumin, and lime.", "alfaham-charcoal-chicken.jpg", "175.00", "155.00", DietaryType.NON_VEG, 25, true, true, false, 14, List.of()),
                    food("Shawarma & Wraps", "Classic Chicken Shawarma Plate", "Rotisserie-shaved chicken served over khuboos flatbread with pickles and creamy toum.", "chicken-shawarma-plate.jpg", "135.00", null, DietaryType.NON_VEG, 15, true, true, false, 25, List.of()),
                    food("Shawarma & Wraps", "Peri Peri Shawarma Roll", "Spiced grilled chicken wrapped tightly in warm rumali roti with peri-peri garlic sauce.", "peri-peri-shawarma-roll.jpg", "110.00", null, DietaryType.NON_VEG, 12, true, false, false, 20, List.of()),
                    food("Charcoal Grills", "Shish Tawook Skewers", "Yogurt-lemon marinated chicken skewers flame-charred with bell peppers.", "shish-tawook-skewers.jpg", "170.00", null, DietaryType.NON_VEG, 22, true, false, false, 12, List.of()),
                    food("Mezze & Sides", "Hummus with Khuboos", "Velvety chickpea-tahini puree drizzled with extra virgin olive oil and two pita breads.", "hummus-with-khuboos.jpg", "95.00", null, DietaryType.VEG, 10, true, false, false, 18, List.of()),
                    food("Mezze & Sides", "Crispy Falafel Platter", "Six herb-packed chickpea fritters served with pickled turnips and sesame tahini dip.", "crispy-falafel-platter.jpg", "110.00", "95.00", DietaryType.VEGAN, 14, true, false, false, 15, List.of()),
                    food("Charcoal Grills", "Mutton Seekh Kebab", "Minced spiced lamb skewers roasted over live coals with onion rings and mint dip.", "mutton-seekh-kebab.jpg", "195.00", null, DietaryType.NON_VEG, 22, true, false, false, 9, List.of()),
                    food("Arabian Desserts", "Kunafa Cream Pastry", "Crisp golden kataifi pastry filled with sweet cream cheese soaked in rose syrup.", "kunafa-cream-pastry.jpg", "120.00", null, DietaryType.VEG, 15, true, false, false, 14, List.of())
                )
            ),

            // 5. Green Leaf Veg Restaurant — Pure Veg
            new RestaurantSpec(
                "Green Leaf Veg Restaurant",
                "Wholesome Pure Vegetarian dining hall offering traditional banana-leaf South Indian meals, paneer curries, and family rice bowls.",
                "green-leaf-veg-restaurant-logo.png",
                "green-leaf-veg-restaurant.jpg",
                "+919840011005",
                "greenleaf@foodfly.local",
                "75 Pondy Bazaar",
                "T. Nagar",
                "600017",
                new BigDecimal("13.0418"),
                new BigDecimal("80.2341"),
                List.of("Pure Veg", "South Indian", "North Indian", "Meals"),
                LocalTime.of(8, 0),
                LocalTime.of(22, 30),
                22,
                new BigDecimal("0.00"),
                false, // Closed status from backend to demonstrate real open/closed filtering
                List.of(
                    food("Traditional Meals", "South Indian Banana Leaf Meals", "Complete festive thali with steamed rice, sambar, rasam, kootu, poriyal, appalam, and payasam.", "south-indian-meals.jpg", "125.00", "110.00", DietaryType.VEG, 18, true, true, true, 20, List.of()),
                    food("North Indian Curries", "Paneer Butter Masala", "Soft cottage cheese cubes simmered in velvety tomato-cashew butter gravy.", "paneer-butter-masala.jpg", "145.00", null, DietaryType.VEG, 20, true, true, false, 15, List.of(
                        cust("Spice & Richness", true, 1, 1, List.of(opt("Mild & Creamy", "0.00", true), opt("Medium Spiced", "0.00", false)))
                    )),
                    food("Rice & Pulao", "Mushroom Biryani", "Fragrant basmati rice cooked with button mushrooms, mint, and whole spices.", "mushroom-biryani.jpg", "130.00", "115.00", DietaryType.VEGAN, 22, true, false, true, 14, List.of()),
                    food("Starters", "Paneer Tikka Masala", "Tandoor-charred cottage cheese skewers finished with capsicum and bell-pepper masala.", "paneer-tikka.jpg", "140.00", null, DietaryType.VEG, 20, true, false, false, 12, List.of()),
                    food("Starters", "Gobi Manchurian Dry", "Crispy cauliflower florets tossed in garlicky soy-chilli scallion glaze.", "gobi-manchurian.jpg", "110.00", null, DietaryType.VEGAN, 16, true, false, false, 18, List.of()),
                    food("Indian Breads", "Butter Naan Basket", "Three soft clay-oven leavened flatbreads brushed generously with melted butter.", "butter-naan.jpg", "65.00", null, DietaryType.VEG, 12, true, false, false, 30, List.of()),
                    food("Rice & Pulao", "Veg Fried Rice", "Wok-tossed basmati rice with crunchy carrots, French beans, and white pepper.", "veg-fried-rice.jpg", "105.00", null, DietaryType.VEGAN, 15, true, false, false, 16, List.of()),
                    food("Traditional Meals", "Curd Rice with Pomegranate", "Creamy tempered yogurt rice finished with mustard seeds, curry leaves, and ruby pomegranate.", "curd-rice.jpg", "75.00", null, DietaryType.VEG, 8, true, false, false, 22, List.of()),
                    food("Traditional Meals", "Bisibele Bath", "Hearty Karnataka-style hot lentil and vegetable rice drizzled with pure ghee.", "bisibele-bath.jpg", "90.00", null, DietaryType.VEG, 15, true, false, false, 10, List.of()),
                    food("Sweets & Desserts", "Gulab Jamun Pair", "Warm melt-in-mouth khoya dumplings steeped in cardamom-saffron sugar syrup.", "gulab-jamun.jpg", "55.00", null, DietaryType.VEG, 8, true, false, false, 25, List.of())
                )
            )
        );
    }

    private static FoodSpec food(
        String categoryName,
        String name,
        String description,
        String imageFilename,
        String price,
        String discountPrice,
        DietaryType dietaryType,
        int prepMinutes,
        boolean available,
        boolean bestseller,
        boolean featured,
        int stockQuantity,
        List<CustomizationSpec> customizations
    ) {
        return new FoodSpec(
            categoryName,
            name,
            description,
            imageFilename,
            new BigDecimal(price),
            discountPrice == null ? null : new BigDecimal(discountPrice),
            dietaryType,
            prepMinutes,
            available,
            bestseller,
            featured,
            stockQuantity,
            customizations
        );
    }

    private static CustomizationSpec cust(
        String name,
        boolean required,
        int minSelections,
        int maxSelections,
        List<OptionSpec> options
    ) {
        return new CustomizationSpec(name, required, minSelections, maxSelections, options);
    }

    private static OptionSpec opt(String name, String additionalPrice, boolean isDefault) {
        return new OptionSpec(name, new BigDecimal(additionalPrice), isDefault);
    }

    public record SeedSummary(int createdRestaurants, int createdFoodItems, boolean executed) {}

    private record RestaurantSpec(
        String name,
        String description,
        String logoFilename,
        String coverFilename,
        String contactPhone,
        String contactEmail,
        String addressLine,
        String locality,
        String postalCode,
        BigDecimal latitude,
        BigDecimal longitude,
        List<String> cuisines,
        LocalTime openingTime,
        LocalTime closingTime,
        int estimatedPrepMinutes,
        BigDecimal minimumOrderAmount,
        boolean open,
        List<FoodSpec> items
    ) {}

    private record FoodSpec(
        String categoryName,
        String name,
        String description,
        String imageFilename,
        BigDecimal price,
        BigDecimal discountPrice,
        DietaryType dietaryType,
        int prepMinutes,
        boolean available,
        boolean bestseller,
        boolean featured,
        int stockQuantity,
        List<CustomizationSpec> customizations
    ) {}

    private record CustomizationSpec(
        String name,
        boolean required,
        int minSelections,
        int maxSelections,
        List<OptionSpec> options
    ) {}

    private record OptionSpec(String name, BigDecimal additionalPrice, boolean isDefault) {}
}
