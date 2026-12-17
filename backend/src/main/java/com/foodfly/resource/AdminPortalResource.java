package com.foodfly.resource;

import com.foodfly.dto.AdminPortalDtos.AdminCouponRequest;
import com.foodfly.dto.AdminPortalDtos.AdminCouponStatusRequest;
import com.foodfly.dto.AdminPortalDtos.CreateRefundRequest;
import com.foodfly.dto.AdminPortalDtos.CreateSupportTicketRequest;
import com.foodfly.dto.AdminPortalDtos.RefundDecisionRequest;
import com.foodfly.dto.AdminPortalDtos.UpdateSupportTicketRequest;
import com.foodfly.dto.ApiResponse;
import com.foodfly.entity.OrderStatus;
import com.foodfly.entity.PaymentStatus;
import com.foodfly.entity.SupportTicketStatus;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.AdminPortalService;
import com.foodfly.service.GpsTrackingService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.LocalDate;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Admin Portal operational endpoints for platform overview, delivery partners, orders,
 * payments/refunds, coupons, support tickets, and analytics.
 */
@Path("/api/v1/admin")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.ADMIN)
@Tag(name = "Admin Portal", description = "Complete administrative operations, governance, and analytics")
public class AdminPortalResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    AdminPortalService adminPortalService;

    @Inject
    GpsTrackingService gpsTrackingService;

    @Context
    HttpServerRequest httpRequest;

    @GET
    @Path("/overview")
    @Operation(summary = "Platform-wide KPIs with optional date-range filter")
    public Response getOverview(
        @QueryParam("from") String from,
        @QueryParam("to") String to
    ) {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Admin overview loaded",
            adminPortalService.getOverview(parseDate(from), parseDate(to))
        )).build();
    }

    @GET
    @Path("/delivery-partners")
    @Operation(summary = "List delivery partners with vehicle, availability, and performance metrics")
    public Response listDeliveryPartners(@QueryParam("status") UserStatus status) {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Delivery partners retrieved",
            adminPortalService.listDeliveryPartners(status)
        )).build();
    }

    @GET
    @Path("/orders")
    @Operation(summary = "Search and filter platform orders with pagination")
    public Response listOrders(
        @QueryParam("status") OrderStatus status,
        @QueryParam("search") String search,
        @QueryParam("from") String from,
        @QueryParam("to") String to,
        @QueryParam("page") @DefaultValue("0") @Min(0) int page,
        @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size
    ) {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Platform orders retrieved",
            adminPortalService.listOrders(status, search, parseDate(from), parseDate(to), page, size)
        )).build();
    }

    @GET
    @Path("/orders/{orderId}")
    @Operation(summary = "View full order details, associations, payment/refund status, and timeline")
    public Response getOrderDetail(@PathParam("orderId") Long orderId) {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Order detail retrieved",
            adminPortalService.getOrderDetail(orderId)
        )).build();
    }

    @GET
    @Path("/orders/{orderId}/tracking")
    @Operation(summary = "Fetch live tracking status for any order (Admin)")
    public Response getAdminOrderTracking(@PathParam("orderId") Long orderId) {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Tracking retrieved",
            gpsTrackingService.getOrderTrackingForAdmin(orderId)
        )).build();
    }

    @GET
    @Path("/payments")
    @Operation(summary = "List payment transactions for monitoring and reconciliation")
    public Response listPayments(@QueryParam("status") PaymentStatus status) {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Payment transactions retrieved",
            adminPortalService.listPayments(status)
        )).build();
    }

    @GET
    @Path("/refunds")
    @Operation(summary = "List refund requests and decisions")
    public Response listRefunds() {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Refund requests retrieved",
            adminPortalService.listRefunds()
        )).build();
    }

    @POST
    @Path("/refunds")
    @Operation(summary = "Create a refund request for a CAPTURED payment with duplicate prevention")
    public Response createRefund(@Valid CreateRefundRequest request) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok(
                "Refund request created",
                adminPortalService.createRefundRequest(admin, request, resolveIp())
            ))
            .build();
    }

    @PATCH
    @Path("/refunds/{refundId}/decision")
    @Operation(summary = "Approve or reject a refund request (never marks COMPLETED without gateway confirmation)")
    public Response decideRefund(
        @PathParam("refundId") Long refundId,
        @Valid RefundDecisionRequest request
    ) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Refund decision recorded",
            adminPortalService.decideRefund(admin, refundId, request, resolveIp())
        )).build();
    }

    @GET
    @Path("/coupons")
    @Operation(summary = "List all promotional coupons")
    public Response listCoupons() {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Coupons retrieved",
            adminPortalService.listCoupons()
        )).build();
    }

    @POST
    @Path("/coupons")
    @Operation(summary = "Create a new promotional coupon")
    public Response createCoupon(@Valid AdminCouponRequest request) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok(
                "Coupon created",
                adminPortalService.createCoupon(admin, request, resolveIp())
            ))
            .build();
    }

    @PUT
    @Path("/coupons/{couponId}")
    @Operation(summary = "Update an existing promotional coupon")
    public Response updateCoupon(
        @PathParam("couponId") Long couponId,
        @Valid AdminCouponRequest request
    ) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Coupon updated",
            adminPortalService.updateCoupon(admin, couponId, request, resolveIp())
        )).build();
    }

    @PATCH
    @Path("/coupons/{couponId}/status")
    @Operation(summary = "Enable or disable a coupon")
    public Response updateCouponStatus(
        @PathParam("couponId") Long couponId,
        @Valid AdminCouponStatusRequest request
    ) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Coupon status updated",
            adminPortalService.updateCouponStatus(admin, couponId, Boolean.TRUE.equals(request.active()), resolveIp())
        )).build();
    }

    @GET
    @Path("/support-tickets")
    @Operation(summary = "List customer/partner support tickets")
    public Response listSupportTickets(@QueryParam("status") SupportTicketStatus status) {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Support tickets retrieved",
            adminPortalService.listSupportTickets(status)
        )).build();
    }

    @POST
    @Path("/support-tickets")
    @Operation(summary = "Create a support ticket")
    public Response createSupportTicket(@Valid CreateSupportTicketRequest request) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok(
                "Support ticket created",
                adminPortalService.createSupportTicket(admin, request, resolveIp())
            ))
            .build();
    }

    @PATCH
    @Path("/support-tickets/{ticketId}")
    @Operation(summary = "Update support ticket status, assignment, admin notes, and resolution")
    public Response updateSupportTicket(
        @PathParam("ticketId") Long ticketId,
        @Valid UpdateSupportTicketRequest request
    ) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Support ticket updated",
            adminPortalService.updateSupportTicket(admin, ticketId, request, resolveIp())
        )).build();
    }

    @GET
    @Path("/analytics")
    @Operation(summary = "Retrieve platform-wide sales, order, restaurant, delivery, and cancellation analytics")
    public Response getAnalytics(
        @QueryParam("from") String from,
        @QueryParam("to") String to
    ) {
        currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Admin analytics loaded",
            adminPortalService.getAnalytics(parseDate(from), parseDate(to))
        )).build();
    }

    private static LocalDate parseDate(String raw) {
        return raw == null || raw.isBlank() ? null : LocalDate.parse(raw.trim());
    }

    private String resolveIp() {
        return httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
    }
}
