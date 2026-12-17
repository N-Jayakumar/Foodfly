package com.foodfly.dto;

import com.foodfly.entity.UserStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminUserStatusUpdateRequest(
    @NotNull(message = "Target status is required")
    UserStatus status,

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    String reason
) {}
