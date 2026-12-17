package com.foodfly.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record CustomizationGroupRequest(
    @NotBlank(message = "Customization group name is required")
    @Size(min = 2, max = 80)
    String name,

    boolean required,

    @Min(0)
    int minSelections,

    @Min(1)
    int maxSelections,

    @Min(0)
    int displayOrder,

    @NotNull(message = "At least one option is required")
    @Size(min = 1, message = "At least one customization option is required")
    @Valid
    List<CustomizationOptionRequest> options
) {
    public record CustomizationOptionRequest(
        @NotBlank(message = "Option name is required")
        @Size(min = 1, max = 80)
        String name,

        @NotNull(message = "Additional price is required")
        @DecimalMin(value = "0.00", message = "Additional price cannot be negative")
        BigDecimal additionalPrice,

        boolean defaultOption,
        boolean available,
        @Min(0)
        int displayOrder
    ) {}
}
