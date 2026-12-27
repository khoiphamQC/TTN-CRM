package com.ttncrm.workflow.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "custom_field_definitions")
public class CustomFieldDefinitionEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 32)
    private CustomFieldEntityType entityType;

    @Column(name = "field_key", nullable = false, length = 64)
    private String fieldKey;

    @Column(nullable = false, length = 128)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(name = "field_type", nullable = false, length = 24)
    private CustomFieldType fieldType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> options;

    @Column(nullable = false)
    private boolean required;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CustomFieldDefinitionEntity() {}

    public CustomFieldDefinitionEntity(
            UUID id,
            UUID tenantId,
            CustomFieldEntityType entityType,
            String fieldKey,
            String label,
            CustomFieldType fieldType,
            List<String> options,
            boolean required,
            int displayOrder
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.entityType = entityType;
        this.fieldKey = fieldKey;
        this.label = label;
        this.fieldType = fieldType;
        this.options = options != null ? options : List.of();
        this.required = required;
        this.displayOrder = displayOrder;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public CustomFieldEntityType getEntityType() { return entityType; }
    public String getFieldKey() { return fieldKey; }
    public String getLabel() { return label; }
    public CustomFieldType getFieldType() { return fieldType; }
    public List<String> getOptions() { return options; }
    public boolean isRequired() { return required; }
    public int getDisplayOrder() { return displayOrder; }
    public Instant getCreatedAt() { return createdAt; }
}
