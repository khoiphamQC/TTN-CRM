package com.ttncrm.sales.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class SalesDtos {

    private SalesDtos() {}

    public record PipelineStageResponse(
            UUID id,
            String name,
            String code,
            int position,
            int probability,
            boolean closedWon,
            boolean closedLost
    ) {}

    public record OpportunityResponse(
            UUID id,
            UUID accountId,
            String accountName,
            UUID primaryContactId,
            UUID stageId,
            String stageCode,
            String stageName,
            boolean closedWon,
            boolean closedLost,
            String title,
            BigDecimal estimatedValue,
            String currency,
            LocalDate expectedCloseDate,
            UUID ownerId,
            String ownerName,
            UUID presalesId,
            String presalesName,
            String lostReason,
            Instant closedAt,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record CreateOpportunityRequest(
            @NotNull UUID accountId,
            UUID primaryContactId,
            UUID stageId,
            @NotBlank @Size(max = 255) String title,
            @DecimalMin("0.00") BigDecimal estimatedValue,
            @Size(min = 3, max = 3) String currency,
            LocalDate expectedCloseDate,
            UUID ownerId
    ) {}

    public record UpdateOpportunityRequest(
            @Size(max = 255) String title,
            @DecimalMin("0.00") BigDecimal estimatedValue,
            @Size(min = 3, max = 3) String currency,
            LocalDate expectedCloseDate
    ) {}

    public record ChangeStageRequest(
            @NotNull UUID stageId,
            @Size(max = 2000) String lostReason
    ) {}

    public record AssignPresalesRequest(
            UUID presalesId
    ) {}
}
