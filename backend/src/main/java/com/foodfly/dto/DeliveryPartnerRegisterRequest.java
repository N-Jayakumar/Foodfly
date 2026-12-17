package com.foodfly.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for delivery partner registration (enters PENDING_APPROVAL).
 */
public record DeliveryPartnerRegisterRequest(
    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
    String fullName,

    @NotBlank(message = "Email is required")
    @Email(message = "Provide a valid email address")
    @Size(max = 190, message = "Email cannot exceed 190 characters")
    String email,

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^(\\+91)?[6-9]\\d{9}$", message = "Provide a valid 10-digit Indian mobile number (optional +91 prefix)")
    String phone,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).+$",
        message = "Password must include uppercase, lowercase, number, and special character"
    )
    String password,

    @NotBlank(message = "Vehicle type is required")
    @Pattern(regexp = "^(BIKE|SCOOTER|BICYCLE|EV)$", message = "Vehicle type must be BIKE, SCOOTER, BICYCLE, or EV")
    String vehicleType,

    @NotBlank(message = "Vehicle registration number is required")
    @Size(min = 4, max = 32, message = "Vehicle number must be between 4 and 32 characters")
    String vehicleNumber,

    @NotBlank(message = "Driving license number is required")
    @Size(min = 6, max = 40, message = "Driving license number must be between 6 and 40 characters")
    String drivingLicenseNumber
) {}
