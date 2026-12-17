package com.foodfly.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;
import java.util.List;

public record RestaurantHoursUpdateRequest(
    @NotEmpty(message = "Operating hours list cannot be empty")
    @Valid
    List<OperatingHourEntry> hours,
    LocalTime defaultOpeningTime,
    LocalTime defaultClosingTime
) {
    public record OperatingHourEntry(
        @Min(1) @Max(7)
        int dayOfWeek,
        @NotNull(message = "Open time is required")
        LocalTime openTime,
        @NotNull(message = "Close time is required")
        LocalTime closeTime,
        boolean closed
    ) {}
}
