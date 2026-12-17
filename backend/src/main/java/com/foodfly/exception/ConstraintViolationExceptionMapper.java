package com.foodfly.exception;

import jakarta.annotation.Priority;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Overrides Quarkus Hibernate Validator's default ConstraintViolationException mapper
 * so validation failures always return FoodFly's uniform ApiErrorResponse payload.
 */
@Provider
@Priority(Priorities.USER - 100)
public class ConstraintViolationExceptionMapper implements ExceptionMapper<ConstraintViolationException> {

    private final GlobalExceptionMapper delegate = new GlobalExceptionMapper();

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(ConstraintViolationException exception) {
        return delegate.mapException(exception, uriInfo);
    }
}
