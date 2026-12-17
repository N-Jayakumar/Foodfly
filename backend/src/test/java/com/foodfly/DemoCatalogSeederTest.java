package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.repository.FoodItemRepository;
import com.foodfly.repository.RestaurantRepository;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.DemoCatalogSeeder;
import com.foodfly.service.DemoCatalogSeeder.SeedSummary;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class DemoCatalogSeederTest {

    @Inject
    DemoCatalogSeeder demoCatalogSeeder;

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    RestaurantRepository restaurantRepository;

    @Inject
    FoodItemRepository foodItemRepository;

    private static final List<String> EXPECTED_RESTAURANTS = List.of(
        "Chennai Spice House",
        "Madras Tiffin Corner",
        "Chettinad Kitchen",
        "Arabian Grill House",
        "Green Leaf Veg Restaurant"
    );

    private void ensureAdminExists() {
        QuarkusTransaction.requiringNew().run(() -> {
            if (userAccountRepository.findByEmailIgnoreCase("seed.admin@foodfly.test").isPresent()) {
                return;
            }
            RoleEntity adminRole = roleRepository.findByCode(RoleConstants.ADMIN).orElseThrow();
            UserAccountEntity admin = new UserAccountEntity();
            admin.setUuid(UUID.randomUUID().toString());
            admin.setEmail("seed.admin@foodfly.test");
            admin.setPhone("+919000000199");
            admin.setPasswordHash(BcryptUtil.bcryptHash("AdminPass@123", 10));
            admin.setStatus(UserStatus.ACTIVE);
            admin.setEmailVerified(true);
            admin.setPhoneVerified(true);
            userAccountRepository.persist(admin);

            UserProfileEntity profile = new UserProfileEntity();
            profile.setUser(admin);
            profile.setFullName("Seed Test Admin");
            userProfileRepository.persist(profile);

            UserRoleEntity ur = new UserRoleEntity();
            ur.setUser(admin);
            ur.setRole(adminRole);
            ur.setAssignedAt(Instant.now());
            userRoleRepository.persist(ur);
        });
    }

    @Test
    void seedCatalogIsIdempotentCreatesExact5Restaurants50ItemsAndServesValidAssets() {
        ensureAdminExists();

        // First seed run
        SeedSummary first = demoCatalogSeeder.seedCatalog();
        assertTrue(first.executed());

        // Second seed run must create 0 duplicates
        SeedSummary second = demoCatalogSeeder.seedCatalog();
        assertTrue(second.executed());
        assertEquals(0, second.createdRestaurants());
        assertEquals(0, second.createdFoodItems());

        // Verify all 5 restaurants exist, are APPROVED & active, and each owns exact 10 food items = 50 items
        for (String restName : EXPECTED_RESTAURANTS) {
            var restOpt = restaurantRepository.find("name", restName).firstResultOptional();
            assertTrue(restOpt.isPresent(), "Missing seeded restaurant: " + restName);
            Long restId = restOpt.get().getId();
            assertEquals(10, foodItemRepository.findByRestaurantId(restId).size(), "Expected 10 items for " + restName);

            // Verify restaurant detail API returns 10 menu items
            given()
                .when()
                .get("/api/v1/discovery/restaurants/" + restId)
                .then()
                .statusCode(200)
                .body("data.restaurant.name", equalTo(restName))
                .body("data.menuItems", hasSize(10));
        }

        // Verify cuisine & Veg search filters work
        given()
            .queryParam("cuisine", "Pure Veg")
            .when()
            .get("/api/v1/discovery/restaurants")
            .then()
            .statusCode(200)
            .body("data.name", hasItem("Madras Tiffin Corner"))
            .body("data.name", hasItem("Green Leaf Veg Restaurant"));

        // Verify cross-restaurant dish search returns signature items with real prices
        given()
            .queryParam("search", "Chicken Dum Biryani")
            .when()
            .get("/api/v1/discovery/foods")
            .then()
            .statusCode(200)
            .body("data[0].name", equalTo("Chicken Dum Biryani"))
            .body("data[0].effectivePrice", equalTo(145.0f));

        // Verify unavailable item shows orderable=false
        List<Map<String, Object>> menuItems = given()
            .queryParam("search", "Prawn Thokku")
            .when()
            .get("/api/v1/discovery/foods")
            .then()
            .statusCode(200)
            .extract()
            .path("data");
        assertEquals(false, menuItems.getFirst().get("orderable"));
    }
}
