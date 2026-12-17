package com.foodfly.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminApprovalDecisionRequest(
    @NotBlank(message = "Decision is required (APPROVE or REJECT)")
    @Pattern(regexp = "^(APPROVE|REJECT)$", message = "Decision must be APPROVE or REJECT")
    String decision,

    @Size(max = 500, message = "Notes cannot exceed 500 characters")
    String notes
) {}
