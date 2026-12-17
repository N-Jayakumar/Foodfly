package com.foodfly.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Permitted profile fields editable by the authenticated user. Privileged fields are intentionally excluded.
 */
public record UpdateProfileRequest(
    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
    String fullName,

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^(\\+91)?[6-9]\\d{9}$", message = "Provide a valid 10-digit Indian mobile number (optional +91 prefix)")
    String phone,

    @Size(max = 512, message = "Avatar URL cannot exceed 512 characters")
    @Pattern(regexp = "^(|https?://.+)$", message = "Avatar URL must start with http:// or https://")
    String avatarUrl,

    @Pattern(regexp = "^(en|ta|hi)$", message = "Preferred language must be en, ta, or hi")
    String preferredLanguage,

    @Size(max = 32, message = "Dietary preference cannot exceed 32 characters")
    String dietaryPreference,

    @Size(max = 140, message = "Business name cannot exceed 140 characters")
    String businessName,

    @Pattern(regexp = "^(|[0-9]{14})$", message = "FSSAI license number must be 14 digits")
    String fssaiLicenseNumber,

    @Pattern(regexp = "^(|BIKE|SCOOTER|BICYCLE|EV)$", message = "Vehicle type must be BIKE, SCOOTER, BICYCLE, or EV")
    String vehicleType,

    @Size(max = 32, message = "Vehicle number cannot exceed 32 characters")
    String vehicleNumber,

    @Size(max = 40, message = "Driving license number cannot exceed 40 characters")
    String drivingLicenseNumber
) {}
