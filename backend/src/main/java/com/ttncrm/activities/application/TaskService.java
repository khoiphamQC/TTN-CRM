package com.ttncrm.activities.application;

import com.ttncrm.activities.domain.TaskEntity;
import com.ttncrm.activities.domain.TaskStatus;
import com.ttncrm.activities.persistence.TaskRepository;
import com.ttncrm.activities.web.ActivityDtos.CreateTaskRequest;
import com.ttncrm.activities.web.ActivityDtos.TaskResponse;
import com.ttncrm.activities.web.ActivityDtos.UpdateTaskStatusRequest;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.application.LeadService;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import com.ttncrm.tenancy.application.MemberService;
import com.ttncrm.tenancy.persistence.MemberQueryRepository.MemberRow;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final OpportunityService opportunityService;
    private final LeadService leadService;
    private final AccountService accountService;
    private final MemberService memberService;

    public TaskService(
            TaskRepository taskRepository,
            OpportunityService opportunityService,
            LeadService leadService,
            AccountService accountService,
            MemberService memberService
    ) {
        this.taskRepository = taskRepository;
        this.opportunityService = opportunityService;
        this.leadService = leadService;
        this.accountService = accountService;
        this.memberService = memberService;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> listTasks(String entityType, UUID entityId, TaskStatus status) {
        TenantPrincipal principal = requirePrincipal();
        Map<UUID, String> memberNames = loadMemberNames();

        List<TaskEntity> rawTasks;
        boolean hasEntityType = entityType != null && !entityType.isBlank();
        boolean hasEntityId = entityId != null;
        if (hasEntityType != hasEntityId) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_ENTITY_PAIR",
                    "entityType and entityId must both be provided"
            );
        }
        if (hasEntityType) {
            String normalizedType = normalizeEntityType(entityType);
            verifyEntityAccess(normalizedType, entityId);
            rawTasks = taskRepository.findAllByEntityTypeAndEntityIdOrderByCreatedAtDesc(normalizedType, entityId);
        } else {
            boolean isManagerOrAdmin = "ORG_ADMIN".equals(principal.role()) || "SALES_MANAGER".equals(principal.role());
            rawTasks = taskRepository.findAllByOrderByDueAtAscCreatedAtDesc().stream()
                    .filter(t -> isManagerOrAdmin
                            || principal.userId().equals(t.getAssigneeId())
                            || principal.userId().equals(t.getCreatedBy()))
                    .toList();
        }

        return rawTasks.stream()
                .filter(t -> status == null || t.getStatus() == status)
                .map(t -> toResponse(t, memberNames))
                .toList();
    }

    @Transactional
    public TaskResponse createTask(CreateTaskRequest request) {
        TenantPrincipal principal = requirePrincipal();
        String normalizedType = null;
        boolean hasEntityType = request.entityType() != null && !request.entityType().isBlank();
        boolean hasEntityId = request.entityId() != null;
        if (hasEntityType != hasEntityId) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_ENTITY_PAIR",
                    "entityType and entityId must both be provided"
            );
        }
        if (hasEntityType) {
            normalizedType = normalizeEntityType(request.entityType());
            verifyEntityAccess(normalizedType, request.entityId());
        }

        UUID assigneeId = request.assigneeId() != null ? request.assigneeId() : principal.userId();
        boolean validAssignee = memberService.listMembers().stream()
                .anyMatch(m -> m.userId().equals(assigneeId) && "ACTIVE".equals(m.status()));
        if (!validAssignee) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ASSIGNEE", "Assignee must be an active member");
        }

        TaskEntity saved = taskRepository.save(new TaskEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                normalizedType,
                request.entityId(),
                request.title().trim(),
                request.description() != null && !request.description().isBlank()
                        ? request.description().trim()
                        : null,
                request.dueAt(),
                request.priority(),
                assigneeId,
                principal.userId()
        ));
        return toResponse(saved, loadMemberNames());
    }

    @Transactional
    public TaskResponse updateStatus(UUID taskId, UpdateTaskStatusRequest request) {
        TenantPrincipal principal = requirePrincipal();
        TaskEntity task = taskRepository.findByIdAndTenantId(taskId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TASK_NOT_FOUND", "Task not found"));

        boolean canModify = "ORG_ADMIN".equals(principal.role())
                || "SALES_MANAGER".equals(principal.role())
                || principal.userId().equals(task.getAssigneeId())
                || principal.userId().equals(task.getCreatedBy());
        if (!canModify) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You do not have permission to update this task");
        }

        task.updateStatus(request.status());
        return toResponse(task, loadMemberNames());
    }

    private void verifyEntityAccess(String entityType, UUID entityId) {
        switch (entityType) {
            case "OPPORTUNITY" -> opportunityService.verifyReadAccess(entityId);
            case "LEAD" -> leadService.getLead(entityId);
            case "ACCOUNT" -> accountService.getAccountDetail(entityId);
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ENTITY_TYPE", "Unsupported entityType");
        }
    }

    private static String normalizeEntityType(String raw) {
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (!List.of("OPPORTUNITY", "LEAD", "ACCOUNT").contains(upper)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ENTITY_TYPE", "Unsupported entityType");
        }
        return upper;
    }

    private Map<UUID, String> loadMemberNames() {
        return memberService.listMembers().stream()
                .collect(Collectors.toMap(MemberRow::userId, MemberRow::fullName, (a, b) -> a));
    }

    private static TaskResponse toResponse(TaskEntity task, Map<UUID, String> memberNames) {
        return new TaskResponse(
                task.getId(),
                task.getEntityType(),
                task.getEntityId(),
                task.getTitle(),
                task.getDescription(),
                task.getDueAt(),
                task.getPriority(),
                task.getStatus(),
                task.getAssigneeId(),
                memberNames.getOrDefault(task.getAssigneeId(), "—"),
                task.getCreatedBy(),
                task.getCompletedAt(),
                task.getCreatedAt()
        );
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }
}
