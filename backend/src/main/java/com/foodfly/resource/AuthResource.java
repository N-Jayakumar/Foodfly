package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.AuthTokenResponse;
import com.foodfly.dto.CustomerRegisterRequest;
import com.foodfly.dto.DeliveryPartnerRegisterRequest;
import com.foodfly.dto.ForgotPasswordRequest;
import com.foodfly.dto.ForgotPasswordResponse;
import com.foodfly.dto.LoginRequest;
import com.foodfly.dto.LogoutRequest;
import com.foodfly.dto.RefreshTokenRequest;
import com.foodfly.dto.ResetPasswordRequest;
import com.foodfly.dto.RestaurantOwnerRegisterRequest;
import com.foodfly.dto.UserProfileSummaryResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.AuthService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Public and authenticated endpoints for registration, JWT login, refresh, logout, and password reset.
 */
@Path("/api/v1/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Authentication", description = "Portal registration, JWT session management, and password recovery")
public class AuthResource {

    @Inject
    AuthService authService;

    @Inject
    CurrentUserService currentUserService;

    @Context
    HttpServerRequest httpRequest;

    @POST
    @Path("/register/customer")
    @PermitAll
    @Operation(summary = "Register a new Customer account")
    public Response registerCustomer(@Valid CustomerRegisterRequest request) {
        UserProfileSummaryResponse created = authService.registerCustomer(request, resolveClientIp());
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Customer registered successfully", created))
            .build();
    }

    @POST
    @Path("/register/restaurant-owner")
    @PermitAll
    @Operation(summary = "Register a Restaurant Owner account (enters PENDING_APPROVAL)")
    public Response registerRestaurantOwner(@Valid RestaurantOwnerRegisterRequest request) {
        UserProfileSummaryResponse created = authService.registerRestaurantOwner(request, resolveClientIp());
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Restaurant owner registration submitted for admin approval", created))
            .build();
    }

    @POST
    @Path("/register/delivery-partner")
    @PermitAll
    @Operation(summary = "Register a Delivery Partner account (enters PENDING_APPROVAL)")
    public Response registerDeliveryPartner(@Valid DeliveryPartnerRegisterRequest request) {
        UserProfileSummaryResponse created = authService.registerDeliveryPartner(request, resolveClientIp());
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Delivery partner registration submitted for admin verification", created))
            .build();
    }

    @POST
    @Path("/login")
    @PermitAll
    @Operation(summary = "Authenticate with email and password to receive JWT and refresh tokens")
    public Response login(
        @Valid LoginRequest request,
        @HeaderParam("User-Agent") String userAgent
    ) {
        AuthTokenResponse tokens = authService.login(request, resolveClientIp(), userAgent);
        return Response.ok(ApiResponse.ok("Login successful", tokens)).build();
    }

    @POST
    @Path("/refresh")
    @PermitAll
    @Operation(summary = "Rotate a valid refresh token for a fresh JWT access token")
    public Response refresh(
        @Valid RefreshTokenRequest request,
        @HeaderParam("User-Agent") String userAgent
    ) {
        AuthTokenResponse tokens = authService.refreshToken(request, resolveClientIp(), userAgent);
        return Response.ok(ApiResponse.ok("Session refreshed successfully", tokens)).build();
    }

    @POST
    @Path("/logout")
    @RolesAllowed({
        RoleConstants.CUSTOMER,
        RoleConstants.RESTAURANT_OWNER,
        RoleConstants.DELIVERY_PARTNER,
        RoleConstants.ADMIN
    })
    @Operation(summary = "Revoke active refresh tokens and invalidate the current JWT session")
    public Response logout(LogoutRequest request) {
        UserAccountEntity user = currentUserService.requireAuthenticatedUser();
        String refreshToken = request != null ? request.refreshToken() : null;
        authService.logout(user, refreshToken, resolveClientIp());
        return Response.ok(ApiResponse.ok("Logged out successfully", null)).build();
    }

    @POST
    @Path("/forgot-password")
    @PermitAll
    @Operation(summary = "Initiate a secure token-based password reset")
    public Response forgotPassword(@Valid ForgotPasswordRequest request) {
        ForgotPasswordResponse result = authService.initiatePasswordReset(request, resolveClientIp());
        return Response.ok(ApiResponse.ok(result.notice(), result)).build();
    }

    @POST
    @Path("/reset-password")
    @PermitAll
    @Operation(summary = "Complete password reset using a valid single-use reset token")
    public Response resetPassword(@Valid ResetPasswordRequest request) {
        authService.resetPassword(request, resolveClientIp());
        return Response.ok(ApiResponse.ok("Password has been reset successfully. Please log in with your new password.", null)).build();
    }

    private String resolveClientIp() {
        if (httpRequest != null && httpRequest.remoteAddress() != null) {
            return httpRequest.remoteAddress().hostAddress();
        }
        return null;
    }
}
