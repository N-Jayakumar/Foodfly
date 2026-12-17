package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.OrderDtos.CancelOrderRequest;
import com.foodfly.dto.OrderDtos.OrderDetailView;
import com.foodfly.dto.OrderDtos.OrderSummaryView;
import com.foodfly.dto.OrderDtos.ReorderResult;
import com.foodfly.dto.PaymentDtos.CreateCodOrderRequest;
import com.foodfly.dto.Phase10Dtos.SubmitReviewRequest;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.CustomerReviewAndSupportService;
import com.foodfly.service.GpsTrackingService;
import com.foodfly.service.OrderService;
import com.foodfly.service.PaymentService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Customer order history and immutable order detail endpoints.
 */
@Path("/api/v1/customer/orders")
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.CUSTOMER)
@Tag(name = "Customer Orders", description = "Customer order history and detail retrieval")
public class CustomerOrderResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    OrderService orderService;

    @Inject
    GpsTrackingService gpsTrackingService;

    @Inject
    CustomerReviewAndSupportService reviewService;

    @Inject
    PaymentService paymentService;

    @POST
    @Path("/cod")
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Place a Cash on Delivery (COD) order with payment status PENDING collection")
    public Response placeCodOrder(
        @Valid CreateCodOrderRequest request,
        @Context HttpServerRequest httpRequest
    ) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        String ipAddress = httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
        OrderDetailView detail = paymentService.placeCodOrder(customer, request, ipAddress);
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Cash on Delivery order placed successfully", detail))
            .build();
    }

    @GET
    @Operation(summary = "List orders placed by the authenticated customer")
    public Response listMyOrders() {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        List<OrderSummaryView> orders = orderService.listMyOrders(customer);
        return Response.ok(ApiResponse.ok("Orders retrieved successfully", orders)).build();
    }

    @GET
    @Path("/{orderId}")
    @Operation(summary = "Retrieve immutable details for a single customer order")
    public Response getMyOrder(@PathParam("orderId") Long orderId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        OrderDetailView detail = orderService.getMyOrderDetail(customer, orderId);
        return Response.ok(ApiResponse.ok("Order retrieved successfully", detail)).build();
    }

    @POST
    @Path("/{orderId}/reorder")
    @Operation(summary = "Re-add available items from a previous order into the customer's active cart")
    public Response reorder(@PathParam("orderId") Long orderId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        ReorderResult result = orderService.reorderToCart(customer, orderId);
        return Response.ok(ApiResponse.ok(result.summaryMessage(), result)).build();
    }

    @POST
    @Path("/{orderId}/cancel")
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Cancel a customer order according to configured cancellation rules")
    public Response cancelMyOrder(
        @PathParam("orderId") Long orderId,
        CancelOrderRequest request,
        @Context HttpServerRequest httpRequest
    ) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        String ipAddress = httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
        OrderDetailView detail = orderService.cancelMyOrder(
            customer,
            orderId,
            request == null ? null : request.reason(),
            request == null ? null : request.explanation(),
            ipAddress
        );
        return Response.ok(ApiResponse.ok("Order cancelled successfully", detail)).build();
    }

    @GET
    @Path("/{orderId}/tracking")
    @Operation(summary = "Fetch live/stale/unavailable GPS tracking state for customer's order")
    public Response getOrderTracking(@PathParam("orderId") Long orderId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Tracking retrieved",
            gpsTrackingService.getOrderTrackingForCustomer(customer, orderId)
        )).build();
    }

    @GET
    @Path("/{orderId}/review")
    @Operation(summary = "Get submitted review for customer's order if any")
    public Response getOrderReview(@PathParam("orderId") Long orderId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok("Order review retrieved", reviewService.getOrderReview(customer, orderId)))
            .build();
    }

    @POST
    @Path("/{orderId}/review")
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Submit rating and review for a DELIVERED customer order")
    public Response submitOrderReview(@PathParam("orderId") Long orderId, @Valid SubmitReviewRequest request) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Review submitted", reviewService.submitReview(customer, orderId, request)))
            .build();
    }
}
