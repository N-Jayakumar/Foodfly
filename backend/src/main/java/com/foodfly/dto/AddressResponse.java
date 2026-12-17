package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.foodfly.entity.AddressType;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AddressResponse(
    Long id,
    String recipientName,
    String phoneNumber,
    String buildingDetails,
    String street,
    String area,
    String city,
    String state,
    String postalCode,
    String landmark,
    AddressType addressType,
    boolean defaultAddress,
    String serviceZoneCode,
    Instant createdAt,
    Instant updatedAt
) {}
