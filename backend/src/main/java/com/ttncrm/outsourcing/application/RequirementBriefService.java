package com.ttncrm.outsourcing.application;

import com.ttncrm.outsourcing.domain.RequirementBriefEntity;
import com.ttncrm.outsourcing.persistence.RequirementBriefRepository;
import com.ttncrm.outsourcing.web.OutsourcingDtos.RequirementBriefResponse;
import com.ttncrm.outsourcing.web.OutsourcingDtos.UpsertRequirementBriefRequest;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequirementBriefService {

    private final RequirementBriefRepository briefRepository;
    private final OpportunityService opportunityService;
    private final AuditLogService auditLogService;

    public RequirementBriefService(
            RequirementBriefRepository briefRepository,
            OpportunityService opportunityService,
            AuditLogService auditLogService
    ) {
        this.briefRepository = briefRepository;
        this.opportunityService = opportunityService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public Optional<RequirementBriefResponse> getByOpportunity(UUID opportunityId) {
        TenantPrincipal principal = requirePrincipal();
        opportunityService.verifyReadAccess(opportunityId);
        return briefRepository.findByOpportunityIdAndTenantId(opportunityId, principal.tenantId())
                .map(RequirementBriefService::toResponse);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP', 'PRESALES')")
    public RequirementBriefResponse upsert(UUID opportunityId, UpsertRequirementBriefRequest request) {
        TenantPrincipal principal = requirePrincipal();
        opportunityService.verifyReadAccess(opportunityId);

        validateBudgetRange(request.budgetMin(), request.budgetMax());
        String currency = request.currency() != null ? request.currency().toUpperCase(Locale.ROOT) : "USD";

        RequirementBriefEntity entity = briefRepository
                .findByOpportunityIdAndTenantId(opportunityId, principal.tenantId())
                .map(existing -> {
                    existing.update(
                            request.projectType(),
                            trimOrNull(request.summary()),
                            trimOrNull(request.scopeDescription()),
                            trimOrNull(request.proposedTechStack()),
                            trimOrNull(request.targetTimeline()),
                            request.budgetMin(),
                            request.budgetMax(),
                            currency,
                            trimOrNull(request.presalesNotes()),
                            principal.userId()
                    );
                    return existing;
                })
                .orElseGet(() -> new RequirementBriefEntity(
                        UUID.randomUUID(),
                        principal.tenantId(),
                        opportunityId,
                        request.projectType(),
                        trimOrNull(request.summary()),
                        trimOrNull(request.scopeDescription()),
                        trimOrNull(request.proposedTechStack()),
                        trimOrNull(request.targetTimeline()),
                        request.budgetMin(),
                        request.budgetMax(),
                        currency,
                        trimOrNull(request.presalesNotes()),
                        principal.userId()
                ));

        RequirementBriefEntity saved = briefRepository.save(entity);
        auditLogService.record(
                "BRIEF_UPSERTED",
                "REQUIREMENT_BRIEF",
                saved.getId(),
                Map.of("opportunityId", opportunityId.toString(), "projectType", saved.getProjectType().name())
        );
        return toResponse(saved);
    }

    private static void validateBudgetRange(BigDecimal min, BigDecimal max) {
        if (min != null && min.compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_BUDGET_RANGE", "budgetMin must be >= 0");
        }
        if (max != null && max.compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_BUDGET_RANGE", "budgetMax must be >= 0");
        }
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_BUDGET_RANGE",
                    "budgetMin must be less than or equal to budgetMax"
            );
        }
    }

    private static String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static RequirementBriefResponse toResponse(RequirementBriefEntity entity) {
        return new RequirementBriefResponse(
                entity.getId(),
                entity.getOpportunityId(),
                entity.getProjectType(),
                entity.getSummary(),
                entity.getScopeDescription(),
                entity.getProposedTechStack(),
                entity.getTargetTimeline(),
                entity.getBudgetMin(),
                entity.getBudgetMax(),
                entity.getCurrency(),
                entity.getPresalesNotes(),
                entity.getUpdatedBy(),
                entity.getUpdatedAt()
        );
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }

    @Transactional(readOnly = true)
    public void verifyExistsForTenant(UUID briefId) {
        UUID tenantId = requirePrincipal().tenantId();
        var brief = briefRepository.findByIdAndTenantId(briefId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BRIEF_NOT_FOUND", "Không tìm thấy Requirement Brief"));
        opportunityService.verifyReadAccess(brief.getOpportunityId());
    }
}
