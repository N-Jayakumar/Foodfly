package com.foodfly.dto;

import com.foodfly.entity.AddressType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
    @NotBlank(message = "Recipient name is required")
    @Size(min = 2, max = 120, message = "Recipient name must be between 2 and 120 characters")
    String recipientName,

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^(\\+91)?[6-9]\\d{9}$", message = "Provide a valid 10-digit Indian mobile number")
    String phoneNumber,

    @NotBlank(message = "House/building details are required")
    @Size(min = 2, max = 160, message = "Building details must be between 2 and 160 characters")
    String buildingDetails,

    @NotBlank(message = "Street is required")
    @Size(min = 2, max = 160, message = "Street must be between 2 and 160 characters")
    String street,

    @NotBlank(message = "Area/locality is required")
    @Size(min = 2, max = 120, message = "Area must be between 2 and 120 characters")
    String area,

    @NotBlank(message = "City is required")
    @Size(min = 2, max = 80, message = "City must be between 2 and 80 characters")
    String city,

    @NotBlank(message = "State is required")
    @Size(min = 2, max = 80, message = "State must be between 2 and 80 characters")
    String state,

    @NotBlank(message = "Postal code is required")
    @Pattern(regexp = "^[1-9][0-9]{5}$", message = "Provide a valid 6-digit Indian PIN code")
    String postalCode,

    @Size(max = 160, message = "Landmark cannot exceed 160 characters")
    String landmark,

    @NotNull(message = "Address type is required (HOME, WORK, or OTHER)")
    AddressType addressType,

    boolean defaultAddress
) {}
