package com.ttncrm.integration.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "webhook_deliveries")
public class WebhookDeliveryEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "endpoint_id", nullable = false)
    private UUID endpointId;

    @Column(name = "event_type", nullable = false, length = 48)
    private String eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @Column(nullable = false, length = 128)
    private String signature;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(name = "response_excerpt")
    private String responseExcerpt;

    @Column(name = "delivered_at", nullable = false)
    private Instant deliveredAt;

    protected WebhookDeliveryEntity() {}

    public WebhookDeliveryEntity(
            UUID id,
            UUID tenantId,
            UUID endpointId,
            String eventType,
            Map<String, Object> payload,
            String signature,
            Integer httpStatus,
            String status,
            String responseExcerpt
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.endpointId = endpointId;
        this.eventType = eventType;
        this.payload = payload;
        this.signature = signature;
        this.httpStatus = httpStatus;
        this.status = status;
        this.responseExcerpt = responseExcerpt;
        this.deliveredAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getEndpointId() { return endpointId; }
    public String getEventType() { return eventType; }
    public Map<String, Object> getPayload() { return payload; }
    public String getSignature() { return signature; }
    public Integer getHttpStatus() { return httpStatus; }
    public String getStatus() { return status; }
    public String getResponseExcerpt() { return responseExcerpt; }
    public Instant getDeliveredAt() { return deliveredAt; }
}
