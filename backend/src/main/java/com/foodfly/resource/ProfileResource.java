package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.ChangePasswordRequest;
import com.foodfly.dto.UpdateProfileRequest;
import com.foodfly.dto.UserProfileSummaryResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.ProfileService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Authenticated user profile and password management endpoints shared across all four portals.
 */
@Path("/api/v1/users/me")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({
    RoleConstants.CUSTOMER,
    RoleConstants.RESTAURANT_OWNER,
    RoleConstants.DELIVERY_PARTNER,
    RoleConstants.ADMIN
})
@Tag(name = "User Profile", description = "Authenticated user profile retrieval, update, and password change")
public class ProfileResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    ProfileService profileService;

    @Context
    HttpServerRequest httpRequest;

    @GET
    @Operation(summary = "Retrieve current authenticated user profile and portal role")
    public Response getMyProfile() {
        UserAccountEntity user = currentUserService.requireAuthenticatedUser();
        UserProfileSummaryResponse profile = profileService.getProfile(user);
        return Response.ok(ApiResponse.ok("Profile retrieved successfully", profile)).build();
    }

    @PUT
    @Path("/profile")
    @Operation(summary = "Update permitted personal profile details")
    public Response updateMyProfile(@Valid UpdateProfileRequest request) {
        UserAccountEntity user = currentUserService.requireAuthenticatedUser();
        String ip = httpRequest != null && httpRequest.remoteAddress() != null
            ? httpRequest.remoteAddress().hostAddress()
            : null;
        UserProfileSummaryResponse updated = profileService.updateProfile(user, request, ip);
        return Response.ok(ApiResponse.ok("Profile updated successfully", updated)).build();
    }

    @PUT
    @Path("/password")
    @Operation(summary = "Change current user's password")
    public Response changePassword(@Valid ChangePasswordRequest request) {
        UserAccountEntity user = currentUserService.requireAuthenticatedUser();
        String ip = httpRequest != null && httpRequest.remoteAddress() != null
            ? httpRequest.remoteAddress().hostAddress()
            : null;
        profileService.changePassword(user, request, ip);
        return Response.ok(ApiResponse.ok("Password updated successfully", null)).build();
    }
}
