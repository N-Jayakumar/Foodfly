package com.foodfly.security;

import com.foodfly.entity.UserAccountEntity;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.UserAccountRepository;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Enforces live token-version and account-status checks on every authenticated JWT request,
 * ensuring logout revocation and admin suspensions take effect immediately.
 */
@Provider
@Priority(Priorities.AUTHENTICATION + 100)
public class SessionValidationFilter implements ContainerRequestFilter {

    @Inject
    SecurityIdentity securityIdentity;

    @Inject
    JsonWebToken jwt;

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    CurrentUserService currentUserService;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        if (securityIdentity == null || securityIdentity.isAnonymous() || jwt == null || jwt.getRawToken() == null) {
            return;
        }

        Long userId = currentUserService.extractLongClaim("uid");
        if (userId == null) {
            return;
        }

        UserAccountEntity user = userAccountRepository.findByIdOptional(userId).orElse(null);
        if (user == null) {
            throw new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.UNAUTHORIZED,
                "Authenticated account does not exist"
            );
        }

        currentUserService.validateSessionState(user);
    }
}
