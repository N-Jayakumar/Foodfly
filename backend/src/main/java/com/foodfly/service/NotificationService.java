package com.foodfly.service;

import com.foodfly.dto.Phase9Dtos.NotificationInboxResponse;
import com.foodfly.dto.Phase9Dtos.NotificationPreferencesView;
import com.foodfly.dto.Phase9Dtos.NotificationView;
import com.foodfly.dto.Phase9Dtos.UpdateNotificationPreferencesRequest;
import com.foodfly.entity.NotificationEntity;
import com.foodfly.entity.NotificationPreferenceEntity;
import com.foodfly.entity.UserAccountEntity;
import com.foodfly.entity.UserStatus;
import com.foodfly.exception.ApiException;
import com.foodfly.exception.ErrorCode;
import com.foodfly.repository.NotificationPreferenceRepository;
import com.foodfly.repository.NotificationRepository;
import com.foodfly.repository.UserAccountRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.time.Instant;
import java.util.List;

@ApplicationScoped
public class NotificationService {

    @Inject
    NotificationRepository notificationRepository;

    @Inject
    NotificationPreferenceRepository preferenceRepository;

    @Inject
    UserAccountRepository userAccountRepository;

    @Inject
    RealtimeHubService realtimeHub;

    @Transactional
    public NotificationView createAndPush(
        UserAccountEntity recipient,
        String eventType,
        String title,
        String message,
        String resourceType,
        String resourceId,
        String dedupKey
    ) {
        if (recipient == null || dedupKey == null || dedupKey.isBlank()) {
            return null;
        }
        if (notificationRepository.existsByDedupKey(dedupKey)) {
            return null;
        }
        if (!isCategoryEnabledForUser(recipient.getId(), eventType)) {
            return null;
        }
        NotificationEntity entity = new NotificationEntity();
        entity.setRecipientUser(recipient);
        entity.setEventType(eventType);
        entity.setTitle(title);
        entity.setMessage(message);
        entity.setResourceType(resourceType);
        entity.setResourceId(resourceId);
        entity.setDedupKey(dedupKey);
        notificationRepository.persist(entity);
        notificationRepository.getEntityManager().flush();

        NotificationView view = toView(entity);
        realtimeHub.publish("user:" + recipient.getId(), eventType, title, message, view);
        return view;
    }

    @Transactional
    public void notifyAdmins(
        String eventType,
        String title,
        String message,
        String resourceType,
        String resourceId,
        String dedupKeyPrefix
    ) {
        if (dedupKeyPrefix == null || dedupKeyPrefix.isBlank()) {
            return;
        }
        List<UserAccountEntity> admins = userAccountRepository.getEntityManager()
            .createQuery(
                "SELECT DISTINCT ur.user FROM UserRoleEntity ur "
                    + "WHERE ur.role.code = 'ADMIN' AND ur.user.status = :active",
                UserAccountEntity.class
            )
            .setParameter("active", UserStatus.ACTIVE)
            .getResultList();

        for (UserAccountEntity admin : admins) {
            createAndPush(
                admin,
                eventType,
                title,
                message,
                resourceType,
                resourceId,
                dedupKeyPrefix + ":" + admin.getId()
            );
        }
    }

    public NotificationInboxResponse getInbox(UserAccountEntity user) {
        return getInbox(user, false, 0, 50);
    }

    public NotificationInboxResponse getInbox(UserAccountEntity user, boolean unreadOnly, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        List<NotificationView> items = notificationRepository
            .findForUserPaged(user.getId(), unreadOnly, safePage, safeSize)
            .stream()
            .map(this::toView)
            .toList();
        long totalCount = notificationRepository.countForUser(user.getId(), unreadOnly);
        long unread = notificationRepository.countUnread(user.getId());
        boolean hasMore = ((long) (safePage + 1) * safeSize) < totalCount;
        return new NotificationInboxResponse(unread, items, totalCount, hasMore, safePage, safeSize);
    }

    @Transactional
    public NotificationView markRead(UserAccountEntity user, Long notificationId) {
        NotificationEntity entity = notificationRepository.findOwned(notificationId, user.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Notification not found"
            ));
        if (!entity.isRead()) {
            entity.setRead(true);
            entity.setReadAt(Instant.now());
        }
        return toView(entity);
    }

    @Transactional
    public int markAllRead(UserAccountEntity user) {
        Instant now = Instant.now();
        return notificationRepository.update(
            "read = true, readAt = ?1 where recipientUser.id = ?2 and read = false",
            now,
            user.getId()
        );
    }

    @Transactional
    public void deleteNotification(UserAccountEntity user, Long notificationId) {
        NotificationEntity entity = notificationRepository.findOwned(notificationId, user.getId())
            .orElseThrow(() -> new ApiException(
                Response.Status.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                "Notification not found"
            ));
        notificationRepository.delete(entity);
    }

    @Transactional
    public long clearAll(UserAccountEntity user) {
        return notificationRepository.deleteAllForUser(user.getId());
    }

    public NotificationPreferencesView getPreferences(UserAccountEntity user) {
        return preferenceRepository.findByUserId(user.getId())
            .map(this::toPrefView)
            .orElse(new NotificationPreferencesView(true, true, true, true, true));
    }

    @Transactional
    public NotificationPreferencesView updatePreferences(
        UserAccountEntity user,
        UpdateNotificationPreferencesRequest req
    ) {
        NotificationPreferenceEntity pref = preferenceRepository.findByUserId(user.getId())
            .orElseGet(() -> {
                NotificationPreferenceEntity created = new NotificationPreferenceEntity();
                created.setUser(user);
                return created;
            });
        pref.setOrderUpdates(req.orderUpdates());
        pref.setPaymentUpdates(req.paymentUpdates());
        pref.setDeliveryUpdates(req.deliveryUpdates());
        pref.setPromotionalOffers(req.promotionalOffers());
        pref.setAccountAlerts(true);
        preferenceRepository.persist(pref);
        return toPrefView(pref);
    }

    private boolean isCategoryEnabledForUser(Long userId, String eventType) {
        if (eventType == null || userId == null) {
            return true;
        }
        String upper = eventType.toUpperCase();
        // Essential security, account, approval, and admin operational alerts cannot be silenced
        if (upper.startsWith("ACCOUNT_") || upper.startsWith("SECURITY_") || upper.startsWith("ADMIN_")
            || upper.contains("APPROVAL") || upper.contains("LOW_STOCK") || upper.contains("SUPPORT")) {
            return true;
        }
        NotificationPreferenceEntity pref = preferenceRepository.findByUserId(userId).orElse(null);
        if (pref == null) {
            return true;
        }
        if (upper.startsWith("PROMO_") || upper.startsWith("OFFER_")) {
            return pref.isPromotionalOffers();
        }
        if (upper.startsWith("PAYMENT_") || upper.startsWith("REFUND_")) {
            return pref.isPaymentUpdates();
        }
        if (upper.startsWith("DELIVERY_") || upper.startsWith("ASSIGNMENT_")) {
            return pref.isDeliveryUpdates();
        }
        if (upper.startsWith("ORDER_") || upper.startsWith("SCHEDULED_ORDER")) {
            return pref.isOrderUpdates();
        }
        return true;
    }

    private NotificationPreferencesView toPrefView(NotificationPreferenceEntity pref) {
        return new NotificationPreferencesView(
            pref.isOrderUpdates(),
            pref.isPaymentUpdates(),
            pref.isDeliveryUpdates(),
            pref.isPromotionalOffers(),
            true
        );
    }

    private NotificationView toView(NotificationEntity n) {
        return new NotificationView(
            n.getId(),
            n.getEventType(),
            n.getTitle(),
            n.getMessage(),
            n.getResourceType(),
            n.getResourceId(),
            n.isRead(),
            n.getReadAt(),
            n.getCreatedAt()
        );
    }
}
