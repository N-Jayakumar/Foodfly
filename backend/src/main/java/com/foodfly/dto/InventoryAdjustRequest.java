package com.foodfly.dto;

import com.foodfly.entity.InventoryChangeType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record InventoryAdjustRequest(
    @NotNull(message = "Quantity delta is required")
    Integer quantityDelta,

    InventoryChangeType changeType,

    @Size(max = 255)
    String notes,

    @Min(value = 0, message = "Low-stock threshold cannot be negative")
    Integer lowStockThreshold,

    Boolean trackInventory
) {
    public record InventoryDeductionRequest(
        @Min(1)
        int quantity,
        @NotNull(message = "Idempotency key is required")
        @Size(min = 4, max = 80)
        String idempotencyKey,
        @Size(max = 64)
        String referenceId
    ) {}

    public record InventoryItemResponse(
        Long id,
        Long foodItemId,
        String foodName,
        int stockQuantity,
        int reservedQuantity,
        int availableQuantity,
        int lowStockThreshold,
        boolean trackInventory,
        boolean lowStock,
        boolean outOfStock,
        boolean foodAvailable,
        Instant updatedAt
    ) {}

    public record InventoryHistoryResponse(
        Long id,
        Long foodItemId,
        String foodName,
        InventoryChangeType changeType,
        int quantityDelta,
        int previousQuantity,
        int newQuantity,
        String idempotencyKey,
        String referenceId,
        String notes,
        Instant createdAt
    ) {}
}
