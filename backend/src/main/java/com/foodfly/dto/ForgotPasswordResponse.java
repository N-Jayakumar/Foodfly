package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Honest delivery report for password reset initiation.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ForgotPasswordResponse(
    boolean emailDispatched,
    String deliveryMode,
    String notice,
    String devResetToken
) {}
