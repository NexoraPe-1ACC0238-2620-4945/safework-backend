package com.nexorape.safework.service.notificationmanagement.domain.model.entities;

import com.nexorape.safework.service.notificationmanagement.domain.model.valueobjects.NotificationStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;


/**
 * Notification entity representing a system-generated message sent to a user.
 * Stores basic metadata such as subject, body, status, and timestamps.
 */

@Entity
@Getter
@NoArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String recipientId;

    @Column(length = 180) private String subject;

    @Column(length = 5000) private String body;

    @Enumerated(EnumType.STRING)
    private NotificationStatus status;

    private Instant createdAt;

    private Instant readAt;
    private int pushAttempts;
    private Instant nextPushAt;
    private Instant pushCompletedAt;

    public void finishPush(boolean sent) { if(sent) markAsSent(); pushCompletedAt=Instant.now(); }
    public void retryPush() {
        pushAttempts++;
        if(pushAttempts>=5) finishPush(false);
        else nextPushAt=Instant.now().plusSeconds(60L << (pushAttempts-1));
    }

    public void markAsRead() { if (readAt == null) readAt = Instant.now(); }

    @Column(nullable = false)
    private Long companyId;

    public Notification(String recipientId, String subject, String body, Long companyId) {
        this.recipientId = recipientId;
        this.subject = subject;
        this.body = body;
        this.status = NotificationStatus.PENDING;
        this.createdAt = Instant.now();
        this.nextPushAt = this.createdAt;
        this.companyId = companyId;
    }

    public void markAsSent() {
        this.status = NotificationStatus.SENT;
    }
}
