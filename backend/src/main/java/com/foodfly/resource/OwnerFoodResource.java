package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.CustomizationGroupRequest;
import com.foodfly.dto.CustomizationGroupResponse;
import com.foodfly.dto.FoodCategoryRequest;
import com.foodfly.dto.FoodCategoryResponse;
import com.foodfly.dto.FoodItemRequest;
import com.foodfly.dto.FoodItemResponse;
import com.foodfly.dto.InventoryAdjustRequest;
import com.foodfly.dto.InventoryAdjustRequest.InventoryHistoryResponse;
import com.foodfly.dto.InventoryAdjustRequest.InventoryItemResponse;
import com.foodfly.entity.DietaryType;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.FoodCatalogService;
import com.foodfly.service.FoodCatalogService.PagedFoodsResult;
import com.foodfly.service.FoodCustomizationService;
import com.foodfly.service.InventoryService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Owner-scoped APIs for food categories, menu items, customizations, and live inventory.
 */
@Path("/api/v1/owner/restaurants")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.RESTAURANT_OWNER)
@Tag(name = "Owner Menu & Inventory", description = "Food categories, dishes, customizations, and inventory APIs")
public class OwnerFoodResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    FoodCatalogService foodCatalogService;

    @Inject
    FoodCustomizationService foodCustomizationService;

    @Inject
    InventoryService inventoryService;

    // -------------------------------------------------------------------------
    // Categories
    // -------------------------------------------------------------------------

    @GET
    @Path("/{restaurantId}/categories")
    @Operation(summary = "List food categories for an owned restaurant")
    public Response listCategories(@PathParam("restaurantId") Long restaurantId) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        List<FoodCategoryResponse> categories = foodCatalogService.listOwnerCategories(owner, restaurantId);
        return Response.ok(ApiResponse.ok("Categories retrieved successfully", categories)).build();
    }

    @POST
    @Path("/{restaurantId}/categories")
    @Operation(summary = "Create a new food category")
    public Response createCategory(
        @PathParam("restaurantId") Long restaurantId,
        @Valid FoodCategoryRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        FoodCategoryResponse created = foodCatalogService.createCategory(owner, restaurantId, request);
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Category created successfully", created))
            .build();
    }

    @PUT
    @Path("/{restaurantId}/categories/{categoryId}")
    @Operation(summary = "Update a food category")
    public Response updateCategory(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("categoryId") Long categoryId,
        @Valid FoodCategoryRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        FoodCategoryResponse updated = foodCatalogService.updateCategory(owner, restaurantId, categoryId, request);
        return Response.ok(ApiResponse.ok("Category updated successfully", updated)).build();
    }

    @PATCH
    @Path("/{restaurantId}/categories/{categoryId}/active")
    @Operation(summary = "Activate or deactivate a food category")
    public Response toggleCategoryActive(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("categoryId") Long categoryId,
        @Valid OwnerRestaurantResource.ToggleStateRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        FoodCategoryResponse updated = foodCatalogService.setCategoryActive(
            owner,
            restaurantId,
            categoryId,
            request.enabled()
        );
        return Response.ok(ApiResponse.ok("Category status updated", updated)).build();
    }

    @DELETE
    @Path("/{restaurantId}/categories/{categoryId}")
    @Operation(summary = "Delete a food category (supports optional reassignment target)")
    public Response deleteCategory(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("categoryId") Long categoryId,
        @QueryParam("reassignToCategoryId") Long reassignToCategoryId
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        foodCatalogService.deleteCategory(owner, restaurantId, categoryId, reassignToCategoryId);
        return Response.ok(ApiResponse.ok("Category deleted successfully", null)).build();
    }

    // -------------------------------------------------------------------------
    // Food Items
    // -------------------------------------------------------------------------

    @GET
    @Path("/{restaurantId}/foods")
    @Operation(summary = "Search and filter food items in an owned restaurant")
    public Response listFoods(
        @PathParam("restaurantId") Long restaurantId,
        @QueryParam("page") @DefaultValue("0") @Min(0) int page,
        @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size,
        @QueryParam("categoryId") Long categoryId,
        @QueryParam("dietaryType") DietaryType dietaryType,
        @QueryParam("availableOnly") Boolean availableOnly,
        @QueryParam("search") String search
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        PagedFoodsResult result = foodCatalogService.listOwnerFoods(
            owner,
            restaurantId,
            page,
            size,
            categoryId,
            dietaryType,
            availableOnly,
            search
        );
        return Response.ok(ApiResponse.ok("Food items retrieved successfully", result.items(), result.meta())).build();
    }

    @GET
    @Path("/{restaurantId}/foods/{foodId}")
    @Operation(summary = "Get full details for a food item")
    public Response getFood(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("foodId") Long foodId
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        FoodItemResponse item = foodCatalogService.getOwnerFoodDetail(owner, restaurantId, foodId);
        return Response.ok(ApiResponse.ok("Food item retrieved", item)).build();
    }

    @POST
    @Path("/{restaurantId}/foods")
    @Operation(summary = "Add a new food item")
    public Response createFood(
        @PathParam("restaurantId") Long restaurantId,
        @Valid FoodItemRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        FoodItemResponse created = foodCatalogService.createFoodItem(owner, restaurantId, request);
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Food item added successfully", created))
            .build();
    }

    @PUT
    @Path("/{restaurantId}/foods/{foodId}")
    @Operation(summary = "Update an existing food item")
    public Response updateFood(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("foodId") Long foodId,
        @Valid FoodItemRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        FoodItemResponse updated = foodCatalogService.updateFoodItem(owner, restaurantId, foodId, request);
        return Response.ok(ApiResponse.ok("Food item updated successfully", updated)).build();
    }

    @PATCH
    @Path("/{restaurantId}/foods/{foodId}/availability")
    @Operation(summary = "Toggle food item availability")
    public Response toggleFoodAvailability(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("foodId") Long foodId,
        @Valid OwnerRestaurantResource.ToggleStateRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        FoodItemResponse updated = foodCatalogService.updateFoodAvailability(
            owner,
            restaurantId,
            foodId,
            request.enabled()
        );
        return Response.ok(ApiResponse.ok("Food availability updated", updated)).build();
    }

    @DELETE
    @Path("/{restaurantId}/foods/{foodId}")
    @Operation(summary = "Delete a food item")
    public Response deleteFood(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("foodId") Long foodId
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        foodCatalogService.deleteFoodItem(owner, restaurantId, foodId);
        return Response.ok(ApiResponse.ok("Food item deleted successfully", null)).build();
    }

    // -------------------------------------------------------------------------
    // Customizations
    // -------------------------------------------------------------------------

    @GET
    @Path("/{restaurantId}/foods/{foodId}/customizations")
    @Operation(summary = "List customization groups and options for a food item")
    public Response listCustomizations(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("foodId") Long foodId
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        foodCatalogService.getOwnerFoodDetail(owner, restaurantId, foodId);
        List<CustomizationGroupResponse> groups = foodCustomizationService.listGroupsForFood(foodId);
        return Response.ok(ApiResponse.ok("Customizations retrieved", groups)).build();
    }

    @POST
    @Path("/{restaurantId}/foods/{foodId}/customizations")
    @Operation(summary = "Add a customization group and options to a food item")
    public Response createCustomizationGroup(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("foodId") Long foodId,
        @Valid CustomizationGroupRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        CustomizationGroupResponse created = foodCustomizationService.createGroup(owner, restaurantId, foodId, request);
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Customization group created", created))
            .build();
    }

    @PUT
    @Path("/{restaurantId}/foods/{foodId}/customizations/{groupId}")
    @Operation(summary = "Update a customization group and its options")
    public Response updateCustomizationGroup(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("foodId") Long foodId,
        @PathParam("groupId") Long groupId,
        @Valid CustomizationGroupRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        CustomizationGroupResponse updated = foodCustomizationService.updateGroup(
            owner,
            restaurantId,
            foodId,
            groupId,
            request
        );
        return Response.ok(ApiResponse.ok("Customization group updated", updated)).build();
    }

    @DELETE
    @Path("/{restaurantId}/foods/{foodId}/customizations/{groupId}")
    @Operation(summary = "Delete a customization group")
    public Response deleteCustomizationGroup(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("foodId") Long foodId,
        @PathParam("groupId") Long groupId
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        foodCustomizationService.deleteGroup(owner, restaurantId, foodId, groupId);
        return Response.ok(ApiResponse.ok("Customization group deleted", null)).build();
    }

    // -------------------------------------------------------------------------
    // Inventory
    // -------------------------------------------------------------------------

    @GET
    @Path("/{restaurantId}/inventory")
    @Operation(summary = "List inventory stock levels for all food items in the restaurant")
    public Response listInventory(@PathParam("restaurantId") Long restaurantId) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        List<InventoryItemResponse> items = inventoryService.listRestaurantInventory(owner, restaurantId);
        return Response.ok(ApiResponse.ok("Inventory retrieved", items)).build();
    }

    @GET
    @Path("/{restaurantId}/inventory/low-stock")
    @Operation(summary = "List low-stock and out-of-stock alerts")
    public Response listLowStock(@PathParam("restaurantId") Long restaurantId) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        List<InventoryItemResponse> items = inventoryService.listLowStockAlerts(owner, restaurantId);
        return Response.ok(ApiResponse.ok("Low-stock alerts retrieved", items)).build();
    }

    @GET
    @Path("/{restaurantId}/inventory/history")
    @Operation(summary = "View inventory stock adjustment and deduction history")
    public Response listInventoryHistory(
        @PathParam("restaurantId") Long restaurantId,
        @QueryParam("page") @DefaultValue("0") @Min(0) int page,
        @QueryParam("size") @DefaultValue("25") @Min(1) @Max(100) int size
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        List<InventoryHistoryResponse> history = inventoryService.listInventoryHistory(owner, restaurantId, page, size);
        return Response.ok(ApiResponse.ok("Inventory history retrieved", history)).build();
    }

    @POST
    @Path("/{restaurantId}/foods/{foodId}/inventory/adjust")
    @Operation(summary = "Manually adjust stock quantity and threshold for a food item")
    public Response adjustStock(
        @PathParam("restaurantId") Long restaurantId,
        @PathParam("foodId") Long foodId,
        @Valid InventoryAdjustRequest request
    ) {
        UserAccountEntity owner = currentUserService.requireActiveUser();
        InventoryItemResponse updated = inventoryService.adjustStock(owner, restaurantId, foodId, request);
        return Response.ok(ApiResponse.ok("Inventory stock adjusted", updated)).build();
    }
}
