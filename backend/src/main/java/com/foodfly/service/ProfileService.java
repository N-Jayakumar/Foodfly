package com.foodfly.service;

import com.foodfly.dto.ChangePasswordRequest;
import com.foodfly.dto.UpdateProfileRequest;
import com.foodfly.dto.UserProfileSummaryResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.mapper.UserMapper;
import com.foodfly.repository.RefreshTokenRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.security.RoleConstants;
import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.time.Instant;
import java.util.List;

/**
 * Manages authenticated user profile retrieval, permitted profile updates, and password changes.
 */
@ApplicationScoped
public class ProfileService {

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    RefreshTokenRepository refreshTokenRepository;

    @Inject
    AuditService auditService;

    public UserProfileSummaryResponse getProfile(UserAccountEntity user) {
        List<String> roles = userRoleRepository.findRoleCodesByUserId(user.getId());
        UserProfileEntity profile = userProfileRepository.findByUserId(user.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "User profile not found"
            ));
        return UserMapper.toSummary(user, profile, roles);
    }

    @Transactional
    public UserProfileSummaryResponse updateProfile(
        UserAccountEntity user,
        UpdateProfileRequest request,
        String ipAddress
    ) {
        UserAccountEntity managedUser = userAccountRepository.findByIdOptional(user.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.UNAUTHORIZED,
                "User account no longer exists"
            ));
        String normalizedPhone = AuthService.normalizeIndianPhone(request.phone());
        if (userAccountRepository.existsByPhoneAndIdNot(normalizedPhone, managedUser.getId())) {
            throw new ApiException(
                Response.Status.CONFLICT,
                ErrorCode.DUPLICATE_PHONE,
                "Phone number is already associated with another account"
            );
        }

        managedUser.setPhone(normalizedPhone);
        userAccountRepository.persist(managedUser);

        UserProfileEntity profile = userProfileRepository.findByUserId(managedUser.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "User profile not found"
            ));

        profile.setFullName(request.fullName().trim());
        profile.setAvatarUrl(trimToNull(request.avatarUrl()));
        if (request.preferredLanguage() != null && !request.preferredLanguage().isBlank()) {
            profile.setPreferredLanguage(request.preferredLanguage().trim());
        }
        profile.setDietaryPreference(trimToNull(request.dietaryPreference()));

        List<String> roles = userRoleRepository.findRoleCodesByUserId(managedUser.getId());

        if (roles.contains(RoleConstants.RESTAURANT_OWNER)) {
            if (request.businessName() != null && !request.businessName().isBlank()) {
                profile.setBusinessName(request.businessName().trim());
            }
            if (managedUser.getStatus() == UserStatus.PENDING_APPROVAL
                && request.fssaiLicenseNumber() != null
                && !request.fssaiLicenseNumber().isBlank()) {
                profile.setFssaiLicenseNumber(request.fssaiLicenseNumber().trim());
            }
        }

        if (roles.contains(RoleConstants.DELIVERY_PARTNER)) {
            if (request.vehicleType() != null && !request.vehicleType().isBlank()) {
                profile.setVehicleType(request.vehicleType().trim().toUpperCase());
            }
            if (request.vehicleNumber() != null && !request.vehicleNumber().isBlank()) {
                profile.setVehicleNumber(request.vehicleNumber().trim().toUpperCase());
            }
            if (managedUser.getStatus() == UserStatus.PENDING_APPROVAL
                && request.drivingLicenseNumber() != null
                && !request.drivingLicenseNumber().isBlank()) {
                profile.setDrivingLicenseNumber(request.drivingLicenseNumber().trim().toUpperCase());
            }
        }

        userProfileRepository.persist(profile);

        auditService.record(
            managedUser,
            roles.isEmpty() ? null : roles.getFirst(),
            "PROFILE_UPDATED",
            "USER_PROFILE",
            profile.getId().toString(),
            ipAddress,
            null
        );

        return UserMapper.toSummary(managedUser, profile, roles);
    }

    @Transactional
    public void changePassword(UserAccountEntity user, ChangePasswordRequest request, String ipAddress) {
        UserAccountEntity managedUser = userAccountRepository.findByIdOptional(user.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.UNAUTHORIZED,
                ErrorCode.UNAUTHORIZED,
                "User account no longer exists"
            ));
        if (!BcryptUtil.matches(request.currentPassword(), managedUser.getPasswordHash())) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.INVALID_CREDENTIALS,
                "Current password is incorrect"
            );
        }

        if (BcryptUtil.matches(request.newPassword(), managedUser.getPasswordHash())) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "New password must differ from the current password"
            );
        }

        Instant now = Instant.now();
        managedUser.setPasswordHash(BcryptUtil.bcryptHash(request.newPassword(), 12));
        managedUser.setPasswordChangedAt(now);
        userAccountRepository.persist(managedUser);

        refreshTokenRepository.revokeAllActiveForUser(managedUser.getId(), now);

        auditService.record(
            managedUser,
            null,
            "PASSWORD_CHANGED",
            "USER",
            managedUser.getId().toString(),
            ipAddress,
            null
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
