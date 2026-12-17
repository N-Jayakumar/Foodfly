package com.foodfly;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;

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
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ProfileAddressAndAdminTest {

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    RoleRepository roleRepository;

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private String uniquePhone() {
        long num = 9100000000L + Math.abs(UUID.randomUUID().getMostSignificantBits() % 800000000L);
        return String.valueOf(num);
    }

    private String seedAdminAndLogin() {
        String sfx = uniqueSuffix();
        String email = "admin." + sfx + "@foodfly.test";
        String phone = "+91" + uniquePhone();

        QuarkusTransaction.requiringNew().run(() -> {
            RoleEntity adminRole = roleRepository.findByCode(RoleConstants.ADMIN).orElseThrow();
            UserAccountEntity admin = new UserAccountEntity();
            admin.setUuid(UUID.randomUUID().toString());
            admin.setEmail(email);
            admin.setPhone(phone);
            admin.setPasswordHash(BcryptUtil.bcryptHash("AdminPass@123", 10));
            admin.setStatus(UserStatus.ACTIVE);
            admin.setEmailVerified(true);
            admin.setPhoneVerified(true);
            userAccountRepository.persist(admin);

            UserProfileEntity profile = new UserProfileEntity();
            profile.setUser(admin);
            profile.setFullName("Admin " + sfx);
            userProfileRepository.persist(profile);

            UserRoleEntity ur = new UserRoleEntity();
            ur.setUser(admin);
            ur.setRole(adminRole);
            ur.setAssignedAt(Instant.now());
            userRoleRepository.persist(ur);
        });

        return given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", "AdminPass@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");
    }

    @Test
    void customerProfileAddressesAndCrossUserIdorProtectionWorkEndToEnd() {
        String sfx = uniqueSuffix();
        String custAEmail = "custa." + sfx + "@foodfly.test";
        String custBEmail = "custb." + sfx + "@foodfly.test";

        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Meera Krishnan",
                "email", custAEmail,
                "phone", uniquePhone(),
                "password", "CustPass@123"
            ))
            .when()
            .post("/api/v1/auth/register/customer")
            .then()
            .statusCode(201);

        given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Arjun Balaji",
                "email", custBEmail,
                "phone", uniquePhone(),
                "password", "CustPass@123"
            ))
            .when()
            .post("/api/v1/auth/register/customer")
            .then()
            .statusCode(201);

        String tokenA = given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", custAEmail, "password", "CustPass@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");

        String tokenB = given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", custBEmail, "password", "CustPass@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");

        // Update profile & change password
        String updatedPhone = uniquePhone();
        given()
            .header("Authorization", "Bearer " + tokenA)
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Meera K",
                "phone", updatedPhone,
                "preferredLanguage", "ta",
                "dietaryPreference", "VEG"
            ))
            .when()
            .put("/api/v1/users/me/profile")
            .then()
            .statusCode(200)
            .body("data.fullName", equalTo("Meera K"))
            .body("data.preferredLanguage", equalTo("ta"));

        given()
            .header("Authorization", "Bearer " + tokenA)
            .contentType(ContentType.JSON)
            .body(Map.of("currentPassword", "CustPass@123", "newPassword", "CustNew@456"))
            .when()
            .put("/api/v1/users/me/password")
            .then()
            .statusCode(200);

        // Add first address (becomes default automatically)
        Number addr1IdNum = given()
            .header("Authorization", "Bearer " + tokenA)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("recipientName", "Meera K"),
                Map.entry("phoneNumber", updatedPhone),
                Map.entry("buildingDetails", "Flat 2A, Kaveri"),
                Map.entry("street", "1st Avenue"),
                Map.entry("area", "Indira Nagar"),
                Map.entry("city", "Chennai"),
                Map.entry("state", "Tamil Nadu"),
                Map.entry("postalCode", "600020"),
                Map.entry("landmark", "Near Adyar Signal"),
                Map.entry("addressType", "HOME"),
                Map.entry("defaultAddress", false)
            ))
            .when()
            .post("/api/v1/customer/addresses")
            .then()
            .statusCode(201)
            .body("data.defaultAddress", equalTo(true))
            .body("data.serviceZoneCode", equalTo("CHENNAI_CORE"))
            .extract()
            .path("data.id");
        long addr1Id = addr1IdNum.longValue();

        // Add second address marked default -> clears first default
        Number addr2IdNum = given()
            .header("Authorization", "Bearer " + tokenA)
            .contentType(ContentType.JSON)
            .body(Map.ofEntries(
                Map.entry("recipientName", "Meera Office"),
                Map.entry("phoneNumber", updatedPhone),
                Map.entry("buildingDetails", "Tidel Park Tower B"),
                Map.entry("street", "Rajiv Gandhi Salai"),
                Map.entry("area", "Taramani"),
                Map.entry("city", "Chennai"),
                Map.entry("state", "Tamil Nadu"),
                Map.entry("postalCode", "600113"),
                Map.entry("addressType", "WORK"),
                Map.entry("defaultAddress", true)
            ))
            .when()
            .post("/api/v1/customer/addresses")
            .then()
            .statusCode(201)
            .body("data.defaultAddress", equalTo(true))
            .extract()
            .path("data.id");
        long addr2Id = addr2IdNum.longValue();

        // Verify only 1 default address exists (addr2 is default, addr1 is not)
        given()
            .header("Authorization", "Bearer " + tokenA)
            .when()
            .get("/api/v1/customer/addresses")
            .then()
            .statusCode(200)
            .body("data", hasSize(2))
            .body("data[0].id", equalTo((int) addr2Id))
            .body("data[0].defaultAddress", equalTo(true))
            .body("data[1].defaultAddress", equalTo(false));

        // Switch default back to addr1
        given()
            .header("Authorization", "Bearer " + tokenA)
            .when()
            .patch("/api/v1/customer/addresses/" + addr1Id + "/default")
            .then()
            .statusCode(200)
            .body("data.defaultAddress", equalTo(true));

        // Scenario F: Customer B cannot read, update, or delete Customer A's address (IDOR -> 403)
        given()
            .header("Authorization", "Bearer " + tokenB)
            .when()
            .get("/api/v1/customer/addresses/" + addr1Id)
            .then()
            .statusCode(403)
            .body("errorCode", equalTo("FORBIDDEN"));

        given()
            .header("Authorization", "Bearer " + tokenB)
            .when()
            .delete("/api/v1/customer/addresses/" + addr1Id)
            .then()
            .statusCode(403);

        // Delete addr1 -> addr2 auto-promoted back to default
        given()
            .header("Authorization", "Bearer " + tokenA)
            .when()
            .delete("/api/v1/customer/addresses/" + addr1Id)
            .then()
            .statusCode(200);

        given()
            .header("Authorization", "Bearer " + tokenA)
            .when()
            .get("/api/v1/customer/addresses")
            .then()
            .statusCode(200)
            .body("data", hasSize(1))
            .body("data[0].defaultAddress", equalTo(true));
    }

    @Test
    void adminCanListFilterApproveAndSuspendUsersWithAuditLogs() {
        String adminToken = seedAdminAndLogin();
        String sfx = uniqueSuffix();
        String ownerEmail = "approve.owner." + sfx + "@foodfly.test";

        Number ownerIdNum = given()
            .contentType(ContentType.JSON)
            .body(Map.of(
                "fullName", "Ramesh Owner",
                "email", ownerEmail,
                "phone", uniquePhone(),
                "password", "OwnerPass@123",
                "businessName", "Mylapore Dosai",
                "fssaiLicenseNumber", "12423008000555"
            ))
            .when()
            .post("/api/v1/auth/register/restaurant-owner")
            .then()
            .statusCode(201)
            .extract()
            .path("data.id");
        long ownerId = ownerIdNum.longValue();

        // Admin filters by role and search
        given()
            .header("Authorization", "Bearer " + adminToken)
            .queryParam("role", "RESTAURANT_OWNER")
            .queryParam("search", sfx)
            .when()
            .get("/api/v1/admin/users")
            .then()
            .statusCode(200)
            .body("data", hasSize(1))
            .body("data[0].email", equalTo(ownerEmail))
            .body("data[0].status", equalTo("PENDING_APPROVAL"));

        // Admin approves restaurant owner
        given()
            .header("Authorization", "Bearer " + adminToken)
            .contentType(ContentType.JSON)
            .body(Map.of("decision", "APPROVE", "notes", "FSSAI verified"))
            .when()
            .patch("/api/v1/admin/users/" + ownerId + "/approval")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("ACTIVE"))
            .body("data.onboardingNotes", equalTo("FSSAI verified"));

        // Owner logs in and operational gate is now unlocked
        String ownerToken = given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", ownerEmail, "password", "OwnerPass@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(200)
            .extract()
            .path("data.accessToken");

        given()
            .header("Authorization", "Bearer " + ownerToken)
            .when()
            .get("/api/v1/restaurant/operations/status")
            .then()
            .statusCode(200)
            .body("data.operationsUnlocked", equalTo(true));

        // Admin suspends owner -> existing JWT rejected immediately and new login blocked
        given()
            .header("Authorization", "Bearer " + adminToken)
            .contentType(ContentType.JSON)
            .body(Map.of("status", "SUSPENDED", "reason", "Compliance hold"))
            .when()
            .patch("/api/v1/admin/users/" + ownerId + "/status")
            .then()
            .statusCode(200)
            .body("data.status", equalTo("SUSPENDED"));

        given()
            .header("Authorization", "Bearer " + ownerToken)
            .when()
            .get("/api/v1/users/me")
            .then()
            .statusCode(401);

        given()
            .contentType(ContentType.JSON)
            .body(Map.of("email", ownerEmail, "password", "OwnerPass@123"))
            .when()
            .post("/api/v1/auth/login")
            .then()
            .statusCode(403)
            .body("errorCode", equalTo("ACCOUNT_SUSPENDED"));

        // Audit logs capture approval and status actions
        given()
            .header("Authorization", "Bearer " + adminToken)
            .when()
            .get("/api/v1/admin/audit-logs")
            .then()
            .statusCode(200)
            .body("data.size()", greaterThanOrEqualTo(2))
            .body("data.action", hasItem("ADMIN_ONBOARDING_APPROVED"))
            .body("data.action", hasItem("ADMIN_USER_STATUS_UPDATED"));
    }
}
