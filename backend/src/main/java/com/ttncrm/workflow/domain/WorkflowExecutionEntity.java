package com.ttncrm.workflow.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workflow_executions")
public class WorkflowExecutionEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "rule_id", nullable = false)
    private UUID ruleId;

    @Column(name = "trigger_event", nullable = false, length = 48)
    private String triggerEvent;

    @Column(name = "entity_type", nullable = false, length = 32)
    private String entityType;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Column(nullable = false, length = 24)
    private String status;

    private String detail;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    protected WorkflowExecutionEntity() {}

    public WorkflowExecutionEntity(
            UUID id,
            UUID tenantId,
            UUID ruleId,
            String triggerEvent,
            String entityType,
            UUID entityId,
            String status,
            String detail
    ) {
        this.id = id;
        this.tenantId = tenantId;
        this.ruleId = ruleId;
        this.triggerEvent = triggerEvent;
        this.entityType = entityType;
        this.entityId = entityId;
        this.status = status;
        this.detail = detail;
        this.executedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getRuleId() { return ruleId; }
    public String getTriggerEvent() { return triggerEvent; }
    public String getEntityType() { return entityType; }
    public UUID getEntityId() { return entityId; }
    public String getStatus() { return status; }
    public String getDetail() { return detail; }
    public Instant getExecutedAt() { return executedAt; }
}
