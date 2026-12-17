package com.foodfly.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Email and password login request.
 */
public record LoginRequest(
    @NotBlank(message = "Email is required")
    @Email(message = "Provide a valid email address")
    String email,

    @NotBlank(message = "Password is required")
    String password
) {}
