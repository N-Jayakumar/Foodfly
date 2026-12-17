package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.UserProfileSummaryResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.ProfileService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Portal-specific onboarding status and approval-gated operational readiness endpoints.
 * Ensures unapproved Restaurant Owners and Delivery Partners cannot perform operational actions.
 */
@Path("/api/v1")
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Portal Onboarding Gates", description = "Approval status checks and active-only operational gates")
public class PortalOnboardingResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    ProfileService profileService;

    @GET
    @Path("/restaurant/onboarding/status")
    @RolesAllowed(RoleConstants.RESTAURANT_OWNER)
    @Operation(summary = "View Restaurant Owner onboarding approval status")
    public Response getRestaurantOnboardingStatus() {
        UserAccountEntity owner = currentUserService.requireAuthenticatedUser();
        UserProfileSummaryResponse summary = profileService.getProfile(owner);
        return Response.ok(ApiResponse.ok("Restaurant owner onboarding status retrieved", summary)).build();
    }

    @GET
    @Path("/restaurant/operations/status")
    @RolesAllowed(RoleConstants.RESTAURANT_OWNER)
    @Operation(summary = "Verify Restaurant Owner operational eligibility (requires ACTIVE approval)")
    public Response getRestaurantOperationalStatus() {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Restaurant owner account is approved for portal operations",
            Map.of("userId", owner.getId(), "status", owner.getStatus().name(), "operationsUnlocked", true)
        )).build();
    }

    @GET
    @Path("/delivery/onboarding/status")
    @RolesAllowed(RoleConstants.DELIVERY_PARTNER)
    @Operation(summary = "View Delivery Partner verification status")
    public Response getDeliveryOnboardingStatus() {
        UserAccountEntity partner = currentUserService.requireAuthenticatedUser();
        UserProfileSummaryResponse summary = profileService.getProfile(partner);
        return Response.ok(ApiResponse.ok("Delivery partner verification status retrieved", summary)).build();
    }

    @GET
    @Path("/delivery/assignments/eligibility")
    @RolesAllowed(RoleConstants.DELIVERY_PARTNER)
    @Operation(summary = "Verify Delivery Partner assignment eligibility (requires ACTIVE verification)")
    public Response getDeliveryEligibility() {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Delivery partner account is verified and eligible for assignments",
            Map.of("userId", partner.getId(), "status", partner.getStatus().name(), "assignmentsUnlocked", true)
        )).build();
    }
}
