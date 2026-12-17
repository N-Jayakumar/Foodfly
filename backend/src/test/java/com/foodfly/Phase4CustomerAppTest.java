package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodfly.dto.FoodItemResponse;
import com.foodfly.entity.DietaryType;
import com.foodfly.entity.FoodCategoryEntity;
import com.foodfly.entity.FoodItemEntity;
import com.foodfly.entity.InventoryItemEntity;
import com.foodfly.entity.RestaurantApprovalStatus;
import com.foodfly.entity.RestaurantEntity;
import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.mapper.RestaurantMapper;
import com.foodfly.repository.InventoryItemRepository;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.repository.WishlistItemRepository;
import com.foodfly.security.RoleConstants;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class Phase4CustomerAppTest {

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    InventoryItemRepository inventoryItemRepository;

    @Inject
    WishlistItemRepository wishlistItemRepository;

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private String uniquePhone() {
        long num = 9300000000L + Math.abs(UUID.randomUUID().getMostSignificantBits() % 600000000L);
        return String.valueOf(num);
    }

    private String seedActiveUserAndLogin(String roleCode) {
        String sfx = uniqueSuffix();
        String email = roleCode.toLowerCase() + ".p4." + sfx + "@foodfly.test";
        String phone = "+91" + uniquePhone();

        QuarkusTransaction.requiringNew().run(() -> {
            RoleEntity role = roleRepository.findByCode(roleCode).orElseThrow();
            UserAccountEntity user = new UserAccountEntity();
            user.setUuid(UUID.randomUUID().toString());
            user.setEmail(email);
            user.setPhone(phone);
            user.setPasswordHash(BcryptUtil.bcryptHash("TestPass@123", 10));
            user.setStatus(UserStatus.ACTIVE);
            user.setEmailVerified(true);
            user.setPhoneVerified(true);
            userAccountRepository.persist(user);

            UserProfileEntity profile = new UserProfileEntity();
            profile.setUser(user);
            profile.setFullName(roleCode + " " + sfx);
            userProfileRepository.persist(profile);

            UserRoleEntity ur = new UserRoleEntity();
            ur.setUser(user);
            ur.setRole(role);
            ur.setAssignedAt(Instant.now());
            userRoleRepository.persist(ur);
        });

        return given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", "TestPass@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");
    }

    @Test
    void unitTestMapperComputesEffectivePriceAndOrderabilityFromStock() {
        RestaurantEntity restaurant = new RestaurantEntity();
        restaurant.setName("Anna Nagar Kitchen");
        restaurant.setApprovalStatus(RestaurantApprovalStatus.APPROVED);
        restaurant.setActive(true);
        restaurant.setOpen(true);

        FoodCategoryEntity category = new FoodCategoryEntity();
        category.setRestaurant(restaurant);
        category.setName("Biryani");
        category.setActive(true);

        FoodItemEntity food = new FoodItemEntity();
        food.setRestaurant(restaurant);
        food.setCategory(category);
        food.setName("Mutton Biryani");
        food.setDescription("Seeraga samba biryani");
        food.setPrice(new BigDecimal("320.00"));
        food.setDiscountPrice(new BigDecimal("280.00"));
        food.setDietaryType(DietaryType.NON_VEG);
        food.setPrepTimeMinutes(25);
        food.setAvailable(true);
        food.setBestseller(true);

        InventoryItemEntity inStock = new InventoryItemEntity();
        inStock.setFoodItem(food);
        inStock.setTrackInventory(true);
        inStock.setStockQuantity(3);
        inStock.setReservedQuantity(0);

        FoodItemResponse availableRes = RestaurantMapper.toFoodResponse(food, inStock, null);
        assertEquals(new BigDecimal("280.00"), availableRes.effectivePrice());
        assertTrue(availableRes.orderable());
        assertFalse(availableRes.outOfStock());

        InventoryItemEntity zeroStock = new InventoryItemEntity();
        zeroStock.setFoodItem(food);
        zeroStock.setTrackInventory(true);
        zeroStock.setStockQuantity(2);
        zeroStock.setReservedQuantity(2);

        FoodItemResponse outOfStockRes = RestaurantMapper.toFoodResponse(food, zeroStock, null);
        assertFalse(outOfStockRes.orderable());
        assertTrue(outOfStockRes.outOfStock());
    }

    @Test
    void homeFeedCrossFoodSearchSortingAndCustomizationQuotesWorkEndToEnd() {
        String ownerToken = seedActiveUserAndLogin(RoleConstants.RESTAURANT_OWNER);
        String adminToken = seedActiveUserAndLogin(RoleConstants.ADMIN);

        Number approvedRestId = given()
            .header("Authorization", "Bearer " + ownerToken)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("name", "Mylapore Express " + uniqueSuffix()),
                Map.entry("description", "Quick coastal Chennai meals and filter coffee."),
                Map.entry("contactPhone", uniquePhone()),
                Map.entry("contactEmail", "mylapore." + uniqueSuffix() + "@kitchen.in"),
                Map.entry("addressLine", "42 Kutchery Road"),
                Map.entry("locality", "Mylapore"),
                Map.entry("city", "Chennai"),
                Map.entry("state", "Tamil Nadu"),
                Map.entry("postalCode", "600004"),
                Map.entry("latitude", 13.0338),
                Map.entry("longitude", 80.2676),
                Map.entry("cuisineCategories", List.of("South Indian", "Chettinad")),
                Map.entry("openingTime", "07:00"),
                Map.entry("closingTime", "22:30"),
                Map.entry("estimatedPrepMinutes", 15),
                Map.entry("minimumOrderAmount", 99),
                Map.entry("submitForApproval", true)
            ))
            .when()
            .post("/api/v1/owner/restaurants")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");

        // Unapproved restaurant must stay hidden
        Number pendingRestId = given()
            .header("Authorization", "Bearer " + ownerToken)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("name", "Hidden Kitchen " + uniqueSuffix()),
                Map.entry("description", "Still awaiting admin review."),
                Map.entry("contactPhone", uniquePhone()),
                Map.entry("contactEmail", "hidden." + uniqueSuffix() + "@kitchen.in"),
                Map.entry("addressLine", "10 Luz Church Rd"),
                Map.entry("locality", "Mylapore"),
                Map.entry("city", "Chennai"),
                Map.entry("state", "Tamil Nadu"),
                Map.entry("postalCode", "600004"),
                Map.entry("latitude", 13.0340),
                Map.entry("longitude", 80.2680),
                Map.entry("cuisineCategories", List.of("Biryani")),
                Map.entry("openingTime", "10:00"),
                Map.entry("closingTime", "22:00"),
                Map.entry("estimatedPrepMinutes", 30),
                Map.entry("minimumOrderAmount", 150),
                Map.entry("submitForApproval", false)
            ))
            .when()
            .post("/api/v1/owner/restaurants")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");

        given()
            .header("Authorization", "Bearer " + adminToken)
            .contentType(ContentType.JSON)
            .body(Map.of("decision", "APPROVE", "notes", "Approved for Phase 4"))
            .when()
            .patch("/api/v1/admin/restaurants/" + approvedRestId + "/approval")
            .then()
            .statusCode(200);

        Number categoryId = given()
            .header("Authorization", "Bearer " + ownerToken)
            .contentType(ContentType.JSON)
            .body(Map.of("name", "Tiffin Specials", "displayOrder", 1, "active", true))
            .when()
            .post("/api/v1/owner/restaurants/" + approvedRestId + "/categories")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");

        String dishName = "Podi Ghee Idli " + uniqueSuffix();
        Number discountedFoodId = given()
            .header("Authorization", "Bearer " + ownerToken)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("categoryId", categoryId),
                Map.entry("name", dishName),
                Map.entry("description", "Steamed idli tossed in homemade milagai podi and pure ghee."),
                Map.entry("price", 150),
                Map.entry("discountPrice", 110),
                Map.entry("dietaryType", "VEG"),
                Map.entry("prepTimeMinutes", 10),
                Map.entry("available", true),
                Map.entry("bestseller", true),
                Map.entry("featured", true),
                Map.entry("customizationEnabled", true),
                Map.entry("stockQuantity", 8),
                Map.entry("lowStockThreshold", 2),
                Map.entry("trackInventory", true)
            ))
            .when()
            .post("/api/v1/owner/restaurants/" + approvedRestId + "/foods")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");

        // Add required single-select customization group
        Map<String, Object> groupData = given()
            .header("Authorization", "Bearer " + ownerToken)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "name", "Add-on Sides",
                "required", true,
                "minSelections", 1,
                "maxSelections", 2,
                "displayOrder", 0,
                "options", List.of(
                    Map.of("name", "Tiffin Sambar", "additionalPrice", 0, "defaultOption", true, "available", true, "displayOrder", 0),
                    Map.of("name", "Extra Ghee Dip", "additionalPrice", 30, "defaultOption", false, "available", true, "displayOrder", 1),
                    Map.of("name", "Filter Coffee Mini", "additionalPrice", 40, "defaultOption", false, "available", true, "displayOrder", 2)
                )
            ))
            .when()
            .post("/api/v1/owner/restaurants/" + approvedRestId + "/foods/" + discountedFoodId + "/customizations")
            .then()
            .statusCode(201)
            .extract()
            .path("data");

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> opts = (List<Map<String, Object>>) groupData.get("options");
        Number optSambarId = ((Number) opts.get(0).get("id"));
        Number optGheeId = ((Number) opts.get(1).get("id"));
        Number optCoffeeId = ((Number) opts.get(2).get("id"));

        // 1. Customer Home feed includes approved restaurant + discounted dish, excludes pending restaurant
        given()
            .when()
            .get("/api/v1/discovery/home")
            .then()
            .statusCode(200)
            .body("data.cuisines.name", hasItem("Chettinad"))
            .body("data.featuredRestaurants.size()", greaterThanOrEqualTo(1))
            .body("data.featuredRestaurants.id", not(hasItem(pendingRestId.intValue())))
            .body("data.newlyAddedRestaurants.id", hasItem(approvedRestId.intValue()))
            .body("data.discountedFoods.id", hasItem(discountedFoodId.intValue()));

        // 2. Restaurant search matches food name + sorting works
        given()
            .queryParam("search", dishName)
            .queryParam("sortBy", "prep_time")
            .when()
            .get("/api/v1/discovery/restaurants")
            .then()
            .statusCode(200)
            .body("data.id", hasItem(approvedRestId.intValue()));

        // 3. Cross-restaurant food search with discount & dietary filters + price sort
        given()
            .queryParam("search", dishName)
            .queryParam("dietaryType", "VEG")
            .queryParam("discountedOnly", true)
            .queryParam("availableOnly", true)
            .queryParam("sortBy", "price_asc")
            .when()
            .get("/api/v1/discovery/foods")
            .then()
            .statusCode(200)
            .body("data.id", hasItem(discountedFoodId.intValue()));

        // 4. Authoritative price quote with multi-select (110 + 30 + 40) * 2 = 360.00
        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "selectedOptionIds", List.of(optGheeId, optCoffeeId),
                "quantity", 2
            ))
            .when()
            .post("/api/v1/discovery/foods/" + discountedFoodId + "/quote")
            .then()
            .statusCode(200)
            .body("data.baseUnitPrice", equalTo(110.0f))
            .body("data.customizationTotalPerUnit", equalTo(70.0f))
            .body("data.calculatedUnitPrice", equalTo(180.0f))
            .body("data.calculatedLineTotal", equalTo(360.0f));

        // 5. Customization validation rejects exceeding maxSelections (3 selected when max=2)
        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "selectedOptionIds", List.of(optSambarId, optGheeId, optCoffeeId),
                "quantity", 1
            ))
            .when()
            .post("/api/v1/discovery/foods/" + discountedFoodId + "/quote")
            .then()
            .statusCode(400)
            .body("errorCode", equalTo("VALIDATION_ERROR"));

        // 6. Invalid quantity rejected by Bean Validation & stock overflow rejected
        given()
            .contentType(ContentType.JSON)
            .body(Map.of("selectedOptionIds", List.of(optSambarId), "quantity", 0))
            .when()
            .post("/api/v1/discovery/foods/" + discountedFoodId + "/quote")
            .then()
            .statusCode(400);

        given()
            .contentType(ContentType.JSON)
            .body(Map.of("selectedOptionIds", List.of(optSambarId), "quantity", 25))
            .when()
            .post("/api/v1/discovery/foods/" + discountedFoodId + "/quote")
            .then()
            .statusCode(400)
            .body("errorCode", equalTo("VALIDATION_ERROR"));
    }

    @Test
    void customerWishlistPersistenceDuplicatePreventionOwnershipAndUnavailableHandling() {
        String ownerToken = seedActiveUserAndLogin(RoleConstants.RESTAURANT_OWNER);
        String adminToken = seedActiveUserAndLogin(RoleConstants.ADMIN);
        String customerAToken = seedActiveUserAndLogin(RoleConstants.CUSTOMER);
        String customerBToken = seedActiveUserAndLogin(RoleConstants.CUSTOMER);

        Number restId = given()
            .header("Authorization", "Bearer " + ownerToken)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("name", "Besant Cafe " + uniqueSuffix()),
                Map.entry("description", "Beachside breakfast & snacks."),
                Map.entry("contactPhone", uniquePhone()),
                Map.entry("contactEmail", "besant." + uniqueSuffix() + "@cafe.in"),
                Map.entry("addressLine", "9 Elliot Beach Rd"),
                Map.entry("locality", "Besant Nagar"),
                Map.entry("city", "Chennai"),
                Map.entry("state", "Tamil Nadu"),
                Map.entry("postalCode", "600090"),
                Map.entry("latitude", 13.0002),
                Map.entry("longitude", 80.2668),
                Map.entry("cuisineCategories", List.of("Cafe", "South Indian")),
                Map.entry("openingTime", "08:00"),
                Map.entry("closingTime", "22:00"),
                Map.entry("estimatedPrepMinutes", 18),
                Map.entry("minimumOrderAmount", 50),
                Map.entry("submitForApproval", true)
            ))
            .when()
            .post("/api/v1/owner/restaurants")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");

        given()
            .header("Authorization", "Bearer " + adminToken)
            .contentType(ContentType.JSON)
            .body(Map.of("decision", "APPROVE"))
            .when()
            .patch("/api/v1/admin/restaurants/" + restId + "/approval")
            .then()
            .statusCode(200);

        Number catId = given()
            .header("Authorization", "Bearer " + ownerToken)
            .contentType(ContentType.JSON)
            .body(Map.of("name", "Beverages", "displayOrder", 0, "active", true))
            .when()
            .post("/api/v1/owner/restaurants/" + restId + "/categories")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");

        Number foodId = given()
            .header("Authorization", "Bearer " + ownerToken)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("categoryId", catId),
                Map.entry("name", "Madras Filter Coffee"),
                Map.entry("description", "Traditional brass davara tumbler filter coffee."),
                Map.entry("price", 60),
                Map.entry("dietaryType", "VEG"),
                Map.entry("prepTimeMinutes", 5),
                Map.entry("available", true),
                Map.entry("stockQuantity", 5),
                Map.entry("lowStockThreshold", 2),
                Map.entry("trackInventory", true)
            ))
            .when()
            .post("/api/v1/owner/restaurants/" + restId + "/foods")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");

        // Auth & RBAC enforcement
        given().when().get("/api/v1/customer/wishlist").then().statusCode(401);
        given().header("Authorization", "Bearer " + ownerToken).when().get("/api/v1/customer/wishlist").then().statusCode(403);
        given().header("Authorization", "Bearer " + adminToken).when().post("/api/v1/customer/wishlist/" + foodId).then().statusCode(403);

        // Add wishlist item
        Number wishlistEntryId = given()
            .header("Authorization", "Bearer " + customerAToken)
            .when()
            .post("/api/v1/customer/wishlist/" + foodId)
            .then()
            .statusCode(201)
            .body("data.foodItemId", equalTo(foodId.intValue()))
            .body("data.orderable", equalTo(true))
            .extract()
            .path("data.id");

        // Verify persisted via repository count > 0
        assertTrue(wishlistItemRepository.count("foodItem.id", foodId.longValue()) >= 1);

        // Duplicate prevention -> 409 CONFLICT
        given()
            .header("Authorization", "Bearer " + customerAToken)
            .when()
            .post("/api/v1/customer/wishlist/" + foodId)
            .then()
            .statusCode(409)
            .body("errorCode", equalTo("CONFLICT"));

        // Customer B isolation & ownership check -> Customer B has empty wishlist and gets 403 deleting Customer A's entry
        given()
            .header("Authorization", "Bearer " + customerBToken)
            .when()
            .get("/api/v1/customer/wishlist")
            .then()
            .statusCode(200)
            .body("data", hasSize(0));

        given()
            .header("Authorization", "Bearer " + customerBToken)
            .when()
            .delete("/api/v1/customer/wishlist/items/" + wishlistEntryId)
            .then()
            .statusCode(403)
            .body("errorCode", equalTo("FORBIDDEN"));

        // When food becomes out of stock, wishlist degrades gracefully with orderable=false & reason
        given()
            .header("Authorization", "Bearer " + ownerToken)
            .contentType(ContentType.JSON)
            .body(Map.of("quantityDelta", -5, "changeType", "MANUAL_ADJUSTMENT", "notes", "Sold out for the evening"))
            .when()
            .post("/api/v1/owner/restaurants/" + restId + "/foods/" + foodId + "/inventory/adjust")
            .then()
            .statusCode(200);

        given()
            .header("Authorization", "Bearer " + customerAToken)
            .when()
            .get("/api/v1/customer/wishlist")
            .then()
            .statusCode(200)
            .body("data[0].foodItemId", equalTo(foodId.intValue()))
            .body("data[0].orderable", equalTo(false))
            .body("data[0].unavailableReason", notNullValue());

        // Unavailable food quote is rejected cleanly
        given()
            .contentType(ContentType.JSON)
            .body(Map.of("selectedOptionIds", List.of(), "quantity", 1))
            .when()
            .post("/api/v1/discovery/foods/" + foodId + "/quote")
            .then()
            .statusCode(400)
            .body("errorCode", equalTo("BAD_REQUEST"));

        // Customer A removes unavailable wishlist item successfully
        given()
            .header("Authorization", "Bearer " + customerAToken)
            .when()
            .delete("/api/v1/customer/wishlist/" + foodId)
            .then()
            .statusCode(200);

        given()
            .header("Authorization", "Bearer " + customerAToken)
            .when()
            .get("/api/v1/customer/wishlist")
            .then()
            .statusCode(200)
            .body("data", hasSize(0));
    }

    @Test
    void customerProfileProtectedFieldsAndAddressOwnershipVerification() {
        String customerAToken = seedActiveUserAndLogin(RoleConstants.CUSTOMER);
        String customerBToken = seedActiveUserAndLogin(RoleConstants.CUSTOMER);
        String newPhone = "+91" + uniquePhone();

        // Profile update persists name, language, dietaryPreference while leaving roles=['CUSTOMER'] & status='ACTIVE'
        given()
            .header("Authorization", "Bearer " + customerAToken)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Ananya Krishnan",
                "phone", newPhone,
                "preferredLanguage", "ta",
                "dietaryPreference", "VEG"
            ))
            .when()
            .put("/api/v1/users/me/profile")
            .then()
            .statusCode(200)
            .body("data.fullName", equalTo("Ananya Krishnan"))
            .body("data.preferredLanguage", equalTo("ta"))
            .body("data.dietaryPreference", equalTo("VEG"))
            .body("data.roles", hasItem("CUSTOMER"))
            .body("data.roles", not(hasItem("ADMIN")))
            .body("data.status", equalTo("ACTIVE"));

        // Address CRUD + invalid PIN rejected + Customer B blocked with 403
        given()
            .header("Authorization", "Bearer " + customerAToken)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "recipientName", "Ananya",
                "phoneNumber", uniquePhone(),
                "buildingDetails", "Flat 10",
                "street", "Temple Street",
                "area", "Mylapore",
                "city", "Chennai",
                "state", "Tamil Nadu",
                "postalCode", "INVALID",
                "addressType", "HOME"
            ))
            .when()
            .post("/api/v1/customer/addresses")
            .then()
            .statusCode(400)
            .body("errorCode", equalTo("VALIDATION_ERROR"));

        Number addressId = given()
            .header("Authorization", "Bearer " + customerAToken)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("recipientName", "Ananya Krishnan"),
                Map.entry("phoneNumber", uniquePhone()),
                Map.entry("buildingDetails", "Flat 10, Cauvery"),
                Map.entry("street", "South Mada Street"),
                Map.entry("area", "Mylapore"),
                Map.entry("city", "Chennai"),
                Map.entry("state", "Tamil Nadu"),
                Map.entry("postalCode", "600004"),
                Map.entry("addressType", "HOME"),
                Map.entry("defaultAddress", true)
            ))
            .when()
            .post("/api/v1/customer/addresses")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");

        given()
            .header("Authorization", "Bearer " + customerBToken)
            .when()
            .get("/api/v1/customer/addresses/" + addressId)
            .then()
            .statusCode(403)
            .body("errorCode", equalTo("FORBIDDEN"));
    }
}
