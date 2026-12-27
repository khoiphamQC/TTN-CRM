package com.ttncrm.workflow.application;

import com.ttncrm.activities.application.TaskService;
import com.ttncrm.activities.domain.TaskPriority;
import com.ttncrm.activities.web.ActivityDtos.CreateTaskRequest;
import com.ttncrm.integration.application.WebhookService;
import com.ttncrm.notification.application.NotificationService;
import com.ttncrm.shared.events.CrmDomainEvent;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.workflow.domain.WorkflowExecutionEntity;
import com.ttncrm.workflow.domain.WorkflowRuleEntity;
import com.ttncrm.workflow.domain.WorkflowTriggerEvent;
import com.ttncrm.workflow.persistence.WorkflowExecutionRepository;
import com.ttncrm.workflow.persistence.WorkflowRuleRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class WorkflowAutomationListener {

    private static final Logger log = LoggerFactory.getLogger(WorkflowAutomationListener.class);

    private final WorkflowRuleRepository ruleRepository;
    private final WorkflowExecutionRepository executionRepository;
    private final TaskService taskService;
    private final NotificationService notificationService;
    private final WebhookService webhookService;

    public WorkflowAutomationListener(
            WorkflowRuleRepository ruleRepository,
            WorkflowExecutionRepository executionRepository,
            TaskService taskService,
            NotificationService notificationService,
            WebhookService webhookService
    ) {
        this.ruleRepository = ruleRepository;
        this.executionRepository = executionRepository;
        this.taskService = taskService;
        this.notificationService = notificationService;
        this.webhookService = webhookService;
    }

    @EventListener
    public void onCrmDomainEvent(CrmDomainEvent event) {
        if (TenantContext.get().isEmpty()) {
            return;
        }
        WorkflowTriggerEvent trigger;
        try {
            trigger = WorkflowTriggerEvent.valueOf(event.eventType());
        } catch (IllegalArgumentException ex) {
            return;
        }

        List<WorkflowRuleEntity> rules =
                ruleRepository.findAllByTriggerEventAndActiveTrueOrderByCreatedAtAsc(trigger);
        Set<UUID> dispatchedWebhookIds = new HashSet<>();

        for (WorkflowRuleEntity rule : rules) {
            String status = "SUCCESS";
            String detail;
            try {
                detail = executeRule(rule, event, dispatchedWebhookIds);
            } catch (Exception ex) {
                status = "FAILED";
                detail = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
                log.warn("Workflow rule {} failed for event {}: {}", rule.getId(), event.eventType(), detail);
            }
            executionRepository.save(new WorkflowExecutionEntity(
                    UUID.randomUUID(),
                    event.tenantId(),
                    rule.getId(),
                    event.eventType(),
                    event.entityType(),
                    event.entityId(),
                    status,
                    detail
            ));
        }

        try {
            webhookService.dispatchForSubscribedEndpoints(
                    event.eventType(),
                    event.payload(),
                    dispatchedWebhookIds
            );
        } catch (Exception ex) {
            log.warn("Subscribed webhook dispatch failed for event {}: {}", event.eventType(), ex.getMessage());
        }
    }

    private String executeRule(
            WorkflowRuleEntity rule,
            CrmDomainEvent event,
            Set<UUID> dispatchedWebhookIds
    ) {
        Map<String, Object> config = rule.getActionConfig() != null ? rule.getActionConfig() : Map.of();
        return switch (rule.getActionType()) {
            case CREATE_TASK -> {
                String template = stringConfig(config, "titleTemplate", "Follow up: {{title}}");
                String taskTitle = template.replace("{{title}}", event.title() != null ? event.title() : "");
                int dueDays = intConfig(config, "dueDays", 2);
                TaskPriority priority = TaskPriority.MEDIUM;
                Object rawPriority = config.get("priority");
                if (rawPriority != null) {
                    try {
                        priority = TaskPriority.valueOf(String.valueOf(rawPriority).toUpperCase());
                    } catch (IllegalArgumentException ignored) {
                        priority = TaskPriority.MEDIUM;
                    }
                }
                Instant dueAt = Instant.now().plus(Math.max(dueDays, 0), ChronoUnit.DAYS);
                UUID assigneeId = event.ownerId() != null ? event.ownerId() : event.actorId();
                var task = taskService.createTask(new CreateTaskRequest(
                        event.entityType(),
                        event.entityId(),
                        taskTitle,
                        "Tự động tạo bởi Workflow: " + rule.getName(),
                        dueAt,
                        priority,
                        assigneeId
                ));
                yield "Created task: " + task.title();
            }
            case SEND_NOTIFICATION -> {
                String template = stringConfig(config, "messageTemplate", "Workflow triggered for: {{title}}");
                String message = template.replace("{{title}}", event.title() != null ? event.title() : "");
                UUID recipientId = event.ownerId() != null ? event.ownerId() : event.actorId();
                notificationService.notify(
                        recipientId,
                        "WORKFLOW_ALERT",
                        rule.getName(),
                        message,
                        event.entityType(),
                        event.entityId()
                );
                yield "Notification sent to user " + recipientId;
            }
            case DISPATCH_WEBHOOK -> {
                String endpointIdRaw = stringConfig(config, "webhookEndpointId", "");
                if (endpointIdRaw.isBlank()) {
                    throw new IllegalArgumentException("Missing webhookEndpointId in actionConfig");
                }
                UUID endpointId = UUID.fromString(endpointIdRaw);
                var delivery = webhookService.dispatchToEndpoint(endpointId, event.eventType(), event.payload());
                dispatchedWebhookIds.add(endpointId);
                yield "Webhook delivery status: " + delivery.status();
            }
        };
    }

    private static String stringConfig(Map<String, Object> config, String key, String defaultValue) {
        Object value = config.get(key);
        if (value == null) return defaultValue;
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? defaultValue : text;
    }

    private static int intConfig(Map<String, Object> config, String key, int defaultValue) {
        Object value = config.get(key);
        if (value instanceof Number n) return n.intValue();
        if (value instanceof String s) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }
}
