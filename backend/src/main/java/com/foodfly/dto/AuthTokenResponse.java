package com.foodfly.dto;

/**
 * JWT authentication response containing access token, refresh token, and user summary.
 */
public record AuthTokenResponse(
    String accessToken,
    String refreshToken,
    String tokenType,
    long expiresInSeconds,
    UserProfileSummaryResponse user
) {}
