package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.LoyaltyService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/api/v1/customer/rewards")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Loyalty & Rewards", description = "Customer loyalty points and admin configuration")
public class LoyaltyResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    LoyaltyService loyaltyService;

    @GET
    @RolesAllowed(RoleConstants.CUSTOMER)
    @Operation(summary = "Get authenticated customer's loyalty points balance, tier, and transactions")
    public Response getMyRewards() {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.ok(
            ApiResponse.ok("Rewards retrieved", loyaltyService.getCustomerRewards(customer))
        ).build();
    }
}
