package com.foodfly.service;

import com.foodfly.config.FoodFlyConfig;
import com.foodfly.dto.AuthTokenResponse;
import com.foodfly.dto.CustomerRegisterRequest;
import com.foodfly.dto.DeliveryPartnerRegisterRequest;
import com.foodfly.dto.ForgotPasswordRequest;
import com.foodfly.dto.ForgotPasswordResponse;
import com.foodfly.dto.LoginRequest;
import com.foodfly.dto.RefreshTokenRequest;
import com.foodfly.dto.ResetPasswordRequest;
import com.foodfly.dto.RestaurantOwnerRegisterRequest;
import com.foodfly.dto.UserProfileSummaryResponse;
import com.foodfly.entity.PasswordResetTokenEntity;
import com.foodfly.entity.RefreshTokenEntity;
import com.foodfly.entity.RoleEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserRoleEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.mapper.UserMapper;
import com.foodfly.repository.PasswordResetTokenRepository;
import com.foodfly.repository.RefreshTokenRepository;
import com.foodfly.repository.RoleRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.security.JwtTokenService;
import com.foodfly.security.RoleConstants;
import com.foodfly.security.TokenHashUtil;
import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.jboss.logging.Logger;

/**
 * Handles registration, login, token rotation, logout revocation, and password reset workflows.
 */
@ApplicationScoped
public class AuthService {

    private static final Logger LOG = Logger.getLogger(AuthService.class);

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    NotificationService notificationService;

    @Inject
    RoleRepository roleRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    RefreshTokenRepository refreshTokenRepository;

    @Inject
    PasswordResetTokenRepository passwordResetTokenRepository;

    @Inject
    JwtTokenService jwtTokenService;

    @Inject
    AuditService auditService;

    @Inject
    FoodFlyConfig foodFlyConfig;

    @Transactional
    public UserProfileSummaryResponse registerCustomer(CustomerRegisterRequest request, String ipAddress) {
        UserProfileEntity profile = createAccountWithRole(
            request.email(),
            request.phone(),
            request.password(),
            request.fullName(),
            RoleConstants.CUSTOMER,
            UserStatus.ACTIVE
        );
        profile.setDietaryPreference(trimToNull(request.dietaryPreference()));
        userProfileRepository.persist(profile);

        auditService.record(
            profile.getUser(),
            RoleConstants.CUSTOMER,
            "USER_REGISTERED",
            "USER",
            profile.getUser().getId().toString(),
            ipAddress,
            "{\"role\":\"CUSTOMER\"}"
        );

        return UserMapper.toSummary(profile.getUser(), profile, List.of(RoleConstants.CUSTOMER));
    }

    @Transactional
    public UserProfileSummaryResponse registerRestaurantOwner(RestaurantOwnerRegisterRequest request, String ipAddress) {
        UserProfileEntity profile = createAccountWithRole(
            request.email(),
            request.phone(),
            request.password(),
            request.fullName(),
            RoleConstants.RESTAURANT_OWNER,
            UserStatus.PENDING_APPROVAL
        );
        profile.setBusinessName(request.businessName().trim());
        profile.setFssaiLicenseNumber(request.fssaiLicenseNumber().trim());
        userProfileRepository.persist(profile);

        auditService.record(
            profile.getUser(),
            RoleConstants.RESTAURANT_OWNER,
            "OWNER_REGISTERED_PENDING_APPROVAL",
            "USER",
            profile.getUser().getId().toString(),
            ipAddress,
            "{\"role\":\"RESTAURANT_OWNER\",\"status\":\"PENDING_APPROVAL\"}"
        );

        notificationService.notifyAdmins(
            "ADMIN_PENDING_OWNER_APPROVAL",
            "New Restaurant Owner Pending Approval",
            profile.getFullName() + " (" + profile.getBusinessName() + ") registered for verification.",
            "USER",
            profile.getUser().getId().toString(),
            "admin-reg-owner-" + profile.getUser().getId()
        );

        return UserMapper.toSummary(profile.getUser(), profile, List.of(RoleConstants.RESTAURANT_OWNER));
    }

    @Transactional
    public UserProfileSummaryResponse registerDeliveryPartner(DeliveryPartnerRegisterRequest request, String ipAddress) {
        UserProfileEntity profile = createAccountWithRole(
            request.email(),
            request.phone(),
            request.password(),
            request.fullName(),
            RoleConstants.DELIVERY_PARTNER,
            UserStatus.PENDING_APPROVAL
        );
        profile.setVehicleType(request.vehicleType().trim().toUpperCase());
        profile.setVehicleNumber(request.vehicleNumber().trim().toUpperCase());
        profile.setDrivingLicenseNumber(request.drivingLicenseNumber().trim().toUpperCase());
        userProfileRepository.persist(profile);

        auditService.record(
            profile.getUser(),
            RoleConstants.DELIVERY_PARTNER,
            "DELIVERY_PARTNER_REGISTERED_PENDING_APPROVAL",
            "USER",
            profile.getUser().getId().toString(),
            ipAddress,
            "{\"role\":\"DELIVERY_PARTNER\",\"status\":\"PENDING_APPROVAL\"}"
        );

        notificationService.notifyAdmins(
            "ADMIN_PENDING_DELIVERY_APPROVAL",
            "New Delivery Partner Pending Approval",
            profile.getFullName() + " (" + profile.getVehicleType() + ") registered for verification.",
            "USER",
            profile.getUser().getId().toString(),
            "admin-reg-rider-" + profile.getUser().getId()
        );

        return UserMapper.toSummary(profile.getUser(), profile, List.of(RoleConstants.DELIVERY_PARTNER));
    }

    @Transactional(dontRollbackOn = ApiException.class)
    public AuthTokenResponse login(LoginRequest request, String ipAddress, String userAgent) {
        String email = request.email().trim().toLowerCase();
        UserAccountEntity user = userAccountRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.INVALID_CREDENTIALS,
                "Invalid email or password"
            ));

        Instant now = Instant.now();

        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new ApiException(
                429,
                ErrorCode.ACCOUNT_LOCKED,
                "Account temporarily locked due to repeated failed login attempts. Try again later."
            );
        }

        if (!BcryptUtil.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= foodFlyConfig.auth().maxFailedLoginAttempts()) {
                user.setLockedUntil(now.plus(foodFlyConfig.auth().lockoutMinutes(), ChronoUnit.MINUTES));
            }
            userAccountRepository.persist(user);
            throw new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.INVALID_CREDENTIALS,
                "Invalid email or password"
            );
        }

        assertLoginPermitted(user);

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(now);
        userAccountRepository.persist(user);

        List<String> roles = userRoleRepository.findRoleCodesByUserId(user.getId());
        UserProfileEntity profile = userProfileRepository.findByUserId(user.getId()).orElse(null);

        String accessToken = jwtTokenService.generateAccessToken(user, roles);
        String rawRefreshToken = issueRefreshToken(user, ipAddress, userAgent, now);

        auditService.record(
            user,
            roles.isEmpty() ? null : roles.getFirst(),
            "USER_LOGIN_SUCCESS",
            "USER",
            user.getId().toString(),
            ipAddress,
            null
        );

        return new AuthTokenResponse(
            accessToken,
            rawRefreshToken,
            "Bearer",
            foodFlyConfig.auth().accessTokenTtlSeconds(),
            UserMapper.toSummary(user, profile, roles)
        );
    }

    @Transactional
    public AuthTokenResponse refreshToken(RefreshTokenRequest request, String ipAddress, String userAgent) {
        String tokenHash = TokenHashUtil.sha256Hex(request.refreshToken().trim());
        RefreshTokenEntity existing = refreshTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.INVALID_TOKEN,
                "Invalid refresh token"
            ));

        Instant now = Instant.now();
        if (existing.isRevoked()) {
            throw new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.TOKEN_REVOKED,
                "Refresh token has been revoked"
            );
        }
        if (existing.getExpiresAt().isBefore(now)) {
            throw new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.TOKEN_EXPIRED,
                "Refresh token has expired"
            );
        }

        UserAccountEntity user = existing.getUser();
        assertLoginPermitted(user);

        String nextRawRefreshToken = TokenHashUtil.generateOpaqueToken(48);
        String nextTokenHash = TokenHashUtil.sha256Hex(nextRawRefreshToken);

        existing.setRevoked(true);
        existing.setRevokedAt(now);
        existing.setReplacedByTokenHash(nextTokenHash);
        refreshTokenRepository.persist(existing);

        RefreshTokenEntity replacement = new RefreshTokenEntity();
        replacement.setUser(user);
        replacement.setTokenHash(nextTokenHash);
        replacement.setExpiresAt(now.plusSeconds(foodFlyConfig.auth().refreshTokenTtlSeconds()));
        replacement.setIpAddress(trimToLength(ipAddress, 45));
        replacement.setUserAgent(trimToLength(userAgent, 255));
        refreshTokenRepository.persist(replacement);

        List<String> roles = userRoleRepository.findRoleCodesByUserId(user.getId());
        UserProfileEntity profile = userProfileRepository.findByUserId(user.getId()).orElse(null);
        String accessToken = jwtTokenService.generateAccessToken(user, roles);

        return new AuthTokenResponse(
            accessToken,
            nextRawRefreshToken,
            "Bearer",
            foodFlyConfig.auth().accessTokenTtlSeconds(),
            UserMapper.toSummary(user, profile, roles)
        );
    }

    @Transactional
    public void logout(UserAccountEntity user, String rawRefreshToken, String ipAddress) {
        UserAccountEntity managedUser = userAccountRepository.findByIdOptional(user.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.UNAUTHORIZED,
                "User account no longer exists"
            ));
        Instant now = Instant.now();
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken.trim());
            refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
                if (token.getUser().getId().equals(managedUser.getId())) {
                    token.setRevoked(true);
                    token.setRevokedAt(now);
                    refreshTokenRepository.persist(token);
                }
            });
        }
        refreshTokenRepository.revokeAllActiveForUser(managedUser.getId(), now);
        managedUser.incrementTokenVersion();
        userAccountRepository.persist(managedUser);

        auditService.record(
            managedUser,
            null,
            "USER_LOGOUT",
            "USER",
            managedUser.getId().toString(),
            ipAddress,
            null
        );
    }

    @Transactional
    public ForgotPasswordResponse initiatePasswordReset(ForgotPasswordRequest request, String ipAddress) {
        String email = request.email().trim().toLowerCase();
        String deliveryMode = foodFlyConfig.auth().resetDeliveryMode();
        boolean exposeDevToken = foodFlyConfig.auth().exposeDevResetToken()
            && !"prod".equalsIgnoreCase(foodFlyConfig.environment());

        UserAccountEntity user = userAccountRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || user.getStatus() == UserStatus.DEACTIVATED || user.getStatus() == UserStatus.SUSPENDED) {
            return new ForgotPasswordResponse(
                false,
                deliveryMode,
                "If a matching active account exists, password reset instructions have been issued.",
                null
            );
        }

        Instant now = Instant.now();
        passwordResetTokenRepository.invalidateActiveForUser(user.getId(), now);

        String rawResetToken = TokenHashUtil.generateOpaqueToken(32);
        PasswordResetTokenEntity entity = new PasswordResetTokenEntity();
        entity.setUser(user);
        entity.setTokenHash(TokenHashUtil.sha256Hex(rawResetToken));
        entity.setExpiresAt(now.plusSeconds(foodFlyConfig.auth().resetTokenTtlSeconds()));
        entity.setUsed(false);
        passwordResetTokenRepository.persist(entity);

        auditService.record(
            user,
            null,
            "PASSWORD_RESET_REQUESTED",
            "USER",
            user.getId().toString(),
            ipAddress,
            "{\"deliveryMode\":\"" + deliveryMode + "\"}"
        );

        if ("DEV_CONSOLE".equalsIgnoreCase(deliveryMode)) {
            LOG.infof(
                "[DEV_CONSOLE PASSWORD RESET] No SMTP configured; no email sent. Reset link for %s: %s?token=%s",
                user.getEmail(),
                foodFlyConfig.auth().frontendResetUrl(),
                rawResetToken
            );
            return new ForgotPasswordResponse(
                false,
                deliveryMode,
                "SMTP email delivery is not configured in this environment (no email was sent). A development-only reset token was generated.",
                exposeDevToken ? rawResetToken : null
            );
        }

        return new ForgotPasswordResponse(
            false,
            deliveryMode,
            "Password reset token generated, but external email delivery adapter is not configured.",
            null
        );
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request, String ipAddress) {
        String tokenHash = TokenHashUtil.sha256Hex(request.token().trim());
        PasswordResetTokenEntity resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.INVALID_TOKEN,
                "Invalid or unrecognized password reset token"
            ));

        Instant now = Instant.now();
        if (resetToken.isUsed()) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.TOKEN_REVOKED,
                "Password reset token has already been used"
            );
        }
        if (resetToken.getExpiresAt().isBefore(now)) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.TOKEN_EXPIRED,
                "Password reset token has expired"
            );
        }

        UserAccountEntity user = resetToken.getUser();
        user.setPasswordHash(BcryptUtil.bcryptHash(request.newPassword(), 12));
        user.setPasswordChangedAt(now);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.incrementTokenVersion();
        userAccountRepository.persist(user);

        resetToken.setUsed(true);
        resetToken.setUsedAt(now);
        passwordResetTokenRepository.persist(resetToken);

        refreshTokenRepository.revokeAllActiveForUser(user.getId(), now);

        auditService.record(
            user,
            null,
            "PASSWORD_RESET_COMPLETED",
            "USER",
            user.getId().toString(),
            ipAddress,
            null
        );
    }

    private UserProfileEntity createAccountWithRole(
        String rawEmail,
        String rawPhone,
        String rawPassword,
        String rawFullName,
        String roleCode,
        UserStatus initialStatus
    ) {
        String email = rawEmail.trim().toLowerCase();
        String phone = normalizeIndianPhone(rawPhone);

        if (userAccountRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.DUPLICATE_EMAIL,
                "An account with this email address already exists"
            );
        }
        if (userAccountRepository.existsByPhone(phone)) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.DUPLICATE_PHONE,
                "An account with this phone number already exists"
            );
        }

        RoleEntity role = roleRepository.findByCode(roleCode)
            .orElseThrow(() -> new IllegalStateException("Required role not found in database: " + roleCode));

        UserAccountEntity user = new UserAccountEntity();
        user.setUuid(UUID.randomUUID().toString());
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(BcryptUtil.bcryptHash(rawPassword, 12));
        user.setStatus(initialStatus);
        user.setEmailVerified(false);
        user.setPhoneVerified(false);
        user.setTokenVersion(0L);
        user.setPasswordChangedAt(Instant.now());
        userAccountRepository.persist(user);

        UserRoleEntity userRole = new UserRoleEntity();
        userRole.setUser(user);
        userRole.setRole(role);
        userRole.setAssignedAt(Instant.now());
        userRoleRepository.persist(userRole);

        UserProfileEntity profile = new UserProfileEntity();
        profile.setUser(user);
        profile.setFullName(rawFullName.trim());
        profile.setPreferredLanguage("en");
        return profile;
    }

    private String issueRefreshToken(UserAccountEntity user, String ipAddress, String userAgent, Instant now) {
        String rawRefreshToken = TokenHashUtil.generateOpaqueToken(48);
        RefreshTokenEntity refreshEntity = new RefreshTokenEntity();
        refreshEntity.setUser(user);
        refreshEntity.setTokenHash(TokenHashUtil.sha256Hex(rawRefreshToken));
        refreshEntity.setExpiresAt(now.plusSeconds(foodFlyConfig.auth().refreshTokenTtlSeconds()));
        refreshEntity.setIpAddress(trimToLength(ipAddress, 45));
        refreshEntity.setUserAgent(trimToLength(userAgent, 255));
        refreshTokenRepository.persist(refreshEntity);
        return rawRefreshToken;
    }

    private void assertLoginPermitted(UserAccountEntity user) {
        switch (user.getStatus()) {
            case SUSPENDED -> throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.ACCOUNT_SUSPENDED,
                "Your account is suspended. Please contact FoodFly support."
            );
            case DEACTIVATED -> throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.ACCOUNT_DEACTIVATED,
                "Your account has been deactivated."
            );
            case REJECTED -> throw new ApiException(
                Response.Status.FORBIDDEN,
                ErrorCode.ACCOUNT_REJECTED,
                "Your registration was rejected by platform review."
            );
            default -> {
                // ACTIVE and PENDING_APPROVAL may authenticate to inspect profile/onboarding state
            }
        }
    }

    public static String normalizeIndianPhone(String rawPhone) {
        String digitsOnly = rawPhone.trim().replaceAll("\\s+", "");
        if (digitsOnly.startsWith("+91")) {
            return digitsOnly;
        }
        return "+91" + digitsOnly;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String trimToLength(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
