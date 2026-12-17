package com.foodfly.service;

import com.foodfly.config.FoodFlyConfig;
import com.foodfly.dto.MediaUploadResponse;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

/**
 * Validates and persists uploaded restaurant, category, and food images on local storage.
 */
@ApplicationScoped
public class MediaStorageService {

    private static final Set<String> ALLOWED_FOLDERS = Set.of("restaurants", "categories", "foods");

    @Inject
    FoodFlyConfig foodFlyConfig;

    public MediaUploadResponse storeImage(String folder, String originalFilename, byte[] bytes) {
        String normalizedFolder = folder == null ? "" : folder.trim().toLowerCase();
        if (!ALLOWED_FOLDERS.contains(normalizedFolder)) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Upload folder must be one of: restaurants, categories, foods"
            );
        }

        if (bytes == null || bytes.length == 0) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Uploaded image file cannot be empty"
            );
        }

        long maxBytes = foodFlyConfig.storage().maxFileSizeBytes();
        if (bytes.length > maxBytes) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Image exceeds maximum allowed size of " + maxBytes + " bytes"
            );
        }

        DetectedImage detected = detectImageType(bytes);
        if (detected == null) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.VALIDATION_ERROR,
                "Invalid image content. Only JPEG, PNG, and WebP images are supported"
            );
        }

        String storedFilename = UUID.randomUUID() + "." + detected.extension();
        Path root = Path.of(foodFlyConfig.storage().uploadDir()).toAbsolutePath().normalize();
        Path targetDir = root.resolve(normalizedFolder).normalize();
        Path targetFile = targetDir.resolve(storedFilename).normalize();

        if (!targetFile.startsWith(targetDir)) {
            throw new ApiException(Response.Status.BAD_REQUEST, ErrorCode.BAD_REQUEST, "Invalid target path");
        }

        try {
            Files.createDirectories(targetDir);
            Files.write(targetFile, bytes);
        } catch (IOException ex) {
            throw new ApiException(
                Response.Status.INTERNAL_SERVER_ERROR,
                ErrorCode.INTERNAL_SERVER_ERROR,
                "Failed to persist uploaded image"
            );
        }

        String url = "/api/v1/media/files/" + normalizedFolder + "/" + storedFilename;
        return new MediaUploadResponse(url, storedFilename, normalizedFolder, detected.mimeType(), bytes.length);
    }

    public LoadedImage loadImage(String folder, String filename) {
        String normalizedFolder = folder == null ? "" : folder.trim().toLowerCase();
        if (!ALLOWED_FOLDERS.contains(normalizedFolder) || filename == null || filename.contains("..")) {
            throw new ApiException(Response.Status.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND, "Media file not found");
        }

        Path root = Path.of(foodFlyConfig.storage().uploadDir()).toAbsolutePath().normalize();
        Path folderPath = root.resolve(normalizedFolder).normalize();
        Path filePath = folderPath.resolve(filename).normalize();

        if (!filePath.startsWith(folderPath) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new ApiException(Response.Status.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND, "Media file not found");
        }

        try {
            byte[] bytes = Files.readAllBytes(filePath);
            DetectedImage detected = detectImageType(bytes);
            String mime = detected != null ? detected.mimeType() : "application/octet-stream";
            return new LoadedImage(bytes, mime);
        } catch (IOException ex) {
            throw new ApiException(
                Response.Status.INTERNAL_SERVER_ERROR,
                ErrorCode.INTERNAL_SERVER_ERROR,
                "Unable to read media file"
            );
        }
    }

    private DetectedImage detectImageType(byte[] bytes) {
        // JPEG: FF D8 FF
        if (bytes.length >= 3
            && (bytes[0] & 0xFF) == 0xFF
            && (bytes[1] & 0xFF) == 0xD8
            && (bytes[2] & 0xFF) == 0xFF) {
            return new DetectedImage("jpg", "image/jpeg");
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (bytes.length >= 8
            && (bytes[0] & 0xFF) == 0x89
            && bytes[1] == 0x50
            && bytes[2] == 0x4E
            && bytes[3] == 0x47
            && bytes[4] == 0x0D
            && bytes[5] == 0x0A
            && bytes[6] == 0x1A
            && bytes[7] == 0x0A) {
            return new DetectedImage("png", "image/png");
        }
        // WebP: RIFF....WEBP
        if (bytes.length >= 12
            && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
            && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return new DetectedImage("webp", "image/webp");
        }
        return null;
    }

    private record DetectedImage(String extension, String mimeType) {}

    public record LoadedImage(byte[] bytes, String contentType) {}
}
