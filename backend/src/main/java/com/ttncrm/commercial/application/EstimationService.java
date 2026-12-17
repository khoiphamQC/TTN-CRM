package com.ttncrm.commercial.application;

import com.ttncrm.commercial.domain.EstimationItemEntity;
import com.ttncrm.commercial.domain.ResourceEstimationEntity;
import com.ttncrm.commercial.persistence.EstimationItemRepository;
import com.ttncrm.commercial.persistence.ResourceEstimationRepository;
import com.ttncrm.commercial.web.CommercialDtos.CreateEstimationRequest;
import com.ttncrm.commercial.web.CommercialDtos.EstimationItemResponse;
import com.ttncrm.commercial.web.CommercialDtos.EstimationResponse;
import com.ttncrm.sales.application.OpportunityService;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EstimationService {

    private final ResourceEstimationRepository estimationRepository;
    private final EstimationItemRepository itemRepository;
    private final OpportunityService opportunityService;
    private final AuditLogService auditLogService;

    public EstimationService(
            ResourceEstimationRepository estimationRepository,
            EstimationItemRepository itemRepository,
            OpportunityService opportunityService,
            AuditLogService auditLogService
    ) {
        this.estimationRepository = estimationRepository;
        this.itemRepository = itemRepository;
        this.opportunityService = opportunityService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<EstimationResponse> listByOpportunity(UUID opportunityId) {
        opportunityService.verifyReadAccess(opportunityId);
        return estimationRepository.findAllByOpportunityIdOrderByCreatedAtDesc(opportunityId).stream()
                .map(est -> toResponse(est, itemRepository.findAllByEstimationIdOrderByPositionAsc(est.getId())))
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP', 'PRESALES')")
    public EstimationResponse create(UUID opportunityId, CreateEstimationRequest request) {
        TenantPrincipal principal = requirePrincipal();
        opportunityService.verifyReadAccess(opportunityId);

        BigDecimal totalManDays = BigDecimal.ZERO;
        BigDecimal totalCost = BigDecimal.ZERO;
        UUID estId = UUID.randomUUID();

        List<EstimationItemEntity> itemsToSave = new ArrayList<>();
        for (int i = 0; i < request.items().size(); i++) {
            var reqItem = request.items().get(i);
            BigDecimal lineTotal = reqItem.manDays().multiply(reqItem.unitRate()).setScale(2, RoundingMode.HALF_UP);
            totalManDays = totalManDays.add(reqItem.manDays());
            totalCost = totalCost.add(lineTotal);
            itemsToSave.add(new EstimationItemEntity(
                    UUID.randomUUID(),
                    principal.tenantId(),
                    estId,
                    reqItem.roleName().trim(),
                    reqItem.seniority() != null && !reqItem.seniority().isBlank()
                            ? reqItem.seniority().trim().toUpperCase(Locale.ROOT)
                            : "SENIOR",
                    reqItem.manDays().setScale(2, RoundingMode.HALF_UP),
                    reqItem.unitRate().setScale(2, RoundingMode.HALF_UP),
                    lineTotal,
                    i
            ));
        }

        ResourceEstimationEntity saved = estimationRepository.save(new ResourceEstimationEntity(
                estId,
                principal.tenantId(),
                opportunityId,
                request.title().trim(),
                request.currency() != null ? request.currency().toUpperCase(Locale.ROOT) : "USD",
                totalManDays.setScale(2, RoundingMode.HALF_UP),
                totalCost.setScale(2, RoundingMode.HALF_UP),
                request.notes() != null && !request.notes().isBlank() ? request.notes().trim() : null,
                principal.userId()
        ));
        List<EstimationItemEntity> savedItems = itemRepository.saveAll(itemsToSave);

        auditLogService.record(
                "ESTIMATION_CREATED",
                "RESOURCE_ESTIMATION",
                saved.getId(),
                Map.of("opportunityId", opportunityId.toString(), "totalCost", saved.getTotalCost().toString())
        );

        return toResponse(saved, savedItems);
    }

    @Transactional(readOnly = true)
    public List<EstimationItemEntity> findItemsForEstimation(UUID estimationId, UUID opportunityId, UUID tenantId) {
        ResourceEstimationEntity est = estimationRepository.findByIdAndTenantId(estimationId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ESTIMATION_NOT_FOUND", "Estimation not found"));
        if (!est.getOpportunityId().equals(opportunityId)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "ESTIMATION_OPPORTUNITY_MISMATCH",
                    "Estimation does not belong to the selected opportunity"
            );
        }
        return itemRepository.findAllByEstimationIdOrderByPositionAsc(estimationId);
    }

    private static EstimationResponse toResponse(ResourceEstimationEntity est, List<EstimationItemEntity> items) {
        return new EstimationResponse(
                est.getId(),
                est.getOpportunityId(),
                est.getTitle(),
                est.getCurrency(),
                est.getTotalManDays(),
                est.getTotalCost(),
                est.getNotes(),
                est.getCreatedBy(),
                est.getCreatedAt(),
                items.stream()
                        .map(i -> new EstimationItemResponse(
                                i.getId(),
                                i.getRoleName(),
                                i.getSeniority(),
                                i.getManDays(),
                                i.getUnitRate(),
                                i.getLineTotal(),
                                i.getPosition()
                        ))
                        .toList()
        );
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }
}
