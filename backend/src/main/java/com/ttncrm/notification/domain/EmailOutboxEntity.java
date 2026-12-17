package com.ttncrm.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "email_outbox")
public class EmailOutboxEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    private EmailEventType eventType;

    @Column(name = "dedup_key", nullable = false, length = 160)
    private String dedupKey;

    @Column(name = "recipient_email", nullable = false, length = 255)
    private String recipientEmail;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Column(name = "body_html", nullable = false, columnDefinition = "TEXT")
    private String bodyHtml;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EmailOutboxStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "next_retry_at", nullable = false)
    private Instant nextRetryAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EmailOutboxEntity() {
    }

    public EmailOutboxEntity(
            UUID id,
            UUID tenantId,
            EmailEventType eventType,
            String dedupKey,
            String recipientEmail,
            String subject,
            String bodyHtml,
            Instant now
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.eventType = eventType;
        this.dedupKey = dedupKey;
        this.recipientEmail = recipientEmail;
        this.subject = subject;
        this.bodyHtml = bodyHtml;
        this.status = EmailOutboxStatus.PENDING;
        this.attempts = 0;
        this.nextRetryAt = now;
        this.createdAt = now;
    }

    public void markQueued() {
        if (this.status == EmailOutboxStatus.PENDING) {
            this.status = EmailOutboxStatus.QUEUED;
        }
    }

    public void markSent(Instant now) {
        this.status = EmailOutboxStatus.SENT;
        this.sentAt = now;
        this.lastError = null;
    }

    public void recordFailure(String errorMessage, Instant nextRetry, int maxAttempts) {
        this.attempts += 1;
        this.lastError = errorMessage != null && errorMessage.length() > 1000
                ? errorMessage.substring(0, 1000)
                : errorMessage;
        if (this.attempts >= maxAttempts) {
            this.status = EmailOutboxStatus.FAILED;
        } else {
            this.status = EmailOutboxStatus.PENDING;
            this.nextRetryAt = nextRetry;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public EmailEventType getEventType() {
        return eventType;
    }

    public String getDedupKey() {
        return dedupKey;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public String getSubject() {
        return subject;
    }

    public String getBodyHtml() {
        return bodyHtml;
    }

    public EmailOutboxStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getNextRetryAt() {
        return nextRetryAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
