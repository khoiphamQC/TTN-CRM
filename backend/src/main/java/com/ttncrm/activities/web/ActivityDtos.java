package com.ttncrm.activities.web;

import com.ttncrm.activities.domain.ActivityType;
import com.ttncrm.activities.domain.TaskPriority;
import com.ttncrm.activities.domain.TaskStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class ActivityDtos {

    private ActivityDtos() {}

    public record ActivityResponse(
            UUID id,
            String entityType,
            UUID entityId,
            ActivityType activityType,
            String subject,
            String description,
            Instant occurredAt,
            UUID createdBy,
            String createdByName,
            Instant createdAt
    ) {}

    public record CreateActivityRequest(
            @NotBlank String entityType,
            @NotNull UUID entityId,
            @NotNull ActivityType activityType,
            @NotBlank @Size(max = 255) String subject,
            @Size(max = 4000) String description,
            Instant occurredAt
    ) {}

    public record TaskResponse(
            UUID id,
            String entityType,
            UUID entityId,
            String title,
            String description,
            Instant dueAt,
            TaskPriority priority,
            TaskStatus status,
            UUID assigneeId,
            String assigneeName,
            UUID createdBy,
            Instant completedAt,
            Instant createdAt
    ) {}

    public record CreateTaskRequest(
            String entityType,
            UUID entityId,
            @NotBlank @Size(max = 255) String title,
            @Size(max = 4000) String description,
            Instant dueAt,
            TaskPriority priority,
            UUID assigneeId
    ) {}

    public record UpdateTaskStatusRequest(
            @NotNull TaskStatus status
    ) {}

    public record SendCrmEmailRequest(
            @NotBlank String entityType,
            @NotNull UUID entityId,
            @NotBlank @Email @Size(max = 255) String recipientEmail,
            @NotBlank @Size(max = 255) String subject,
            @NotBlank @Size(max = 8000) String body
    ) {}

    public record ScheduleMeetingRequest(
            @NotBlank String entityType,
            @NotNull UUID entityId,
            @NotBlank @Size(max = 255) String subject,
            @Size(max = 4000) String description,
            @NotNull Instant startAt,
            @Min(15) @Max(480) Integer durationMinutes,
            @Email @Size(max = 255) String attendeeEmail
    ) {}
}
