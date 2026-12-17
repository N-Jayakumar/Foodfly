package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.entity.UserStatus;
import java.time.Instant;
import java.util.List;

/**
 * Sanitized user and profile view returned across auth, profile, and admin APIs. Never exposes passwordHash.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserProfileSummaryResponse(
    Long id,
    String uuid,
    String email,
    String phone,
    UserStatus status,
    List<String> roles,
    String fullName,
    String avatarUrl,
    String preferredLanguage,
    String dietaryPreference,
    String businessName,
    String fssaiLicenseNumber,
    String vehicleType,
    String vehicleNumber,
    String drivingLicenseNumber,
    String onboardingNotes,
    boolean emailVerified,
    boolean phoneVerified,
    Instant lastLoginAt,
    Instant createdAt
) {}
