package com.ttncrm.sales.web;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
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

    public record CreatePipelineStageRequest(
            @NotBlank @Size(min = 2, max = 128) String name,
            @Min(0) @Max(100) int probability
    ) {}

    public record UpdatePipelineStageRequest(
            @NotBlank @Size(min = 2, max = 128) String name,
            @Min(0) @Max(100) int probability
    ) {}

    public record ReorderPipelineStagesRequest(
            @NotEmpty List<@NotNull UUID> stageIds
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
            @DecimalMin("0.00") @DecimalMax("9999999999999.99") BigDecimal estimatedValue,
            @Pattern(regexp = "^[A-Za-z]{3}$", message = "Currency must be a 3-letter ISO code") String currency,
            LocalDate expectedCloseDate,
            UUID ownerId
    ) {}

    public record UpdateOpportunityRequest(
            @Size(max = 255) String title,
            @DecimalMin("0.00") @DecimalMax("9999999999999.99") BigDecimal estimatedValue,
            @Pattern(regexp = "^[A-Za-z]{3}$", message = "Currency must be a 3-letter ISO code") String currency,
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
