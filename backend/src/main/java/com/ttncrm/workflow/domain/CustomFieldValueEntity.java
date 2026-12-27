package com.ttncrm.workflow.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "custom_field_values")
public class CustomFieldValueEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 32)
    private CustomFieldEntityType entityType;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "field_values", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> fieldValues;

    @Column(name = "updated_by", nullable = false)
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CustomFieldValueEntity() {}

    public CustomFieldValueEntity(
            UUID id,
            UUID tenantId,
            CustomFieldEntityType entityType,
            UUID entityId,
            Map<String, Object> fieldValues,
            UUID updatedBy
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.entityType = entityType;
        this.entityId = entityId;
        this.fieldValues = fieldValues;
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }

    public void updateValues(Map<String, Object> fieldValues, UUID updatedBy) {
        this.fieldValues = fieldValues;
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public CustomFieldEntityType getEntityType() { return entityType; }
    public UUID getEntityId() { return entityId; }
    public Map<String, Object> getFieldValues() { return fieldValues; }
    public UUID getUpdatedBy() { return updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
}
