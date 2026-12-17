package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.LoyaltyService;
import com.foodfly.service.LoyaltyService.AdjustPointsRequest;
import com.foodfly.service.LoyaltyService.UpdateLoyaltyConfigRequest;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/api/v1/admin/rewards")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Admin Loyalty & Rewards", description = "Admin loyalty & rewards configuration")
public class AdminRewardsResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    LoyaltyService loyaltyService;

    @Context
    HttpServerRequest httpRequest;

    @GET
    @Path("/config")
    @RolesAllowed(RoleConstants.ADMIN)
    @Operation(summary = "Get platform loyalty & rewards configuration")
    public Response getAdminConfig() {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok("Rewards config retrieved", loyaltyService.getConfig())).build();
    }

    @PUT
    @Path("/config")
    @RolesAllowed(RoleConstants.ADMIN)
    @Operation(summary = "Update platform loyalty & rewards configuration")
    public Response updateAdminConfig(@Valid UpdateLoyaltyConfigRequest request) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        String ip = httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
        return Response.ok(
            ApiResponse.ok("Rewards config updated", loyaltyService.updateConfig(admin, request, ip))
        ).build();
    }

    @GET
    @Path("/accounts")
    @RolesAllowed(RoleConstants.ADMIN)
    @Operation(summary = "List customer loyalty balances and membership tiers")
    public Response listAccounts() {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok("Loyalty accounts retrieved", loyaltyService.listAllAccounts())).build();
    }

    @GET
    @Path("/transactions")
    @RolesAllowed(RoleConstants.ADMIN)
    @Operation(summary = "List recent loyalty point ledger transactions")
    public Response listTransactions() {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok("Loyalty transactions retrieved", loyaltyService.listRecentTransactions())).build();
    }

    @POST
    @Path("/adjust")
    @RolesAllowed(RoleConstants.ADMIN)
    @Operation(summary = "Manually adjust a customer's loyalty points with mandatory audit reason")
    public Response adjustPoints(@Valid AdjustPointsRequest request) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        String ip = httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
        return Response.ok(
            ApiResponse.ok("Loyalty points adjusted", loyaltyService.adjustCustomerPoints(admin, request, ip))
        ).build();
    }

    @POST
    @Path("/expire-stale")
    @Consumes(MediaType.WILDCARD)
    @RolesAllowed(RoleConstants.ADMIN)
    @Operation(summary = "Run loyalty points expiry sweep")
    public Response expireStale() {
        currentUserService.requireActiveUser();
        int expiredCount = loyaltyService.expireStalePoints();
        return Response.ok(ApiResponse.ok("Loyalty expiry processed", java.util.Map.of("expiredEntries", expiredCount))).build();
    }
}
