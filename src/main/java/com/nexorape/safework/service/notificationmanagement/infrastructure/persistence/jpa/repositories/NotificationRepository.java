package com.nexorape.safework.service.notificationmanagement.infrastructure.persistence.jpa.repositories;

import com.nexorape.safework.service.notificationmanagement.domain.model.entities.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;
import java.util.List;

/**
 * JPA repository for managing Notification entities.
 * Provides CRUD operations and custom queries for retrieving user notifications.
 */

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findTop20ByPushCompletedAtIsNullAndNextPushAtLessThanEqualOrderByCreatedAtAsc(java.time.Instant now);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select n from Notification n where n.id=:id")
    java.util.Optional<Notification> lockForPush(@org.springframework.data.repository.query.Param("id") UUID id);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.Optional<Notification> findByIdAndRecipientIdAndCompanyId(UUID id, String recipientId, Long companyId);
    java.util.List<Notification> findByRecipientIdAndCompanyIdOrderByCreatedAtDesc(String recipientId, Long companyId);

    /**
     * Retrieves all notifications for a given user, ordered from newest to oldest.
     *
     * @param recipientId ID of the notification recipient.
     * @return List of notifications sorted by creation timestamp (descending).
     */

    java.util.List<Notification> findByRecipientIdOrderByCreatedAtDesc(String recipientId);
}
