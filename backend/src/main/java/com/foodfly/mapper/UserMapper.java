package com.foodfly.mapper;

import com.foodfly.dto.UserProfileSummaryResponse;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import java.util.List;

/**
 * Maps user account and profile entities to sanitized API responses without exposing credentials.
 */
public final class UserMapper {

    private UserMapper() {
    }

    public static UserProfileSummaryResponse toSummary(
        UserAccountEntity user,
        UserProfileEntity profile,
        List<String> roles
    ) {
        return new UserProfileSummaryResponse(
            user.getId(),
            user.getUuid(),
            user.getEmail(),
            user.getPhone(),
            user.getStatus(),
            roles,
            profile != null ? profile.getFullName() : null,
            profile != null ? profile.getAvatarUrl() : null,
            profile != null ? profile.getPreferredLanguage() : "en",
            profile != null ? profile.getDietaryPreference() : null,
            profile != null ? profile.getBusinessName() : null,
            profile != null ? profile.getFssaiLicenseNumber() : null,
            profile != null ? profile.getVehicleType() : null,
            profile != null ? profile.getVehicleNumber() : null,
            profile != null ? profile.getDrivingLicenseNumber() : null,
            profile != null ? profile.getOnboardingNotes() : null,
            user.isEmailVerified(),
            user.isPhoneVerified(),
            user.getLastLoginAt(),
            user.getCreatedAt()
        );
    }
}
