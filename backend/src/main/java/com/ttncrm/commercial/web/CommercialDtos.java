package com.ttncrm.commercial.web;

import com.ttncrm.commercial.domain.ContractStatus;
import com.ttncrm.commercial.domain.MilestoneStatus;
import com.ttncrm.commercial.domain.QuotationStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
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

public final class CommercialDtos {

    private CommercialDtos() {}

    public record EstimationItemRequest(
            @NotBlank @Size(max = 100) String roleName,
            @Size(max = 32) String seniority,
            @NotNull @DecimalMin("0.01") @DecimalMax("999999.99") BigDecimal manDays,
            @NotNull @DecimalMin("0.00") @DecimalMax("999999999.99") BigDecimal unitRate
    ) {}

    public record CreateEstimationRequest(
            @NotBlank @Size(max = 255) String title,
            @Pattern(regexp = "^[A-Za-z]{3}$") String currency,
            @Size(max = 4000) String notes,
            @NotEmpty @Valid List<EstimationItemRequest> items
    ) {}

    public record EstimationItemResponse(
            UUID id,
            String roleName,
            String seniority,
            BigDecimal manDays,
            BigDecimal unitRate,
            BigDecimal lineTotal,
            int position
    ) {}

    public record EstimationResponse(
            UUID id,
            UUID opportunityId,
            String title,
            String currency,
            BigDecimal totalManDays,
            BigDecimal totalCost,
            String notes,
            UUID createdBy,
            Instant createdAt,
            List<EstimationItemResponse> items
    ) {}

    public record QuotationItemRequest(
            @NotBlank @Size(max = 500) String description,
            @NotNull @DecimalMin("0.01") @DecimalMax("999999.99") BigDecimal quantity,
            @NotNull @DecimalMin("0.00") @DecimalMax("999999999.99") BigDecimal unitPrice
    ) {}

    public record CreateQuotationRequest(
            UUID estimationId,
            @NotBlank @Size(max = 255) String title,
            @Pattern(regexp = "^[A-Za-z]{3}$") String currency,
            @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal discountPct,
            LocalDate validUntil,
            @Size(max = 4000) String notes,
            @Valid List<QuotationItemRequest> items
    ) {}

    public record UpdateQuotationRequest(
            @NotBlank @Size(max = 255) String title,
            @Pattern(regexp = "^[A-Za-z]{3}$") String currency,
            @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal discountPct,
            LocalDate validUntil,
            @Size(max = 4000) String notes,
            @NotEmpty @Valid List<QuotationItemRequest> items
    ) {}

    public record TransitionQuotationRequest(
            @NotNull QuotationStatus status
    ) {}

    public record QuotationItemResponse(
            UUID id,
            String description,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal,
            int position
    ) {}

    public record QuotationResponse(
            UUID id,
            UUID opportunityId,
            UUID estimationId,
            int versionNumber,
            String title,
            QuotationStatus status,
            String currency,
            BigDecimal subtotal,
            BigDecimal discountPct,
            BigDecimal totalAmount,
            LocalDate validUntil,
            String notes,
            UUID createdBy,
            UUID approvedBy,
            Instant approvedAt,
            Instant createdAt,
            List<QuotationItemResponse> items
    ) {}

    public record MilestoneRequest(
            @NotBlank @Size(max = 255) String title,
            @NotNull @DecimalMin("0.00") @DecimalMax("9999999999999.99") BigDecimal amount,
            LocalDate dueDate
    ) {}

    public record CreateContractRequest(
            @NotNull UUID opportunityId,
            UUID quotationId,
            @NotBlank @Size(max = 64) String contractNumber,
            @NotBlank @Size(max = 255) String title,
            @Pattern(regexp = "^[A-Za-z]{3}$") String currency,
            @NotNull @DecimalMin("0.00") @DecimalMax("9999999999999.99") BigDecimal contractValue,
            LocalDate signedAt,
            LocalDate startDate,
            LocalDate endDate,
            @Valid List<MilestoneRequest> milestones
    ) {}

    public record UpdateContractStatusRequest(
            @NotNull ContractStatus status,
            LocalDate signedAt
    ) {}

    public record UpdateMilestoneStatusRequest(
            @NotNull MilestoneStatus status
    ) {}

    public record MilestoneResponse(
            UUID id,
            String title,
            BigDecimal amount,
            LocalDate dueDate,
            MilestoneStatus status,
            Instant paidAt,
            int position
    ) {}

    public record ContractResponse(
            UUID id,
            UUID opportunityId,
            String opportunityTitle,
            String accountName,
            UUID quotationId,
            String contractNumber,
            String title,
            ContractStatus status,
            String currency,
            BigDecimal contractValue,
            LocalDate signedAt,
            LocalDate startDate,
            LocalDate endDate,
            Instant createdAt,
            List<MilestoneResponse> milestones
    ) {}
}
