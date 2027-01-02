package com.ttncrm.success.application;

import com.ttncrm.authorization.application.RbacService;
import com.ttncrm.authorization.domain.PermissionKey;
import com.ttncrm.commercial.application.ContractService;
import com.ttncrm.commercial.domain.ContractStatus;
import com.ttncrm.commercial.web.CommercialDtos.ContractResponse;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.OpportunityResponse;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import com.ttncrm.success.domain.CustomerHealthProfileEntity;
import com.ttncrm.success.domain.HealthStatus;
import com.ttncrm.success.domain.RenewalStatus;
import com.ttncrm.success.persistence.CustomerHealthProfileRepository;
import com.ttncrm.success.web.CustomerSuccessDtos.CreateUpsellRequest;
import com.ttncrm.success.web.CustomerSuccessDtos.CustomerSuccessContractItem;
import com.ttncrm.success.web.CustomerSuccessDtos.CustomerSuccessOverviewResponse;
import com.ttncrm.success.web.CustomerSuccessDtos.CustomerSuccessSummary;
import com.ttncrm.success.web.CustomerSuccessDtos.UpdateHealthRequest;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerSuccessService {

    private static final int DEFAULT_HEALTH_SCORE = 85;

    private final CustomerHealthProfileRepository profileRepository;
    private final ContractService contractService;
    private final OpportunityService opportunityService;
    private final AuditLogService auditLogService;
    private final RbacService rbacService;

    public CustomerSuccessService(
            CustomerHealthProfileRepository profileRepository,
            ContractService contractService,
            OpportunityService opportunityService,
            AuditLogService auditLogService,
            RbacService rbacService
    ) {
        this.profileRepository = profileRepository;
        this.contractService = contractService;
        this.opportunityService = opportunityService;
        this.auditLogService = auditLogService;
        this.rbacService = rbacService;
    }

    @Transactional(readOnly = true)
    public CustomerSuccessOverviewResponse listOverview() {
        requirePrincipal();
        List<ContractResponse> contracts = contractService.listContracts().stream()
                .filter(c -> c.status() != ContractStatus.TERMINATED)
                .toList();

        Map<UUID, CustomerHealthProfileEntity> profileByContract = profileRepository.findAllByOrderByUpdatedAtDesc()
                .stream()
                .collect(Collectors.toMap(CustomerHealthProfileEntity::getContractId, p -> p, (a, b) -> a));

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<CustomerSuccessContractItem> items = contracts.stream()
                .map(c -> toItem(c, profileByContract.get(c.id()), today))
                .toList();

        long healthyCount = items.stream().filter(i -> i.healthStatus() == HealthStatus.HEALTHY).count();
        long atRiskCount = items.stream().filter(i -> i.healthStatus() == HealthStatus.AT_RISK).count();
        long criticalCount = items.stream().filter(i -> i.healthStatus() == HealthStatus.CRITICAL).count();
        long expiringSoonCount = items.stream().filter(CustomerSuccessContractItem::renewalAlert).count();
        long renewedCount = items.stream().filter(i -> i.renewalStatus() == RenewalStatus.RENEWED).count();

        return new CustomerSuccessOverviewResponse(
                new CustomerSuccessSummary(
                        items.size(),
                        healthyCount,
                        atRiskCount,
                        criticalCount,
                        expiringSoonCount,
                        renewedCount
                ),
                items
        );
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP', 'DELIVERY')")
    public CustomerSuccessContractItem updateHealth(UUID contractId, UpdateHealthRequest request) {
        TenantPrincipal principal = requirePrincipal();
        rbacService.requirePermission(PermissionKey.CUSTOMER_SUCCESS_WRITE);
        ContractResponse contract = requireAccessibleContract(contractId);

        LocalDate targetDate = request.renewalTargetDate() != null
                ? request.renewalTargetDate()
                : contract.endDate();

        CustomerHealthProfileEntity profile = profileRepository
                .findByTenantIdAndContractId(principal.tenantId(), contractId)
                .orElseGet(() -> new CustomerHealthProfileEntity(
                        UUID.randomUUID(),
                        principal.tenantId(),
                        contractId,
                        request.healthScore(),
                        request.renewalStatus(),
                        targetDate,
                        principal.userId()
                ));

        profile.updateHealth(
                request.healthScore(),
                request.renewalStatus(),
                targetDate,
                request.notes() != null ? request.notes().trim() : null,
                principal.userId()
        );
        CustomerHealthProfileEntity saved = profileRepository.save(profile);

        auditLogService.record(
                "CUSTOMER_HEALTH_UPDATED",
                "CUSTOMER_HEALTH_PROFILE",
                saved.getId(),
                Map.of(
                        "contractNumber", contract.contractNumber(),
                        "healthScore", saved.getHealthScore(),
                        "healthStatus", saved.getHealthStatus().name(),
                        "renewalStatus", saved.getRenewalStatus().name()
                )
        );

        return toItem(contract, saved, LocalDate.now(ZoneOffset.UTC));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public CustomerSuccessContractItem createUpsellOpportunity(UUID contractId, CreateUpsellRequest request) {
        TenantPrincipal principal = requirePrincipal();
        ContractResponse contract = requireAccessibleContract(contractId);

        CustomerHealthProfileEntity profile = profileRepository
                .findByTenantIdAndContractId(principal.tenantId(), contractId)
                .orElseGet(() -> new CustomerHealthProfileEntity(
                        UUID.randomUUID(),
                        principal.tenantId(),
                        contractId,
                        DEFAULT_HEALTH_SCORE,
                        RenewalStatus.MONITORING,
                        contract.endDate(),
                        principal.userId()
                ));

        if (profile.getUpsellOpportunityId() != null) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "UPSELL_ALREADY_EXISTS",
                    "An upsell opportunity has already been created for this contract"
            );
        }

        OpportunityResponse sourceOpp = opportunityService.getOpportunity(contract.opportunityId());
        LocalDate closeDate = request.expectedCloseDate() != null
                ? request.expectedCloseDate()
                : LocalDate.now(ZoneOffset.UTC).plusDays(30);

        OpportunityResponse upsellOpp = opportunityService.createOpportunity(new CreateOpportunityRequest(
                sourceOpp.accountId(),
                sourceOpp.primaryContactId(),
                null,
                request.title().trim(),
                request.estimatedValue(),
                contract.currency(),
                closeDate,
                principal.userId()
        ));

        profile.linkUpsellOpportunity(upsellOpp.id(), principal.userId());
        CustomerHealthProfileEntity saved = profileRepository.save(profile);

        auditLogService.record(
                "UPSELL_OPPORTUNITY_CREATED",
                "CUSTOMER_HEALTH_PROFILE",
                saved.getId(),
                Map.of(
                        "contractNumber", contract.contractNumber(),
                        "upsellOpportunityId", upsellOpp.id().toString(),
                        "title", upsellOpp.title()
                )
        );

        return toItem(contract, saved, LocalDate.now(ZoneOffset.UTC));
    }

    private ContractResponse requireAccessibleContract(UUID contractId) {
        return contractService.listContracts().stream()
                .filter(c -> c.id().equals(contractId) && c.status() != ContractStatus.TERMINATED)
                .findFirst()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "CONTRACT_NOT_FOUND",
                        "Contract not found or terminated"
                ));
    }

    private static CustomerSuccessContractItem toItem(
            ContractResponse contract,
            CustomerHealthProfileEntity profile,
            LocalDate today
    ) {
        int score = profile != null ? profile.getHealthScore() : DEFAULT_HEALTH_SCORE;
        HealthStatus healthStatus = profile != null ? profile.getHealthStatus() : HealthStatus.fromScore(score);
        RenewalStatus renewalStatus = profile != null ? profile.getRenewalStatus() : RenewalStatus.MONITORING;
        LocalDate targetDate = profile != null && profile.getRenewalTargetDate() != null
                ? profile.getRenewalTargetDate()
                : contract.endDate();
        Long daysUntilRenewal = targetDate != null ? ChronoUnit.DAYS.between(today, targetDate) : null;
        boolean renewalAlert = daysUntilRenewal != null
                && daysUntilRenewal <= 30
                && renewalStatus != RenewalStatus.RENEWED
                && renewalStatus != RenewalStatus.CHURNED;

        return new CustomerSuccessContractItem(
                contract.id(),
                contract.contractNumber(),
                contract.title(),
                contract.status(),
                contract.accountName(),
                contract.opportunityId(),
                contract.currency(),
                contract.contractValue(),
                contract.endDate(),
                score,
                healthStatus,
                renewalStatus,
                targetDate,
                daysUntilRenewal,
                renewalAlert,
                profile != null ? profile.getLastCheckinAt() : null,
                profile != null ? profile.getUpsellOpportunityId() : null,
                profile != null ? profile.getNotes() : null
        );
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }
}
