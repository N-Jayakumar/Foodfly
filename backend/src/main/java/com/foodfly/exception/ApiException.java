package com.foodfly.exception;

import jakarta.ws.rs.core.Response;

/**
 * Domain exception carrying an explicit HTTP status and machine-readable ErrorCode.
 */
public class ApiException extends RuntimeException {

    private final int status;
    private final ErrorCode errorCode;

    public ApiException(Response.Status status, ErrorCode errorCode, String message) {
        this(status.getStatusCode(), errorCode, message);
    }

    public ApiException(int status, ErrorCode errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public int getStatus() {
        return status;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
