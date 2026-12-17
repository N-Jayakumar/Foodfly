package com.foodfly.service;

import com.foodfly.dto.AdminApprovalDecisionRequest;
import com.foodfly.dto.AdminAuditLogResponse;
import com.foodfly.dto.AdminUserStatusUpdateRequest;
import com.foodfly.dto.PaginationMeta;
import com.foodfly.dto.UserProfileSummaryResponse;
import com.foodfly.entity.AuditLogEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserProfileEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.mapper.UserMapper;
import com.foodfly.repository.AuditLogRepository;
import com.foodfly.repository.RefreshTokenRepository;
import com.foodfly.repository.UserAccountRepository;
import com.foodfly.repository.UserProfileRepository;
import com.foodfly.repository.UserRoleRepository;
import com.foodfly.security.RoleConstants;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Authorized administrative user governance, onboarding approval, and audit log querying.
 */
@ApplicationScoped
public class AdminUserService {

    @Inject
    EntityManager entityManager;

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    UserProfileRepository userProfileRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    RefreshTokenRepository refreshTokenRepository;

    @Inject
    AuditLogRepository auditLogRepository;

    @Inject
    NotificationService notificationService;

    @Inject
    AuditService auditService;

    public PagedUsersResult listUsers(int page, int size, String roleCode, UserStatus status, String search) {
        StringBuilder whereClause = new StringBuilder(" WHERE 1=1 ");
        Map<String, Object> params = new HashMap<>();

        if (roleCode != null && !roleCode.isBlank()) {
            whereClause.append(
                " AND EXISTS (SELECT 1 FROM UserRoleEntity ur JOIN ur.role r WHERE ur.user = u AND r.code = :roleCode) "
            );
            params.put("roleCode", roleCode.trim().toUpperCase());
        }

        if (status != null) {
            whereClause.append(" AND u.status = :status ");
            params.put("status", status);
        }

        if (search != null && !search.isBlank()) {
            whereClause.append(
                " AND (LOWER(u.email) LIKE :search OR u.phone LIKE :search OR LOWER(p.fullName) LIKE :search) "
            );
            params.put("search", "%" + search.trim().toLowerCase() + "%");
        }

        String countJpql = "SELECT COUNT(u) FROM UserAccountEntity u LEFT JOIN UserProfileEntity p ON p.user = u" + whereClause;
        TypedQuery<Long> countQuery = entityManager.createQuery(countJpql, Long.class);
        params.forEach(countQuery::setParameter);
        long totalElements = countQuery.getSingleResult();

        String dataJpql = "SELECT u FROM UserAccountEntity u LEFT JOIN UserProfileEntity p ON p.user = u"
            + whereClause
            + " ORDER BY u.createdAt DESC, u.id DESC";
        TypedQuery<UserAccountEntity> dataQuery = entityManager.createQuery(dataJpql, UserAccountEntity.class);
        params.forEach(dataQuery::setParameter);
        dataQuery.setFirstResult(page * size);
        dataQuery.setMaxResults(size);

        List<UserAccountEntity> users = dataQuery.getResultList();
        List<UserProfileSummaryResponse> items = users.stream()
            .map(u -> UserMapper.toSummary(
                u,
                userProfileRepository.findByUserId(u.getId()).orElse(null),
                userRoleRepository.findRoleCodesByUserId(u.getId())
            ))
            .toList();

        int totalPages = (int) Math.ceil((double) totalElements / size);
        return new PagedUsersResult(items, new PaginationMeta(page, size, totalElements, totalPages));
    }

    public UserProfileSummaryResponse getUserDetail(Long targetUserId) {
        UserAccountEntity user = userAccountRepository.findByIdOptional(targetUserId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "User not found"
            ));
        UserProfileEntity profile = userProfileRepository.findByUserId(user.getId()).orElse(null);
        List<String> roles = userRoleRepository.findRoleCodesByUserId(user.getId());
        return UserMapper.toSummary(user, profile, roles);
    }

    @Transactional
    public UserProfileSummaryResponse updateUserStatus(
        UserAccountEntity adminActor,
        Long targetUserId,
        AdminUserStatusUpdateRequest request,
        String ipAddress
    ) {
        UserAccountEntity target = userAccountRepository.findByIdOptional(targetUserId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Target user not found"
            ));

        if (target.getId().equals(adminActor.getId()) && request.status() != UserStatus.ACTIVE) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Administrators cannot suspend or deactivate their own active account"
            );
        }

        UserStatus previousStatus = target.getStatus();
        target.setStatus(request.status());
        if (request.status() == UserStatus.SUSPENDED || request.status() == UserStatus.DEACTIVATED) {
            target.incrementTokenVersion();
            refreshTokenRepository.revokeAllActiveForUser(target.getId(), Instant.now());
        }
        userAccountRepository.persist(target);

        UserProfileEntity profile = userProfileRepository.findByUserId(target.getId()).orElse(null);
        if (profile != null && request.reason() != null && !request.reason().isBlank()) {
            profile.setOnboardingNotes(request.reason().trim());
            userProfileRepository.persist(profile);
        }

        auditService.record(
            adminActor,
            RoleConstants.ADMIN,
            "ADMIN_USER_STATUS_UPDATED",
            "USER",
            target.getId().toString(),
            ipAddress,
            "{\"from\":\"" + previousStatus + "\",\"to\":\"" + request.status() + "\"}"
        );

        List<String> roles = userRoleRepository.findRoleCodesByUserId(target.getId());
        return UserMapper.toSummary(target, profile, roles);
    }

    @Transactional
    public UserProfileSummaryResponse decideOnboarding(
        UserAccountEntity adminActor,
        Long targetUserId,
        AdminApprovalDecisionRequest request,
        String ipAddress
    ) {
        UserAccountEntity target = userAccountRepository.findByIdOptional(targetUserId)
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Target user not found"
            ));

        List<String> roles = userRoleRepository.findRoleCodesByUserId(target.getId());
        boolean isEligiblePartnerRole = roles.contains(RoleConstants.RESTAURANT_OWNER)
            || roles.contains(RoleConstants.DELIVERY_PARTNER);
        if (!isEligiblePartnerRole) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "Only Restaurant Owner and Delivery Partner registrations require onboarding approval"
            );
        }

        if (target.getStatus() != UserStatus.PENDING_APPROVAL && target.getStatus() != UserStatus.REJECTED) {
            throw new ApiException(
                Response.Status.BAD_REQUEST,
                ErrorCode.BAD_REQUEST,
                "User is not in an eligible pending or rejected onboarding state"
            );
        }

        boolean approve = "APPROVE".equals(request.decision());
        UserStatus nextStatus = approve ? UserStatus.ACTIVE : UserStatus.REJECTED;
        target.setStatus(nextStatus);
        if (!approve) {
            target.incrementTokenVersion();
            refreshTokenRepository.revokeAllActiveForUser(target.getId(), Instant.now());
        }
        userAccountRepository.persist(target);

        UserProfileEntity profile = userProfileRepository.findByUserId(target.getId()).orElse(null);
        if (profile != null && request.notes() != null && !request.notes().isBlank()) {
            profile.setOnboardingNotes(request.notes().trim());
            userProfileRepository.persist(profile);
        }

        auditService.record(
            adminActor,
            RoleConstants.ADMIN,
            approve ? "ADMIN_ONBOARDING_APPROVED" : "ADMIN_ONBOARDING_REJECTED",
            "USER",
            target.getId().toString(),
            ipAddress,
            "{\"decision\":\"" + request.decision() + "\",\"roles\":" + roles + "}"
        );

        notificationService.createAndPush(
            target,
            "ACCOUNT_APPROVAL_DECISION",
            approve ? "Account Approved" : "Account Application Rejected",
            approve
                ? "Your FoodFly partner account has been approved and is now active."
                : "Your FoodFly partner application was rejected. Review onboarding notes in your profile.",
            "USER",
            target.getId().toString(),
            "onboarding-decision-" + target.getId() + "-" + nextStatus + "-" + System.currentTimeMillis()
        );

        return UserMapper.toSummary(target, profile, roles);
    }

    public List<AdminAuditLogResponse> listRecentAuditLogs(int page, int size) {
        List<AuditLogEntity> logs = auditLogRepository.findRecent(page, size);
        return logs.stream()
            .map(l -> new AdminAuditLogResponse(
                l.getId(),
                l.getActorUser() != null ? l.getActorUser().getId() : null,
                l.getActorRole(),
                l.getAction(),
                l.getEntityType(),
                l.getEntityId(),
                l.getIpAddress(),
                l.getDetailsJson(),
                l.getCreatedAt()
            ))
            .toList();
    }

    public record PagedUsersResult(List<UserProfileSummaryResponse> items, PaginationMeta meta) {}
}
