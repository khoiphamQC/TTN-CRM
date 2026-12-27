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
@Table(name = "workflow_rules")
public class WorkflowRuleEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 128)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_event", nullable = false, length = 48)
    private WorkflowTriggerEvent triggerEvent;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 48)
    private WorkflowActionType actionType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "action_config", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> actionConfig;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WorkflowRuleEntity() {}

    public WorkflowRuleEntity(
            UUID id,
            UUID tenantId,
            String name,
            WorkflowTriggerEvent triggerEvent,
            WorkflowActionType actionType,
            Map<String, Object> actionConfig,
            UUID createdBy
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.name = name;
        this.triggerEvent = triggerEvent;
        this.actionType = actionType;
        this.actionConfig = actionConfig != null ? actionConfig : Map.of();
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
    public WorkflowTriggerEvent getTriggerEvent() { return triggerEvent; }
    public WorkflowActionType getActionType() { return actionType; }
    public Map<String, Object> getActionConfig() { return actionConfig; }
    public boolean isActive() { return active; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
