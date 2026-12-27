package com.ttncrm.workflow.web;

import com.ttncrm.workflow.domain.WorkflowActionType;
import com.ttncrm.workflow.domain.WorkflowTriggerEvent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public final class WorkflowDtos {

    private WorkflowDtos() {}

    public record CreateWorkflowRuleRequest(
            @NotBlank @Size(max = 128) String name,
            @NotNull WorkflowTriggerEvent triggerEvent,
            @NotNull WorkflowActionType actionType,
            Map<String, Object> actionConfig
    ) {}

    public record ToggleWorkflowRuleRequest(
            boolean active
    ) {}

    public record WorkflowRuleResponse(
            UUID id,
            String name,
            WorkflowTriggerEvent triggerEvent,
            WorkflowActionType actionType,
            Map<String, Object> actionConfig,
            boolean active,
            Instant createdAt
    ) {}

    public record WorkflowExecutionResponse(
            UUID id,
            UUID ruleId,
            String triggerEvent,
            String entityType,
            UUID entityId,
            String status,
            String detail,
            Instant executedAt
    ) {}
}
