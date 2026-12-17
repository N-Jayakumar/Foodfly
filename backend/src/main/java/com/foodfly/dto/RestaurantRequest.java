package com.foodfly.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

public record RestaurantRequest(
    @NotBlank(message = "Restaurant name is required")
    @Size(min = 2, max = 140, message = "Restaurant name must be between 2 and 140 characters")
    String name,

    @NotBlank(message = "Description is required")
    @Size(min = 10, max = 2000, message = "Description must be between 10 and 2000 characters")
    String description,

    @Size(max = 512)
    String logoUrl,

    @Size(max = 512)
    String coverImageUrl,

    @NotBlank(message = "Contact phone is required")
    @Pattern(regexp = "^(\\+91)?[6-9]\\d{9}$", message = "Provide a valid 10-digit Indian mobile number")
    String contactPhone,

    @NotBlank(message = "Contact email is required")
    @Email(message = "Provide a valid contact email")
    @Size(max = 190)
    String contactEmail,

    @NotBlank(message = "Address line is required")
    @Size(min = 3, max = 255)
    String addressLine,

    @NotBlank(message = "Locality is required")
    @Size(min = 2, max = 120)
    String locality,

    @NotBlank(message = "City is required")
    @Size(min = 2, max = 80)
    String city,

    @NotBlank(message = "State is required")
    @Size(min = 2, max = 80)
    String state,

    @NotBlank(message = "Postal code is required")
    @Pattern(regexp = "^[1-9][0-9]{5}$", message = "Provide a valid 6-digit PIN code")
    String postalCode,

    @NotNull(message = "Latitude is required")
    @DecimalMin(value = "-90.0")
    @DecimalMax(value = "90.0")
    BigDecimal latitude,

    @NotNull(message = "Longitude is required")
    @DecimalMin(value = "-180.0")
    @DecimalMax(value = "180.0")
    BigDecimal longitude,

    @NotNull(message = "At least one cuisine category is required")
    @Size(min = 1, max = 10, message = "Provide 1 to 10 cuisine categories")
    List<@NotBlank String> cuisineCategories,

    @NotNull(message = "Opening time is required")
    LocalTime openingTime,

    @NotNull(message = "Closing time is required")
    LocalTime closingTime,

    @Min(value = 5, message = "Estimated preparation time must be at least 5 minutes")
    @Max(value = 180, message = "Estimated preparation time cannot exceed 180 minutes")
    int estimatedPrepMinutes,

    @NotNull(message = "Minimum order amount is required")
    @DecimalMin(value = "0.00", message = "Minimum order amount cannot be negative")
    BigDecimal minimumOrderAmount,

    boolean submitForApproval
) {}
