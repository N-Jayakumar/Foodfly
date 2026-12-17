package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.foodfly.dto.InventoryAdjustRequest.InventoryDeductionRequest;
import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.InventoryService;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class RestaurantAndFoodTest {

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    InventoryService inventoryService;

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private String uniquePhone() {
        long num = 9200000000L + Math.abs(UUID.randomUUID().getMostSignificantBits() % 700000000L);
        return String.valueOf(num);
    }

    private String seedActiveUserAndLogin(String roleCode) {
        String sfx = uniqueSuffix();
        String email = roleCode.toLowerCase() + "." + sfx + "@foodfly.test";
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
    void fullRestaurantMenuCustomizationInventoryAndDiscoveryLifecycle() {
        String owner1Token = seedActiveUserAndLogin(RoleConstants.RESTAURANT_OWNER);
        String owner2Token = seedActiveUserAndLogin(RoleConstants.RESTAURANT_OWNER);
        String adminToken = seedActiveUserAndLogin(RoleConstants.ADMIN);

        String restName = "Saravana Tiffin " + uniqueSuffix();

        // Scenario A: Approved owner creates restaurant, updates hours, uploads image, submits
        Number restIdNum = given()
            .header("Authorization", "Bearer " + owner1Token)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("name", restName),
                Map.entry("description", "Authentic South Indian tiffin and filter coffee in Adyar, Chennai."),
                Map.entry("contactPhone", "9876543210"),
                Map.entry("contactEmail", "contact@" + uniqueSuffix() + ".in"),
                Map.entry("addressLine", "14 LB Road"),
                Map.entry("locality", "Adyar"),
                Map.entry("city", "Chennai"),
                Map.entry("state", "Tamil Nadu"),
                Map.entry("postalCode", "600020"),
                Map.entry("latitude", 13.0067),
                Map.entry("longitude", 80.2572),
                Map.entry("cuisineCategories", List.of("South Indian", "Tiffin")),
                Map.entry("openingTime", "07:00:00"),
                Map.entry("closingTime", "22:30:00"),
                Map.entry("estimatedPrepMinutes", 20),
                Map.entry("minimumOrderAmount", 99.00),
                Map.entry("submitForApproval", false)
            ))
            .when()
            .post("/api/v1/owner/restaurants")
            .then()
            .statusCode(201)
            .body("data.approvalStatus", equalTo("DRAFT"))
            .extract()
            .path("data.id");
        long restId = restIdNum.longValue();

        // Valid PNG image upload (8-byte PNG header + dummy bytes)
        byte[] validPng = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
        };
        String uploadedUrl = given()
            .header("Authorization", "Bearer " + owner1Token)
            .multiPart("folder", "foods")
            .multiPart("file", "dosa.png", validPng, "image/png")
            .when()
            .post("/api/v1/media/upload")
            .then()
            .statusCode(201)
            .extract()
            .path("data.url");

        // Invalid non-image upload rejected
        given()
            .header("Authorization", "Bearer " + owner1Token)
            .multiPart("folder", "foods")
            .multiPart("file", "fake.png", "not-an-image".getBytes(), "image/png")
            .when()
            .post("/api/v1/media/upload")
            .then()
            .statusCode(400);

        // Submit restaurant for approval
        given()
            .header("Authorization", "Bearer " + owner1Token)
            .when()
            .post("/api/v1/owner/restaurants/" + restId + "/submit")
            .then()
            .statusCode(200)
            .body("data.approvalStatus", equalTo("PENDING_APPROVAL"));

        // Scenario G: Unauthorized second owner cannot edit or read owner1's restaurant
        given()
            .header("Authorization", "Bearer " + owner2Token)
            .when()
            .get("/api/v1/owner/restaurants/" + restId)
            .then()
            .statusCode(403)
            .body("errorCode", equalTo("FORBIDDEN"));

        // Pending restaurant is NOT visible in customer discovery
        given()
            .queryParam("search", restName)
            .when()
            .get("/api/v1/discovery/restaurants")
            .then()
            .statusCode(200)
            .body("data", hasSize(0));

        // Scenario B: Admin approves restaurant -> becomes visible to customers
        given()
            .header("Authorization", "Bearer " + adminToken)
            .contentType(ContentType.JSON)
            .body(Map.of("decision", "APPROVE", "notes", "Verified outlet"))
            .when()
            .patch("/api/v1/admin/restaurants/" + restId + "/approval")
            .then()
            .statusCode(200)
            .body("data.approvalStatus", equalTo("APPROVED"));

        given()
            .queryParam("search", restName)
            .when()
            .get("/api/v1/discovery/restaurants")
            .then()
            .statusCode(200)
            .body("data", hasSize(1))
            .body("data[0].name", equalTo(restName));

        // Scenario C: Categories CRUD + reassignment delete
        Number cat1IdNum = given()
            .header("Authorization", "Bearer " + owner1Token)
            .contentType(ContentType.JSON)
            .body(Map.of("name", "Dosa", "description", "Crispy dosas", "displayOrder", 1, "active", true))
            .when()
            .post("/api/v1/owner/restaurants/" + restId + "/categories")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");
        long cat1Id = cat1IdNum.longValue();

        Number cat2IdNum = given()
            .header("Authorization", "Bearer " + owner1Token)
            .contentType(ContentType.JSON)
            .body(Map.of("name", "South Indian Tiffin", "displayOrder", 2, "active", true))
            .when()
            .post("/api/v1/owner/restaurants/" + restId + "/categories")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");
        long cat2Id = cat2IdNum.longValue();

        // Discount price > price rejected
        given()
            .header("Authorization", "Bearer " + owner1Token)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("categoryId", cat1Id),
                Map.entry("name", "Ghee Roast"),
                Map.entry("description", "Crispy ghee dosa with sambar"),
                Map.entry("price", 120.00),
                Map.entry("discountPrice", 150.00),
                Map.entry("dietaryType", "VEG"),
                Map.entry("prepTimeMinutes", 12),
                Map.entry("available", true),
                Map.entry("bestseller", true),
                Map.entry("featured", false),
                Map.entry("customizationEnabled", true),
                Map.entry("stockQuantity", 10),
                Map.entry("lowStockThreshold", 3),
                Map.entry("trackInventory", true)
            ))
            .when()
            .post("/api/v1/owner/restaurants/" + restId + "/foods")
            .then()
            .statusCode(400);

        // Create valid food item with uploaded image
        Number foodIdNum = given()
            .header("Authorization", "Bearer " + owner1Token)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("categoryId", cat1Id),
                Map.entry("name", "Ghee Roast"),
                Map.entry("description", "Crispy ghee dosa with sambar"),
                Map.entry("imageUrl", uploadedUrl),
                Map.entry("price", 140.00),
                Map.entry("discountPrice", 120.00),
                Map.entry("dietaryType", "VEG"),
                Map.entry("prepTimeMinutes", 12),
                Map.entry("available", true),
                Map.entry("bestseller", true),
                Map.entry("featured", false),
                Map.entry("customizationEnabled", true),
                Map.entry("stockQuantity", 10),
                Map.entry("lowStockThreshold", 3),
                Map.entry("trackInventory", true)
            ))
            .when()
            .post("/api/v1/owner/restaurants/" + restId + "/foods")
            .then()
            .statusCode(201)
            .body("data.effectivePrice", equalTo(120.0F))
            .extract()
            .path("data.id");
        long foodId = foodIdNum.longValue();

        // Deleting non-empty category without reassignment is prevented (409)
        given()
            .header("Authorization", "Bearer " + owner1Token)
            .when()
            .delete("/api/v1/owner/restaurants/" + restId + "/categories/" + cat1Id)
            .then()
            .statusCode(409);

        // Deleting with reassignToCategoryId succeeds
        given()
            .header("Authorization", "Bearer " + owner1Token)
            .queryParam("reassignToCategoryId", cat2Id)
            .when()
            .delete("/api/v1/owner/restaurants/" + restId + "/categories/" + cat1Id)
            .then()
            .statusCode(200);

        // Scenario D: Customization group & authoritative backend calculation
        Number largeOptIdNum = given()
            .header("Authorization", "Bearer " + owner1Token)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "name", "Size",
                "required", true,
                "minSelections", 1,
                "maxSelections", 1,
                "displayOrder", 0,
                "options", List.of(
                    Map.of("name", "Regular", "additionalPrice", 0.00, "defaultOption", true, "available", true, "displayOrder", 0),
                    Map.of("name", "Family Roast", "additionalPrice", 50.00, "defaultOption", false, "available", true, "displayOrder", 1)
                )
            ))
            .when()
            .post("/api/v1/owner/restaurants/" + restId + "/foods/" + foodId + "/customizations")
            .then()
            .statusCode(201)
            .extract()
            .path("data.options[1].id");
        long largeOptId = largeOptIdNum.longValue();

        // Customer calculates quote: 120 + 50 = 170 * 2 = 340
        given()
            .contentType(ContentType.JSON)
            .body(Map.of("selectedOptionIds", List.of(largeOptId), "quantity", 2))
            .when()
            .post("/api/v1/discovery/foods/" + foodId + "/quote")
            .then()
            .statusCode(200)
            .body("data.baseUnitPrice", equalTo(120.0F))
            .body("data.customizationTotalPerUnit", equalTo(50.0F))
            .body("data.calculatedLineTotal", equalTo(340.0F));

        // Idempotent inventory deduction: 10 -> deduct 7 -> 3 (triggers low stock); repeat same key -> still 3!
        String idempKey = "order-test-" + uniqueSuffix();
        var inv1 = inventoryService.deductStockIdempotent(null, foodId, new InventoryDeductionRequest(7, idempKey, "ORD-1"));
        assertEquals(3, inv1.stockQuantity());
        var inv2 = inventoryService.deductStockIdempotent(null, foodId, new InventoryDeductionRequest(7, idempKey, "ORD-1"));
        assertEquals(3, inv2.stockQuantity());

        // Dashboard shows low-stock alert
        given()
            .header("Authorization", "Bearer " + owner1Token)
            .when()
            .get("/api/v1/owner/restaurants/" + restId + "/dashboard")
            .then()
            .statusCode(200)
            .body("data.lowStockAlertsCount", equalTo(1));

        // Scenario E & F: Stock reduced to 0 -> item becomes unavailable and quote is rejected
        given()
            .header("Authorization", "Bearer " + owner1Token)
            .contentType(ContentType.JSON)
            .body(Map.of("quantityDelta", -3, "notes", "Sold out in store"))
            .when()
            .post("/api/v1/owner/restaurants/" + restId + "/foods/" + foodId + "/inventory/adjust")
            .then()
            .statusCode(200)
            .body("data.outOfStock", equalTo(true));

        given()
            .when()
            .get("/api/v1/discovery/foods/" + foodId)
            .then()
            .statusCode(200)
            .body("data.orderable", equalTo(false));

        given()
            .contentType(ContentType.JSON)
            .body(Map.of("selectedOptionIds", List.of(largeOptId), "quantity", 1))
            .when()
            .post("/api/v1/discovery/foods/" + foodId + "/quote")
            .then()
            .statusCode(400);

        // Scenario H: Admin deactivates restaurant -> disappears from discovery
        given()
            .header("Authorization", "Bearer " + adminToken)
            .contentType(ContentType.JSON)
            .body(Map.of("active", false, "notes", "Temporary maintenance"))
            .when()
            .patch("/api/v1/admin/restaurants/" + restId + "/status")
            .then()
            .statusCode(200)
            .body("data.active", equalTo(false));

        given()
            .queryParam("search", restName)
            .when()
            .get("/api/v1/discovery/restaurants")
            .then()
            .statusCode(200)
            .body("data", hasSize(0));
    }
}
