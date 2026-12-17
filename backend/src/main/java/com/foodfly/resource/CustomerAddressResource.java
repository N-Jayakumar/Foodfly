package com.foodfly.resource;

import com.foodfly.dto.AddressRequest;
import com.foodfly.dto.AddressResponse;
import com.foodfly.dto.ApiResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.CustomerAddressService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * Customer-only saved delivery address CRUD endpoints with strict per-user ownership checks.
 */
@Path("/api/v1/customer/addresses")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed(RoleConstants.CUSTOMER)
@Tag(name = "Customer Addresses", description = "Customer saved delivery address management")
public class CustomerAddressResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    CustomerAddressService customerAddressService;

    @GET
    @Operation(summary = "List authenticated customer's saved addresses")
    public Response listAddresses() {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        List<AddressResponse> addresses = customerAddressService.listMyAddresses(customer);
        return Response.ok(ApiResponse.ok("Addresses retrieved successfully", addresses)).build();
    }

    @GET
    @Path("/{id}")
    @Operation(summary = "Retrieve a single saved address belonging to the authenticated customer")
    public Response getAddress(@PathParam("id") Long addressId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        AddressResponse address = customerAddressService.getMyAddress(customer, addressId);
        return Response.ok(ApiResponse.ok("Address retrieved successfully", address)).build();
    }

    @POST
    @Operation(summary = "Add a new delivery address")
    public Response createAddress(@Valid AddressRequest request) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        AddressResponse created = customerAddressService.createAddress(customer, request);
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Address added successfully", created))
            .build();
    }

    @PUT
    @Path("/{id}")
    @Operation(summary = "Update an existing delivery address")
    public Response updateAddress(@PathParam("id") Long addressId, @Valid AddressRequest request) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        AddressResponse updated = customerAddressService.updateAddress(customer, addressId, request);
        return Response.ok(ApiResponse.ok("Address updated successfully", updated)).build();
    }

    @PATCH
    @Path("/{id}/default")
    @Consumes(MediaType.WILDCARD)
    @Operation(summary = "Set an address as the customer's sole default delivery address")
    public Response setDefaultAddress(@PathParam("id") Long addressId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        AddressResponse updated = customerAddressService.setDefaultAddress(customer, addressId);
        return Response.ok(ApiResponse.ok("Default address updated", updated)).build();
    }

    @DELETE
    @Path("/{id}")
    @Operation(summary = "Delete a saved delivery address")
    public Response deleteAddress(@PathParam("id") Long addressId) {
        UserAccountEntity customer = currentUserService.requireActiveUser();
        customerAddressService.deleteAddress(customer, addressId);
        return Response.ok(ApiResponse.ok("Address deleted successfully", null)).build();
    }
}
