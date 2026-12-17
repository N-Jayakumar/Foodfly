package com.foodfly.exception;

import com.foodfly.dto.ApiErrorResponse;
import com.foodfly.dto.FieldValidationError;
import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotAllowedException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.List;
import org.jboss.logging.Logger;

/**
 * Translates uncaught exceptions, security rejections, and validation failures into consistent ApiErrorResponse payloads.
 */
@Provider
public class GlobalExceptionMapper implements ExceptionMapper<Throwable> {

    private static final Logger LOG = Logger.getLogger(GlobalExceptionMapper.class);

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(Throwable exception) {
        return mapException(exception, uriInfo);
    }

    public Response mapException(Throwable exception, UriInfo info) {
        String path = info != null ? info.getPath() : "";

        if (exception instanceof ApiException apiEx) {
            return buildResponse(
                apiEx.getStatus(),
                apiEx.getErrorCode(),
                apiEx.getMessage(),
                path,
                null
            );
        }

        if (exception instanceof ConstraintViolationException violationEx) {
            List<FieldValidationError> fieldErrors = violationEx.getConstraintViolations().stream()
                .map(this::toFieldError)
                .toList();

            return buildResponse(
                Response.Status.BAD_REQUEST.getStatusCode(),
                ErrorCode.VALIDATION_ERROR,
                "Request validation failed",
                path,
                fieldErrors
            );
        }

        if (exception instanceof UnauthorizedException) {
            return buildResponse(
                Response.Status.UNAUTHORIZED.getStatusCode(),
                ErrorCode.UNAUTHORIZED,
                "Authentication is required to access this resource",
                path,
                null
            );
        }

        if (exception instanceof ForbiddenException) {
            return buildResponse(
                Response.Status.FORBIDDEN.getStatusCode(),
                ErrorCode.FORBIDDEN,
                "You do not have permission to access this resource",
                path,
                null
            );
        }

        if (exception instanceof NotFoundException) {
            return buildResponse(
                Response.Status.NOT_FOUND.getStatusCode(),
                ErrorCode.RESOURCE_NOT_FOUND,
                "Requested endpoint or resource was not found",
                path,
                null
            );
        }

        if (exception instanceof NotAllowedException) {
            return buildResponse(
                Response.Status.METHOD_NOT_ALLOWED.getStatusCode(),
                ErrorCode.METHOD_NOT_ALLOWED,
                "HTTP method is not allowed for this endpoint",
                path,
                null
            );
        }

        if (exception instanceof BadRequestException || exception instanceof IllegalArgumentException) {
            return buildResponse(
                Response.Status.BAD_REQUEST.getStatusCode(),
                ErrorCode.BAD_REQUEST,
                sanitizeMessage(exception.getMessage(), "Malformed or invalid request"),
                path,
                null
            );
        }

        if (exception instanceof WebApplicationException webEx) {
            int status = webEx.getResponse() != null
                ? webEx.getResponse().getStatus()
                : Response.Status.INTERNAL_SERVER_ERROR.getStatusCode();
            ErrorCode code = switch (status) {
                case 401 -> ErrorCode.UNAUTHORIZED;
                case 403 -> ErrorCode.FORBIDDEN;
                case 404 -> ErrorCode.RESOURCE_NOT_FOUND;
                case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
                case 409 -> ErrorCode.CONFLICT;
                default -> status >= 500 ? ErrorCode.INTERNAL_SERVER_ERROR : ErrorCode.BAD_REQUEST;
            };
            return buildResponse(
                status,
                code,
                sanitizeMessage(webEx.getMessage(), "Request could not be processed"),
                path,
                null
            );
        }

        LOG.errorf(exception, "Unhandled exception while processing path '%s'", path);
        return buildResponse(
            Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(),
            ErrorCode.INTERNAL_SERVER_ERROR,
            "An unexpected internal server error occurred",
            path,
            null
        );
    }

    private FieldValidationError toFieldError(ConstraintViolation<?> violation) {
        String propertyPath = violation.getPropertyPath() != null
            ? violation.getPropertyPath().toString()
            : "unknown";
        int lastDot = propertyPath.lastIndexOf('.');
        String field = lastDot >= 0 ? propertyPath.substring(lastDot + 1) : propertyPath;
        return new FieldValidationError(field, violation.getMessage(), violation.getInvalidValue());
    }

    private Response buildResponse(
        int status,
        ErrorCode errorCode,
        String message,
        String path,
        List<FieldValidationError> fieldErrors
    ) {
        String normalizedPath = path.startsWith("/") ? path : "/" + path;
        ApiErrorResponse payload = ApiErrorResponse.of(
            errorCode.name(),
            message,
            status,
            normalizedPath,
            fieldErrors
        );
        return Response.status(status)
            .type(MediaType.APPLICATION_JSON_TYPE)
            .entity(payload)
            .build();
    }

    private String sanitizeMessage(String raw, String fallback) {
        return (raw == null || raw.isBlank()) ? fallback : raw;
    }
}
