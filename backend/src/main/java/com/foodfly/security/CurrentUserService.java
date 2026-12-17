package com.foodfly.security;

import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.UserAccountRepository;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.json.JsonNumber;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Resolves the currently authenticated FoodFly user strictly from the verified JWT claims.
 */
@RequestScoped
public class CurrentUserService {

    @Inject
    JsonWebToken jwt;

    @Inject
    UserAccountRepository userAccountRepository;

    public UserAccountEntity requireAuthenticatedUser() {
        if (jwt == null || jwt.getSubject() == null) {
            throw new ApiException(Response.Status.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Authentication is required");
        }

        Long userId = extractLongClaim("uid");
        if (userId == null) {
            throw new ApiException(Response.Status.UNAUTHORIZED, ErrorCode.INVALID_TOKEN, "Token missing or invalid user identity claim");
        }

        UserAccountEntity user = userAccountRepository.findByIdOptional(userId)
            .orElseThrow(() -> new ApiException(Response.Status.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, "Authenticated user no longer exists"));

        validateSessionState(user);
        return user;
    }

    public UserAccountEntity requireActiveUser() {
        UserAccountEntity user = requireAuthenticatedUser();
        if (user.getStatus() == UserStatus.PENDING_APPROVAL || user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.ACCOUNT_PENDING_APPROVAL,
                "Your account is pending administrator approval before operational features are unlocked"
            );
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(Response.Status.FORBIDDEN, ErrorCode.FORBIDDEN, "Account is not active");
        }
        return user;
    }

    public void validateSessionState(UserAccountEntity user) {
        Long tokenVersion = extractLongClaim("tv");
        if (tokenVersion == null || tokenVersion.longValue() != user.getTokenVersion()) {
            throw new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.TOKEN_REVOKED,
                "Session has been invalidated. Please log in again."
            );
        }

        switch (user.getStatus()) {
            case SUSPENDED -> throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.ACCOUNT_SUSPENDED,
                "Your account has been suspended. Contact support."
            );
            case DEACTIVATED -> throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.ACCOUNT_DEACTIVATED,
                "Your account has been deactivated."
            );
            case REJECTED -> throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.ACCOUNT_REJECTED,
                "Your registration was rejected."
            );
            default -> {
                // ACTIVE, PENDING_APPROVAL, PENDING_VERIFICATION allowed for profile/onboarding checks
            }
        }
    }

    public Long extractLongClaim(String claimName) {
        if (jwt == null) {
            return null;
        }
        Object claim = jwt.getClaim(claimName);
        if (claim == null) {
            return null;
        }
        if (claim instanceof JsonNumber jsonNumber) {
            return jsonNumber.longValue();
        }
        if (claim instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(claim.toString());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
