package com.foodfly.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.util.List;

public record PriceQuoteRequest(
    List<Long> selectedOptionIds,
    @Min(value = 1, message = "Quantity must be at least 1")
    @Max(value = 50, message = "Quantity cannot exceed 50")
    int quantity
) {
    public record PriceQuoteResponse(
        Long foodItemId,
        String foodName,
        boolean orderable,
        BigDecimal baseUnitPrice,
        BigDecimal customizationTotalPerUnit,
        BigDecimal calculatedUnitPrice,
        int quantity,
        BigDecimal calculatedLineTotal,
        List<SelectedOptionSummary> selectedOptions
    ) {
        public record SelectedOptionSummary(
            Long optionId,
            String groupName,
            String optionName,
            BigDecimal additionalPrice
        ) {}
    }
}
