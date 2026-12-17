package com.ttncrm.outsourcing.web;

import com.ttncrm.outsourcing.domain.HandoverStatus;
import com.ttncrm.outsourcing.domain.ProjectType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class OutsourcingDtos {

    private OutsourcingDtos() {}

    public record RequirementBriefResponse(
            UUID id,
            UUID opportunityId,
            ProjectType projectType,
            String summary,
            String scopeDescription,
            String proposedTechStack,
            String targetTimeline,
            BigDecimal budgetMin,
            BigDecimal budgetMax,
            String currency,
            String presalesNotes,
            UUID updatedBy,
            Instant updatedAt
    ) {}

    public record UpsertRequirementBriefRequest(
            @NotNull ProjectType projectType,
            @Size(max = 5000) String summary,
            @Size(max = 10000) String scopeDescription,
            @Size(max = 2000) String proposedTechStack,
            @Size(max = 255) String targetTimeline,
            @DecimalMin("0.00") @DecimalMax("9999999999999.99") BigDecimal budgetMin,
            @DecimalMin("0.00") @DecimalMax("9999999999999.99") BigDecimal budgetMax,
            @Pattern(regexp = "^[A-Za-z]{3}$", message = "Currency must be a 3-letter ISO code") String currency,
            @Size(max = 5000) String presalesNotes
    ) {}

    public record ChecklistItemResponse(
            UUID id,
            String title,
            boolean completed,
            UUID completedBy,
            Instant completedAt,
            int position
    ) {}

    public record HandoverResponse(
            UUID id,
            UUID opportunityId,
            String opportunityTitle,
            String accountName,
            UUID requirementBriefId,
            UUID deliveryManagerId,
            String deliveryManagerName,
            UUID handedOverBy,
            String handedOverByName,
            HandoverStatus status,
            String projectSummary,
            String keyCommitments,
            String risksAndNotes,
            Instant acceptedAt,
            Instant createdAt,
            List<ChecklistItemResponse> checklist
    ) {}

    public record CreateHandoverRequest(
            @NotNull UUID opportunityId,
            UUID deliveryManagerId,
            @Size(max = 5000) String projectSummary,
            @Size(max = 5000) String keyCommitments,
            @Size(max = 5000) String risksAndNotes,
            List<@Size(min = 1, max = 255) String> checklistTitles
    ) {}

    public record TransitionHandoverRequest(
            @NotNull HandoverStatus status,
            @Size(max = 5000) String risksAndNotes
    ) {}

    public record ToggleChecklistRequest(
            boolean completed
    ) {}
}
