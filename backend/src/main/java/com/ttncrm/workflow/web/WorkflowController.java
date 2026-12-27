package com.ttncrm.workflow.web;

import com.ttncrm.workflow.application.WorkflowService;
import com.ttncrm.workflow.web.WorkflowDtos.CreateWorkflowRuleRequest;
import com.ttncrm.workflow.web.WorkflowDtos.ToggleWorkflowRuleRequest;
import com.ttncrm.workflow.web.WorkflowDtos.WorkflowExecutionResponse;
import com.ttncrm.workflow.web.WorkflowDtos.WorkflowRuleResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/workflows")
public class WorkflowController {

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @GetMapping("/rules")
    public List<WorkflowRuleResponse> listRules() {
        return workflowService.listRules();
    }

    @PostMapping("/rules")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkflowRuleResponse createRule(@Valid @RequestBody CreateWorkflowRuleRequest request) {
        return workflowService.createRule(request);
    }

    @PatchMapping("/rules/{ruleId}")
    public WorkflowRuleResponse toggleRule(
            @PathVariable UUID ruleId,
            @Valid @RequestBody ToggleWorkflowRuleRequest request
    ) {
        return workflowService.toggleRule(ruleId, request.active());
    }

    @DeleteMapping("/rules/{ruleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRule(@PathVariable UUID ruleId) {
        workflowService.deleteRule(ruleId);
    }

    @GetMapping("/executions")
    public List<WorkflowExecutionResponse> listExecutions() {
        return workflowService.listExecutions();
    }
}
