package com.ttncrm.success.web;

import com.ttncrm.commercial.domain.ContractStatus;
import com.ttncrm.success.domain.HealthStatus;
import com.ttncrm.success.domain.RenewalStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class CustomerSuccessDtos {

    private CustomerSuccessDtos() {}

    public record UpdateHealthRequest(
            @Min(0) @Max(100) int healthScore,
            @NotNull RenewalStatus renewalStatus,
            LocalDate renewalTargetDate,
            @Size(max = 4000) String notes
    ) {}

    public record CreateUpsellRequest(
            @NotBlank @Size(max = 255) String title,
            @NotNull @DecimalMin("0.00") @DecimalMax("9999999999999.99") BigDecimal estimatedValue,
            LocalDate expectedCloseDate
    ) {}

    public record CustomerSuccessSummary(
            long totalTracked,
            long healthyCount,
            long atRiskCount,
            long criticalCount,
            long expiringSoonCount,
            long renewedCount
    ) {}

    public record CustomerSuccessContractItem(
            UUID contractId,
            String contractNumber,
            String contractTitle,
            ContractStatus contractStatus,
            String accountName,
            UUID opportunityId,
            String currency,
            BigDecimal contractValue,
            LocalDate endDate,
            int healthScore,
            HealthStatus healthStatus,
            RenewalStatus renewalStatus,
            LocalDate renewalTargetDate,
            Long daysUntilRenewal,
            boolean renewalAlert,
            Instant lastCheckinAt,
            UUID upsellOpportunityId,
            String notes
    ) {}

    public record CustomerSuccessOverviewResponse(
            CustomerSuccessSummary summary,
            List<CustomerSuccessContractItem> items
    ) {}
}
