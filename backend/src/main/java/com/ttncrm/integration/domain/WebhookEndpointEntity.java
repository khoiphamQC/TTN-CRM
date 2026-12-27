package com.ttncrm.integration.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "webhook_endpoints")
public class WebhookEndpointEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(name = "target_url", nullable = false, length = 512)
    private String targetUrl;

    @Column(name = "signing_secret", nullable = false, length = 128)
    private String signingSecret;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "subscribed_events", nullable = false, columnDefinition = "jsonb")
    private List<String> subscribedEvents;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WebhookEndpointEntity() {}

    public WebhookEndpointEntity(
            UUID id,
            UUID tenantId,
            String name,
            String targetUrl,
            String signingSecret,
            List<String> subscribedEvents,
            UUID createdBy
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.name = name;
        this.targetUrl = targetUrl;
        this.signingSecret = signingSecret;
        this.subscribedEvents = subscribedEvents;
        this.active = true;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getTargetUrl() { return targetUrl; }
    public String getSigningSecret() { return signingSecret; }
    public List<String> getSubscribedEvents() { return subscribedEvents; }
    public boolean isActive() { return active; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
