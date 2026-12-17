package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class Phase10Dtos {

    private Phase10Dtos() {
    }

    public record SubmitReviewRequest(
        @Min(value = 1, message = "Rating must be between 1 and 5")
        @Max(value = 5, message = "Rating must be between 1 and 5")
        int rating,
        @Size(max = 1000, message = "Comment cannot exceed 1000 characters")
        String comment
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OrderReviewView(
        Long id,
        Long orderId,
        String orderNumber,
        Long restaurantId,
        String restaurantName,
        String customerName,
        int rating,
        String comment,
        Instant createdAt
    ) {}

    public record CustomerSupportCreateRequest(
        Long orderId,
        @NotBlank(message = "Subject is required")
        @Size(max = 160)
        String subject,
        @NotBlank(message = "Description is required")
        @Size(max = 2000)
        String description,
        @Size(max = 40)
        String category,
        @Size(max = 20)
        String priority
    ) {}
}
