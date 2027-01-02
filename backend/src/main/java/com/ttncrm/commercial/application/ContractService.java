package com.ttncrm.commercial.application;

import com.ttncrm.commercial.domain.ContractEntity;
import com.ttncrm.commercial.domain.ContractMilestoneEntity;
import com.ttncrm.commercial.domain.ContractStatus;
import com.ttncrm.commercial.domain.QuotationEntity;
import com.ttncrm.commercial.domain.QuotationStatus;
import com.ttncrm.commercial.persistence.ContractMilestoneRepository;
import com.ttncrm.commercial.persistence.ContractRepository;
import com.ttncrm.commercial.persistence.QuotationRepository;
import com.ttncrm.commercial.web.CommercialDtos.ContractResponse;
import com.ttncrm.commercial.web.CommercialDtos.CreateContractRequest;
import com.ttncrm.commercial.web.CommercialDtos.MilestoneResponse;
import com.ttncrm.commercial.web.CommercialDtos.UpdateContractStatusRequest;
import com.ttncrm.commercial.web.CommercialDtos.UpdateMilestoneStatusRequest;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.OpportunityResponse;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContractService {

    private final ContractRepository contractRepository;
    private final ContractMilestoneRepository milestoneRepository;
    private final QuotationRepository quotationRepository;
    private final OpportunityService opportunityService;
    private final AuditLogService auditLogService;

    public ContractService(
            ContractRepository contractRepository,
            ContractMilestoneRepository milestoneRepository,
            QuotationRepository quotationRepository,
            OpportunityService opportunityService,
            AuditLogService auditLogService
    ) {
        this.contractRepository = contractRepository;
        this.milestoneRepository = milestoneRepository;
        this.quotationRepository = quotationRepository;
        this.opportunityService = opportunityService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<ContractResponse> listContracts() {
        TenantPrincipal principal = requirePrincipal();
        Map<UUID, OpportunityResponse> oppMap = opportunityService.listOpportunities(null, null).stream()
                .collect(Collectors.toMap(OpportunityResponse::id, o -> o, (a, b) -> a));

        boolean isOrgWide = "ORG_ADMIN".equals(principal.role()) || "SALES_MANAGER".equals(principal.role());
        return contractRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(c -> isOrgWide || oppMap.containsKey(c.getOpportunityId()))
                .map(c -> toResponse(
                        c,
                        oppMap.get(c.getOpportunityId()),
                        milestoneRepository.findAllByContractIdOrderByPositionAsc(c.getId())
                ))
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public ContractResponse createContract(CreateContractRequest request) {
        TenantPrincipal principal = requirePrincipal();
        OpportunityResponse opp = opportunityService.getOpportunity(request.opportunityId());

        // BR-COM-03: Opportunity must be CLOSED_WON
        if (!opp.closedWon()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "OPPORTUNITY_NOT_WON",
                    "Opportunity must be CLOSED_WON before creating a Contract"
            );
        }

        if (contractRepository.findByOpportunityIdAndTenantId(opp.id(), principal.tenantId()).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "CONTRACT_ALREADY_EXISTS",
                    "A contract already exists for this opportunity"
            );
        }

        String contractNumber = request.contractNumber().trim();
        if (contractRepository.findByTenantIdAndContractNumberIgnoreCase(principal.tenantId(), contractNumber).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "CONTRACT_NUMBER_EXISTS",
                    "Contract number already exists in this organization"
            );
        }

        if (request.quotationId() != null) {
            QuotationEntity quotation = quotationRepository.findByIdAndTenantId(request.quotationId(), principal.tenantId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QUOTATION_NOT_FOUND", "Quotation not found"));
            if (!quotation.getOpportunityId().equals(opp.id())
                    || (quotation.getStatus() != QuotationStatus.APPROVED && quotation.getStatus() != QuotationStatus.SENT)) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "INVALID_QUOTATION_FOR_CONTRACT",
                        "Linked quotation must belong to the opportunity and be SENT or APPROVED"
                );
            }
        }

        BigDecimal contractValue = request.contractValue().setScale(2, RoundingMode.HALF_UP);
        UUID contractId = UUID.randomUUID();
        List<ContractMilestoneEntity> milestonesToSave = new ArrayList<>();
        if (request.milestones() != null && !request.milestones().isEmpty()) {
            BigDecimal milestoneSum = BigDecimal.ZERO;
            for (int i = 0; i < request.milestones().size(); i++) {
                var m = request.milestones().get(i);
                BigDecimal amt = m.amount().setScale(2, RoundingMode.HALF_UP);
                milestoneSum = milestoneSum.add(amt);
                milestonesToSave.add(new ContractMilestoneEntity(
                        UUID.randomUUID(),
                        principal.tenantId(),
                        contractId,
                        m.title().trim(),
                        amt,
                        m.dueDate(),
                        i
                ));
            }
            if (milestoneSum.compareTo(contractValue) > 0) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "MILESTONES_EXCEED_CONTRACT_VALUE",
                        "Total milestone amounts cannot exceed contract value"
                );
            }
        }

        ContractEntity saved = contractRepository.save(new ContractEntity(
                contractId,
                principal.tenantId(),
                opp.id(),
                request.quotationId(),
                contractNumber,
                request.title().trim(),
                request.currency() != null ? request.currency().toUpperCase(Locale.ROOT) : opp.currency(),
                contractValue,
                request.signedAt(),
                request.startDate(),
                request.endDate(),
                principal.userId()
        ));
        List<ContractMilestoneEntity> savedMilestones = milestonesToSave.isEmpty()
                ? List.of()
                : milestoneRepository.saveAll(milestonesToSave);

        auditLogService.record(
                "CONTRACT_CREATED",
                "CONTRACT",
                saved.getId(),
                Map.of("contractNumber", saved.getContractNumber(), "opportunityId", opp.id().toString())
        );

        return toResponse(saved, opp, savedMilestones);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public ContractResponse updateStatus(UUID contractId, UpdateContractStatusRequest request) {
        TenantPrincipal principal = requirePrincipal();
        ContractEntity contract = contractRepository.findByIdAndTenantId(contractId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CONTRACT_NOT_FOUND", "Contract not found"));

        contract.updateStatus(request.status(), request.signedAt());
        auditLogService.record(
                "CONTRACT_STATUS_CHANGED",
                "CONTRACT",
                contract.getId(),
                Map.of("status", request.status().name())
        );

        OpportunityResponse opp = opportunityService.getOpportunity(contract.getOpportunityId());
        return toResponse(contract, opp, milestoneRepository.findAllByContractIdOrderByPositionAsc(contract.getId()));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public MilestoneResponse updateMilestoneStatus(UUID contractId, UUID milestoneId, UpdateMilestoneStatusRequest request) {
        TenantPrincipal principal = requirePrincipal();
        ContractEntity contract = contractRepository.findByIdAndTenantId(contractId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CONTRACT_NOT_FOUND", "Contract not found"));
        opportunityService.verifyReadAccess(contract.getOpportunityId());

        ContractMilestoneEntity milestone = milestoneRepository
                .findByIdAndTenantIdAndContractId(milestoneId, principal.tenantId(), contractId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MILESTONE_NOT_FOUND", "Milestone not found"));

        milestone.updateStatus(request.status());
        return new MilestoneResponse(
                milestone.getId(),
                milestone.getTitle(),
                milestone.getAmount(),
                milestone.getDueDate(),
                milestone.getStatus(),
                milestone.getPaidAt(),
                milestone.getPosition()
        );
    }

    private static ContractResponse toResponse(
            ContractEntity c,
            OpportunityResponse opp,
            List<ContractMilestoneEntity> milestones
    ) {
        return new ContractResponse(
                c.getId(),
                c.getOpportunityId(),
                opp != null ? opp.title() : "—",
                opp != null ? opp.accountName() : "—",
                c.getQuotationId(),
                c.getContractNumber(),
                c.getTitle(),
                c.getStatus(),
                c.getCurrency(),
                c.getContractValue(),
                c.getSignedAt(),
                c.getStartDate(),
                c.getEndDate(),
                c.getCreatedAt(),
                milestones.stream()
                        .map(m -> new MilestoneResponse(
                                m.getId(),
                                m.getTitle(),
                                m.getAmount(),
                                m.getDueDate(),
                                m.getStatus(),
                                m.getPaidAt(),
                                m.getPosition()
                        ))
                        .toList()
        );
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }

    @Transactional(readOnly = true)
    public void verifyExistsForTenant(UUID contractId) {
        UUID tenantId = requirePrincipal().tenantId();
        var contract = contractRepository.findByIdAndTenantId(contractId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CONTRACT_NOT_FOUND", "Không tìm thấy Contract"));
        opportunityService.verifyReadAccess(contract.getOpportunityId());
    }
}
