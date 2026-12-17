package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.DeliveryDtos.DeliveryActionReasonRequest;
import com.foodfly.dto.DeliveryDtos.DeliveryAssignmentView;
import com.foodfly.dto.DeliveryDtos.DeliveryDashboardResponse;
import com.foodfly.dto.DeliveryDtos.DeliveryEarningsSummaryResponse;
import com.foodfly.dto.DeliveryDtos.UpdateAvailabilityRequest;
import com.foodfly.dto.Phase9Dtos.UpdateGpsLocationRequest;
import com.foodfly.entity.DeliveryAvailabilityStatus;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.DeliveryPartnerService;
import com.foodfly.service.GpsTrackingService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Map;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Delivery Partner operational endpoints restricted to verified, active DELIVERY_PARTNER accounts.
 */
@Path("/api/v1")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.DELIVERY_PARTNER)
@Tag(name = "Delivery Partner", description = "Delivery partner dashboard, availability, assignments, lifecycle, and earnings")
public class DeliveryPartnerResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    DeliveryPartnerService deliveryPartnerService;

    @Inject
    GpsTrackingService gpsTrackingService;

    @Context
    HttpServerRequest httpRequest;

    @GET
    @Path("/delivery/dashboard")
    @Operation(summary = "Load delivery partner dashboard KPIs, active delivery, and eligible assignments")
    public Response getDashboard() {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        DeliveryDashboardResponse dashboard = deliveryPartnerService.getDashboard(partner);
        return Response.ok(ApiResponse.ok("Delivery dashboard loaded", dashboard)).build();
    }

    @PATCH
    @Path("/delivery/availability")
    @Operation(summary = "Toggle delivery partner availability between ONLINE and OFFLINE")
    public Response updateAvailability(@Valid UpdateAvailabilityRequest request) {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        DeliveryAvailabilityStatus status = deliveryPartnerService.updateAvailability(
            partner,
            request.status(),
            resolveIp()
        );
        return Response.ok(
            ApiResponse.ok("Availability updated to " + status, Map.of("availabilityStatus", status))
        ).build();
    }

    @GET
    @Path("/delivery/assignments")
    @Operation(summary = "List eligible delivery assignments for the partner")
    public Response listEligibleAssignments() {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        List<DeliveryAssignmentView> list = deliveryPartnerService.listEligibleAssignments(partner);
        return Response.ok(ApiResponse.ok("Eligible assignments retrieved", list)).build();
    }

    @POST
    @Path("/delivery/assignments/{assignmentId}/accept")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Accept a delivery assignment atomically")
    public Response acceptAssignment(@PathParam("assignmentId") Long assignmentId) {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        DeliveryAssignmentView view = deliveryPartnerService.acceptAssignment(partner, assignmentId, resolveIp());
        return Response.ok(ApiResponse.ok("Delivery assignment accepted", view)).build();
    }

    @POST
    @Path("/delivery/assignments/{assignmentId}/reject")
    @Operation(summary = "Reject an assigned delivery offer with optional reason")
    public Response rejectAssignment(
        @PathParam("assignmentId") Long assignmentId,
        @Valid DeliveryActionReasonRequest request
    ) {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        DeliveryAssignmentView view = deliveryPartnerService.rejectAssignment(
            partner,
            assignmentId,
            request == null ? null : request.reason(),
            resolveIp()
        );
        return Response.ok(ApiResponse.ok("Delivery assignment rejected", view)).build();
    }

    @POST
    @Path("/delivery/assignments/{assignmentId}/pickup")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Confirm order pickup from restaurant (requires order status READY_FOR_PICKUP)")
    public Response markPickedUp(@PathParam("assignmentId") Long assignmentId) {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        DeliveryAssignmentView view = deliveryPartnerService.markPickedUp(partner, assignmentId, resolveIp());
        return Response.ok(ApiResponse.ok("Order picked up", view)).build();
    }

    @POST
    @Path("/delivery/assignments/{assignmentId}/deliver")
    @Operation(summary = "Confirm order delivery completion and credit partner payout")
    public Response markDelivered(
        @PathParam("assignmentId") Long assignmentId,
        @Valid DeliveryActionReasonRequest request
    ) {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        DeliveryAssignmentView view = deliveryPartnerService.markDelivered(
            partner,
            assignmentId,
            request == null ? null : request.reason(),
            request == null ? null : request.codCashCollected(),
            resolveIp()
        );
        return Response.ok(ApiResponse.ok("Order marked as delivered", view)).build();
    }

    @POST
    @Path("/delivery/assignments/{assignmentId}/fail")
    @Operation(summary = "Report failed delivery")
    public Response markFailed(
        @PathParam("assignmentId") Long assignmentId,
        @Valid DeliveryActionReasonRequest request
    ) {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        DeliveryAssignmentView view = deliveryPartnerService.reportFailedOrCancelled(
            partner,
            assignmentId,
            request == null ? null : request.reason(),
            true,
            resolveIp()
        );
        return Response.ok(ApiResponse.ok("Delivery marked as failed", view)).build();
    }

    @POST
    @Path("/delivery/assignments/{assignmentId}/cancel")
    @Operation(summary = "Cancel active delivery assignment")
    public Response markCancelled(
        @PathParam("assignmentId") Long assignmentId,
        @Valid DeliveryActionReasonRequest request
    ) {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        DeliveryAssignmentView view = deliveryPartnerService.reportFailedOrCancelled(
            partner,
            assignmentId,
            request == null ? null : request.reason(),
            false,
            resolveIp()
        );
        return Response.ok(ApiResponse.ok("Delivery assignment cancelled", view)).build();
    }

    @GET
    @Path("/delivery/history")
    @Operation(summary = "Retrieve completed, cancelled, failed, and rejected delivery history")
    public Response getHistory() {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        List<DeliveryAssignmentView> history = deliveryPartnerService.getDeliveryHistory(partner);
        return Response.ok(ApiResponse.ok("Delivery history retrieved", history)).build();
    }

    @GET
    @Path("/delivery/earnings")
    @Operation(summary = "Retrieve daily, weekly, monthly, and total partner earnings ledger")
    public Response getEarnings() {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        DeliveryEarningsSummaryResponse summary = deliveryPartnerService.getEarningsSummary(partner);
        return Response.ok(ApiResponse.ok("Delivery earnings retrieved", summary)).build();
    }

    @POST
    @Path("/delivery/assignments/{assignmentId}/location")
    @Operation(summary = "Submit authenticated delivery partner GPS coordinates for active assignment")
    public Response updateLocation(
        @PathParam("assignmentId") Long assignmentId,
        @Valid UpdateGpsLocationRequest request
    ) {
        UserAccountEntity partner = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok(
            "Location updated",
            gpsTrackingService.updatePartnerLocation(partner, assignmentId, request)
        )).build();
    }

    private String resolveIp() {
        return httpRequest == null || httpRequest.remoteAddress() == null
            ? "127.0.0.1"
            : httpRequest.remoteAddress().host();
    }
}
