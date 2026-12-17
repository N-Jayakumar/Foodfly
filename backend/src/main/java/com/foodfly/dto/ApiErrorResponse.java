package com.foodfly.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * Standard error response payload returned by the global exception handler.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiErrorResponse(
    boolean success,
    String errorCode,
    String message,
    int status,
    String path,
    Instant timestamp,
    List<FieldValidationError> fieldErrors
) {
    public static ApiErrorResponse of(
        String errorCode,
        String message,
        int status,
        String path,
        List<FieldValidationError> fieldErrors
    ) {
        return new ApiErrorResponse(
            false,
            errorCode,
            message,
            status,
            path,
            Instant.now(),
            fieldErrors == null || fieldErrors.isEmpty() ? null : fieldErrors
        );
    }
}
