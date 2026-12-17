package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.Phase9Dtos.UpdateNotificationPreferencesRequest;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.service.NotificationService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/api/v1/notifications")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({"CUSTOMER", "RESTAURANT_OWNER", "DELIVERY_PARTNER", "ADMIN"})
@Tag(name = "Notifications", description = "In-app notification inbox, preferences, and read-status management")
public class NotificationResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    NotificationService notificationService;

    @GET
    @Operation(summary = "Fetch authenticated user's notifications with optional unread filter and pagination")
    public Response getInbox(
        @QueryParam("unreadOnly") @DefaultValue("false") boolean unreadOnly,
        @QueryParam("page") @DefaultValue("0") int page,
        @QueryParam("size") @DefaultValue("20") int size
    ) {
        UserAccountEntity user = currentUserService.requireActiveUser();
        return Response.ok(
            ApiResponse.ok("Notifications retrieved", notificationService.getInbox(user, unreadOnly, page, size))
        ).build();
    }

    @PATCH
    @Path("/{id}/read")
    @Operation(summary = "Mark a single notification as read")
    public Response markRead(@PathParam("id") Long id) {
        UserAccountEntity user = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok("Notification marked read", notificationService.markRead(user, id))).build();
    }

    @PATCH
    @Path("/read-all")
    @Operation(summary = "Mark all unread notifications as read")
    public Response markAllRead() {
        UserAccountEntity user = currentUserService.requireActiveUser();
        int updated = notificationService.markAllRead(user);
        return Response.ok(ApiResponse.ok("Notifications marked read", Map.of("updatedCount", updated))).build();
    }

    @DELETE
    @Path("/{id}")
    @Operation(summary = "Delete a notification owned by the authenticated user")
    public Response deleteNotification(@PathParam("id") Long id) {
        UserAccountEntity user = currentUserService.requireActiveUser();
        notificationService.deleteNotification(user, id);
        return Response.ok(ApiResponse.ok("Notification deleted", null)).build();
    }

    @DELETE
    @Operation(summary = "Clear all notifications owned by the authenticated user")
    public Response clearAll() {
        UserAccountEntity user = currentUserService.requireActiveUser();
        long deleted = notificationService.clearAll(user);
        return Response.ok(ApiResponse.ok("Notifications cleared", Map.of("deletedCount", deleted))).build();
    }

    @GET
    @Path("/preferences")
    @Operation(summary = "Get notification preferences for the authenticated user")
    public Response getPreferences() {
        UserAccountEntity user = currentUserService.requireActiveUser();
        return Response.ok(ApiResponse.ok("Notification preferences retrieved", notificationService.getPreferences(user)))
            .build();
    }

    @PUT
    @Path("/preferences")
    @Operation(summary = "Update notification preferences for the authenticated user")
    public Response updatePreferences(@Valid UpdateNotificationPreferencesRequest request) {
        UserAccountEntity user = currentUserService.requireActiveUser();
        return Response.ok(
            ApiResponse.ok(
                "Notification preferences updated",
                notificationService.updatePreferences(user, request)
            )
        ).build();
    }
}
