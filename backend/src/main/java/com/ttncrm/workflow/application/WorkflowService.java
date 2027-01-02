package com.ttncrm.workflow.application;

import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import com.ttncrm.workflow.domain.WorkflowExecutionEntity;
import com.ttncrm.workflow.domain.WorkflowRuleEntity;
import com.ttncrm.workflow.persistence.WorkflowExecutionRepository;
import com.ttncrm.workflow.persistence.WorkflowRuleRepository;
import com.ttncrm.workflow.web.WorkflowDtos.CreateWorkflowRuleRequest;
import com.ttncrm.workflow.web.WorkflowDtos.WorkflowExecutionResponse;
import com.ttncrm.workflow.web.WorkflowDtos.WorkflowRuleResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkflowService {

    private final WorkflowRuleRepository ruleRepository;
    private final WorkflowExecutionRepository executionRepository;
    private final AuditLogService auditLogService;

    public WorkflowService(
            WorkflowRuleRepository ruleRepository,
            WorkflowExecutionRepository executionRepository,
            AuditLogService auditLogService
    ) {
        this.ruleRepository = ruleRepository;
        this.executionRepository = executionRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public List<WorkflowRuleResponse> listRules() {
        requirePrincipal();
        return ruleRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(WorkflowService::toRuleResponse)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public WorkflowRuleResponse createRule(CreateWorkflowRuleRequest request) {
        TenantPrincipal principal = requirePrincipal();
        WorkflowRuleEntity saved = ruleRepository.save(new WorkflowRuleEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                request.name().trim(),
                request.triggerEvent(),
                request.actionType(),
                request.actionConfig() != null ? request.actionConfig() : Map.of(),
                principal.userId()
        ));

        auditLogService.record(
                "WORKFLOW_RULE_CREATED",
                "WORKFLOW_RULE",
                saved.getId(),
                Map.of(
                        "name", saved.getName(),
                        "triggerEvent", saved.getTriggerEvent().name(),
                        "actionType", saved.getActionType().name()
                )
        );

        return toRuleResponse(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public WorkflowRuleResponse toggleRule(UUID ruleId, boolean active) {
        TenantPrincipal principal = requirePrincipal();
        WorkflowRuleEntity rule = ruleRepository.findByIdAndTenantId(ruleId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "WORKFLOW_RULE_NOT_FOUND", "Workflow rule not found"));
        rule.setActive(active);
        return toRuleResponse(rule);
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public void deleteRule(UUID ruleId) {
        TenantPrincipal principal = requirePrincipal();
        WorkflowRuleEntity rule = ruleRepository.findByIdAndTenantId(ruleId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "WORKFLOW_RULE_NOT_FOUND", "Workflow rule not found"));
        ruleRepository.delete(rule);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public List<WorkflowExecutionResponse> listExecutions() {
        requirePrincipal();
        return executionRepository.findTop50ByOrderByExecutedAtDesc().stream()
                .map(e -> new WorkflowExecutionResponse(
                        e.getId(),
                        e.getRuleId(),
                        e.getTriggerEvent(),
                        e.getEntityType(),
                        e.getEntityId(),
                        e.getStatus(),
                        e.getDetail(),
                        e.getExecutedAt()
                ))
                .toList();
    }

    private static WorkflowRuleResponse toRuleResponse(WorkflowRuleEntity r) {
        return new WorkflowRuleResponse(
                r.getId(),
                r.getName(),
                r.getTriggerEvent(),
                r.getActionType(),
                r.getActionConfig(),
                r.isActive(),
                r.getCreatedAt()
        );
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }
}
