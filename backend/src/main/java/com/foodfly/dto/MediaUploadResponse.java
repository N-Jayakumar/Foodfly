package com.foodfly.dto;

public record MediaUploadResponse(
    String url,
    String filename,
    String folder,
    String contentType,
    long sizeBytes
) {}
