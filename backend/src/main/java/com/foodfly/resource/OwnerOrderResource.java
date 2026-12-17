package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.OwnerDtos.OrderStatusTransitionRequest;
import com.foodfly.dto.OwnerDtos.OwnerOrderDetail;
import com.foodfly.dto.OwnerDtos.PagedOwnerOrdersResponse;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.OwnerOrderService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Restaurant Owner order management endpoints with strict restaurant ownership and lifecycle checks.
 */
@Path("/api/v1/owner/restaurants")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.RESTAURANT_OWNER)
@Tag(name = "Owner Orders", description = "Restaurant Owner order management and lifecycle transitions")
public class OwnerOrderResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    OwnerOrderService ownerOrderService;

    @Context
    HttpServerRequest httpRequest;

    @GET
    @Path("/{restaurantId}/orders")
    @Operation(summary = "List, filter, search, sort, and paginate orders for an owned restaurant")
    public Response listOrders(
        @PathParam("restaurantId") Long restaurantId,
        @QueryParam("status") OrderStatus status,
        @QueryParam("search") String search,
        @QueryParam("sortBy") @DefaultValue("newest") String sortBy,
        @QueryParam("page") @DefaultValue("0") int page,
        @QueryParam("size") @DefaultValue("10") int size
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        PagedOwnerOrdersResponse orders = ownerOrderService.listOrders(
            owner,
            restaurantId,
            status,
            search,
            sortBy,
            page,
            size
        );
        return Response.ok(ApiResponse.ok("Owner orders retrieved", orders)).build();
    }

    @GET
    @Path("/{restaurantId}/orders/{orderId}")
    @Operation(summary = "Retrieve full order details and status history for an owned restaurant")
    public Response getOrderDetail(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("orderId") Long orderId
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        OwnerOrderDetail detail = ownerOrderService.getOrderDetail(owner, restaurantId, orderId);
        return Response.ok(ApiResponse.ok("Order detail retrieved", detail)).build();
    }

    @PATCH
    @Path("/{restaurantId}/orders/{orderId}/status")
    @Operation(summary = "Transition order status (CONFIRMED/PLACED -> ACCEPTED -> PREPARING -> READY_FOR_PICKUP or REJECTED/CANCELLED)")
    public Response transitionStatus(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("orderId") Long orderId,
        @Valid OrderStatusTransitionRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        String ipAddress = httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
        OwnerOrderDetail updated = ownerOrderService.transitionOrderStatus(
            owner,
            restaurantId,
            orderId,
            request,
            ipAddress
        );
        return Response.ok(ApiResponse.ok("Order status updated", updated)).build();
    }
}
