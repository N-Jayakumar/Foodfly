package com.foodfly.resource;

import com.foodfly.dto.ApiResponse;
import com.foodfly.dto.MediaUploadResponse;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.security.CurrentUserService;
import com.foodfly.security.RoleConstants;
import com.foodfly.service.MediaStorageService;
import com.foodfly.service.MediaStorageService.LoadedImage;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.nio.file.Files;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

/**
 * Handles validated image uploads and public serving for restaurants, categories, and food items.
 */
@Path("/api/v1/media")
@Tag(name = "Media Storage", description = "Validated image upload and retrieval")
public class MediaUploadResource {

    @Inject
    CurrentUserService currentUserService;

    @Inject
    MediaStorageService mediaStorageService;

    @POST
    @Path("/upload")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Produces(MediaType.APPLICATION_JSON)
    @RolesAllowed({RoleConstants.RESTAURANT_OWNER, RoleConstants.ADMIN})
    @Operation(summary = "Upload a JPEG, PNG, or WebP image for restaurants, categories, or foods")
    public Response uploadImage(
        @RestForm("folder") String folder,
        @RestForm("file") FileUpload file
    ) {
        currentUserService.requireActiveUser();
        if (file == null || file.uploadedFile() == null) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Image file is required"
            );
        }

        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file.uploadedFile());
        } catch (IOException ex) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Unable to read uploaded file"
            );
        }

        MediaUploadResponse uploaded = mediaStorageService.storeImage(folder, file.fileName(), bytes);
        return Response.status(Response.Status.CREATED)
            .entity(ApiResponse.ok("Image uploaded successfully", uploaded))
            .build();
    }

    @GET
    @Path("/files/{folder}/{filename}")
    @PermitAll
    @Operation(summary = "Retrieve an uploaded image")
    public Response getImage(
        @PathParam("folder") String folder,
        @PathParam("filename") String filename
    ) {
        LoadedImage image = mediaStorageService.loadImage(folder, filename);
        return Response.ok(image.bytes(), image.contentType())
            .header("Cache-Control", "public, max-age=86400")
            .build();
    }
}
