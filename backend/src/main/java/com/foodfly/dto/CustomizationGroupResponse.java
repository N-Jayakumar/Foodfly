package com.foodfly.dto;

import java.math.BigDecimal;
import java.util.List;

public record CustomizationGroupResponse(
    Long id,
    Long foodItemId,
    String name,
    boolean required,
    int minSelections,
    int maxSelections,
    int displayOrder,
    List<CustomizationOptionResponse> options
) {
    public record CustomizationOptionResponse(
        Long id,
        String name,
        BigDecimal additionalPrice,
        boolean defaultOption,
        boolean available,
        int displayOrder
    ) {}
}
