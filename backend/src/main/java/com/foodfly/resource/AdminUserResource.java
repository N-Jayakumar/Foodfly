package com.foodfly.resource;

import com.foodfly.dto.AdminApprovalDecisionRequest;
import com.foodfly.dto.AdminAuditLogResponse;
import com.foodfly.dto.AdminUserStatusUpdateRequest;
import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.UserProfileSummaryResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.AdminUserService;
import com.foodfly.service.AdminUserService.PagedUsersResult;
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
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Admin-only user management, role filtering, onboarding approvals, and audit log endpoints.
 */
@Path("/api/v1/admin")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.ADMIN)
@Tag(name = "Admin User Management", description = "Authorized administrative user governance and approvals")
public class AdminUserResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    AdminUserService adminUserService;

    @Context
    HttpServerRequest httpRequest;

    @GET
    @Path("/users")
    @Operation(summary = "List registered users with pagination, role filter, status filter, and search")
    public Response listUsers(
        @QueryParam("page") @DefaultValue("0") @Min(0) int page,
        @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size,
        @QueryParam("role") String role,
        @QueryParam("status") UserStatus status,
        @QueryParam("search") String search
    ) {
        currentUserService.requireActiveUser();
        PagedUsersResult result = adminUserService.listUsers(page, size, role, status, search);
        return Response.ok(ApiResponse.ok("Users retrieved successfully", result.items(), result.meta())).build();
    }

    @GET
    @Path("/users/{id}")
    @Operation(summary = "Retrieve detailed user information by ID")
    public Response getUser(@PathParam("id") Long userId) {
        currentUserService.requireActiveUser();
        UserProfileSummaryResponse detail = adminUserService.getUserDetail(userId);
        return Response.ok(ApiResponse.ok("User details retrieved successfully", detail)).build();
    }

    @PATCH
    @Path("/users/{id}/status")
    @Operation(summary = "Activate, deactivate, or suspend a user account")
    public Response updateUserStatus(
        @PathParam("id") Long userId,
        @Valid AdminUserStatusUpdateRequest request
    ) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        UserProfileSummaryResponse updated = adminUserService.updateUserStatus(
            admin,
            userId,
            request,
            resolveClientIp()
        );
        return Response.ok(ApiResponse.ok("User account status updated", updated)).build();
    }

    @PATCH
    @Path("/users/{id}/approval")
    @Operation(summary = "Approve or reject pending Restaurant Owner / Delivery Partner onboarding")
    public Response decideOnboarding(
        @PathParam("id") Long userId,
        @Valid AdminApprovalDecisionRequest request
    ) {
        UserAccountEntity admin = currentUserService.requireActiveUser();
        UserProfileSummaryResponse updated = adminUserService.decideOnboarding(
            admin,
            userId,
            request,
            resolveClientIp()
        );
        return Response.ok(ApiResponse.ok("Onboarding decision recorded", updated)).build();
    }

    @GET
    @Path("/audit-logs")
    @Operation(summary = "List recent security and administrative audit logs")
    public Response listAuditLogs(
        @QueryParam("page") @DefaultValue("0") @Min(0) int page,
        @QueryParam("size") @DefaultValue("25") @Min(1) @Max(100) int size
    ) {
        currentUserService.requireActiveUser();
        List<AdminAuditLogResponse> logs = adminUserService.listRecentAuditLogs(page, size);
        return Response.ok(ApiResponse.ok("Audit logs retrieved successfully", logs)).build();
    }

    private String resolveClientIp() {
        if (httpRequest != null && httpRequest.remoteAddress() != null) {
            return httpRequest.remoteAddress().hostAddress();
        }
        return null;
    }
}
