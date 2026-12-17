package com.foodfly.repository;

import com.foodfly.entity.NotificationEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class NotificationRepository implements PanacheRepository<NotificationEntity> {

    public boolean existsByDedupKey(String dedupKey) {
        return count("dedupKey", dedupKey) > 0;
    }

    public List<NotificationEntity> findForUser(Long userId, int limit) {
        return find("recipientUser.id = ?1 ORDER BY createdAt DESC, id DESC", userId)
            .page(0, limit)
            .list();
    }

    public List<NotificationEntity> findForUserPaged(Long userId, boolean unreadOnly, int page, int size) {
        if (unreadOnly) {
            return find("recipientUser.id = ?1 and read = false ORDER BY createdAt DESC, id DESC", userId)
                .page(page, size)
                .list();
        }
        return find("recipientUser.id = ?1 ORDER BY createdAt DESC, id DESC", userId)
            .page(page, size)
            .list();
    }

    public long countForUser(Long userId, boolean unreadOnly) {
        if (unreadOnly) {
            return count("recipientUser.id = ?1 and read = false", userId);
        }
        return count("recipientUser.id = ?1", userId);
    }

    public long countUnread(Long userId) {
        return count("recipientUser.id = ?1 and read = false", userId);
    }

    public Optional<NotificationEntity> findOwned(Long id, Long userId) {
        return find("id = ?1 and recipientUser.id = ?2", id, userId).firstResultOptional();
    }

    public long deleteAllForUser(Long userId) {
        return delete("recipientUser.id = ?1", userId);
    }
}
