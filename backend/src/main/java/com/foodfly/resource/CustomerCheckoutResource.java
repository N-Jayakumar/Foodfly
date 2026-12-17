package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.CheckoutDtos.CheckoutQuoteRequest;
import com.foodfly.dto.CheckoutDtos.CheckoutQuoteResponse;
import com.foodfly.dto.CheckoutDtos.CouponSummaryView;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.CheckoutService;
import com.foodfly.service.CouponService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Customer checkout quote and coupon discovery endpoints.
 */
@Path("/api/v1/customer/checkout")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.CUSTOMER)
@Tag(name = "Customer Checkout", description = "Authoritative checkout bill calculation and coupon validation")
public class CustomerCheckoutResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    CheckoutService checkoutService;

    @Inject
    CouponService couponService;

    @POST
    @Path("/quote")
    @Operation(summary = "Compute authoritative checkout bill, taxes, delivery fee, and readiness")
    public Response quoteCheckout(@Valid CheckoutQuoteRequest request) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        CheckoutQuoteResponse quote = checkoutService.quoteCheckout(customer, request);
        return Response.ok(ApiResponse.ok("Checkout quote calculated", quote)).build();
    }

    @GET
    @Path("/coupons")
    @Operation(summary = "List currently active promotional coupons")
    public Response listAvailableCoupons(@QueryParam("restaurantId") Long restaurantId) {
        currentUserService.requireActiveUser();
        List<CouponSummaryView> coupons = couponService.listAvailableCoupons(restaurantId);
        return Response.ok(ApiResponse.ok("Available coupons retrieved", coupons)).build();
    }
}
