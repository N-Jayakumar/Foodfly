package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Represents a single Bean Validation or field-level input error.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FieldValidationError(
    String field,
    String message,
    Object rejectedValue
) {}
