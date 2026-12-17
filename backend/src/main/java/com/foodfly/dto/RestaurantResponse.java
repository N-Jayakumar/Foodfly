package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.entity.RestaurantApprovalStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RestaurantResponse(
    Long id,
    Long ownerUserId,
    String ownerName,
    String slug,
    String name,
    String description,
    String logoUrl,
    String coverImageUrl,
    String contactPhone,
    String contactEmail,
    String addressLine,
    String locality,
    String city,
    String state,
    String postalCode,
    BigDecimal latitude,
    BigDecimal longitude,
    List<String> cuisineCategories,
    LocalTime openingTime,
    LocalTime closingTime,
    int estimatedPrepMinutes,
    BigDecimal minimumOrderAmount,
    boolean open,
    boolean active,
    RestaurantApprovalStatus approvalStatus,
    String verificationNotes,
    BigDecimal ratingAvg,
    String serviceZoneCode,
    Instant createdAt,
    Instant updatedAt
) {}
