package com.ttncrm.commercial.application;

import com.ttncrm.commercial.domain.EstimationItemEntity;
import com.ttncrm.commercial.domain.QuotationEntity;
import com.ttncrm.commercial.domain.QuotationItemEntity;
import com.ttncrm.commercial.domain.QuotationStatus;
import com.ttncrm.commercial.persistence.QuotationItemRepository;
import com.ttncrm.commercial.persistence.QuotationRepository;
import com.ttncrm.commercial.web.CommercialDtos.CreateQuotationRequest;
import com.ttncrm.commercial.web.CommercialDtos.QuotationItemRequest;
import com.ttncrm.commercial.web.CommercialDtos.QuotationItemResponse;
import com.ttncrm.commercial.web.CommercialDtos.QuotationResponse;
import com.ttncrm.commercial.web.CommercialDtos.TransitionQuotationRequest;
import com.ttncrm.commercial.web.CommercialDtos.UpdateQuotationRequest;
import com.ttncrm.notification.application.EmailOutboxService;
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
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuotationService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final QuotationRepository quotationRepository;
    private final QuotationItemRepository itemRepository;
    private final EstimationService estimationService;
    private final OpportunityService opportunityService;
    private final AuditLogService auditLogService;
    private final EmailOutboxService emailOutboxService;

    public QuotationService(
            QuotationRepository quotationRepository,
            QuotationItemRepository itemRepository,
            EstimationService estimationService,
            OpportunityService opportunityService,
            AuditLogService auditLogService,
            EmailOutboxService emailOutboxService
    ) {
        this.quotationRepository = quotationRepository;
        this.itemRepository = itemRepository;
        this.estimationService = estimationService;
        this.opportunityService = opportunityService;
        this.auditLogService = auditLogService;
        this.emailOutboxService = emailOutboxService;
    }

    @Transactional(readOnly = true)
    public List<QuotationResponse> listByOpportunity(UUID opportunityId) {
        opportunityService.verifyReadAccess(opportunityId);
        return quotationRepository.findAllByOpportunityIdOrderByVersionNumberDesc(opportunityId).stream()
                .map(q -> toResponse(q, itemRepository.findAllByQuotationIdOrderByPositionAsc(q.getId())))
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public QuotationResponse create(UUID opportunityId, CreateQuotationRequest request) {
        TenantPrincipal principal = requirePrincipal();
        opportunityService.verifyReadAccess(opportunityId);

        List<QuotationItemRequest> resolvedItems = request.items();
        if (request.estimationId() != null) {
            List<EstimationItemEntity> estItems = estimationService.findItemsForEstimation(
                    request.estimationId(), opportunityId, principal.tenantId()
            );
            if (resolvedItems == null || resolvedItems.isEmpty()) {
                resolvedItems = estItems.stream()
                        .map(ei -> new QuotationItemRequest(
                                ei.getRoleName() + " (" + ei.getSeniority() + ")",
                                ei.getManDays(),
                                ei.getUnitRate()
                        ))
                        .toList();
            }
        }
        if (resolvedItems == null || resolvedItems.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "QUOTATION_ITEMS_REQUIRED", "At least one quotation item is required");
        }

        int nextVersion = quotationRepository.findAllByOpportunityIdOrderByVersionNumberDesc(opportunityId).stream()
                .mapToInt(QuotationEntity::getVersionNumber)
                .max()
                .orElse(0) + 1;

        BigDecimal discountPct = request.discountPct() != null
                ? request.discountPct().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        UUID quotationId = UUID.randomUUID();
        List<QuotationItemEntity> itemsToSave = buildItems(principal.tenantId(), quotationId, resolvedItems);
        BigDecimal subtotal = sumLineTotals(itemsToSave);
        BigDecimal totalAmount = applyDiscount(subtotal, discountPct);

        QuotationEntity saved = quotationRepository.save(new QuotationEntity(
                quotationId,
                principal.tenantId(),
                opportunityId,
                request.estimationId(),
                nextVersion,
                request.title().trim(),
                request.currency() != null ? request.currency().toUpperCase(Locale.ROOT) : "USD",
                subtotal,
                discountPct,
                totalAmount,
                request.validUntil(),
                trimOrNull(request.notes()),
                principal.userId()
        ));
        List<QuotationItemEntity> savedItems = itemRepository.saveAll(itemsToSave);

        auditLogService.record(
                "QUOTATION_CREATED",
                "QUOTATION",
                saved.getId(),
                Map.of("opportunityId", opportunityId.toString(), "version", String.valueOf(nextVersion))
        );

        return toResponse(saved, savedItems);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public QuotationResponse updateDraft(UUID quotationId, UpdateQuotationRequest request) {
        TenantPrincipal principal = requirePrincipal();
        QuotationEntity quotation = quotationRepository.findByIdAndTenantId(quotationId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QUOTATION_NOT_FOUND", "Quotation not found"));
        opportunityService.verifyReadAccess(quotation.getOpportunityId());

        // BR-COM-02: Only DRAFT quotations can be modified
        if (quotation.getStatus() != QuotationStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, "QUOTATION_LOCKED", "Only DRAFT quotations can be modified");
        }

        itemRepository.deleteAllByQuotationId(quotation.getId());
        List<QuotationItemEntity> itemsToSave = buildItems(principal.tenantId(), quotation.getId(), request.items());
        BigDecimal subtotal = sumLineTotals(itemsToSave);
        BigDecimal discountPct = request.discountPct() != null
                ? request.discountPct().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal totalAmount = applyDiscount(subtotal, discountPct);

        quotation.updateDraft(
                request.title().trim(),
                request.currency() != null ? request.currency().toUpperCase(Locale.ROOT) : quotation.getCurrency(),
                subtotal,
                discountPct,
                totalAmount,
                request.validUntil(),
                trimOrNull(request.notes())
        );
        List<QuotationItemEntity> savedItems = itemRepository.saveAll(itemsToSave);
        return toResponse(quotation, savedItems);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public QuotationResponse transitionStatus(UUID quotationId, TransitionQuotationRequest request) {
        TenantPrincipal principal = requirePrincipal();
        QuotationEntity quotation = quotationRepository.findByIdAndTenantId(quotationId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QUOTATION_NOT_FOUND", "Quotation not found"));
        opportunityService.verifyReadAccess(quotation.getOpportunityId());

        QuotationStatus current = quotation.getStatus();
        QuotationStatus next = request.status();
        if (!isValidTransition(current, next)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_QUOTATION_TRANSITION",
                    "Cannot transition quotation from " + current + " to " + next
            );
        }

        // BR-COM-02: Only ORG_ADMIN or SALES_MANAGER can APPROVE or REJECT
        if ((next == QuotationStatus.APPROVED || next == QuotationStatus.REJECTED)
                && !"ORG_ADMIN".equals(principal.role())
                && !"SALES_MANAGER".equals(principal.role())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "QUOTATION_APPROVAL_FORBIDDEN",
                    "Only ORG_ADMIN or SALES_MANAGER can approve or reject a quotation"
            );
        }

        quotation.transitionTo(next, principal.userId());
        auditLogService.record(
                "QUOTATION_STATUS_CHANGED",
                "QUOTATION",
                quotation.getId(),
                Map.of("fromStatus", current.name(), "toStatus", next.name())
        );

        if (next == QuotationStatus.APPROVED) {
            emailOutboxService.enqueueQuotationApprovedForUser(
                    principal.tenantId(),
                    quotation.getId(),
                    quotation.getCreatedBy(),
                    quotation.getTitle(),
                    quotation.getVersionNumber(),
                    quotation.getTotalAmount(),
                    quotation.getCurrency()
            );
        }

        return toResponse(quotation, itemRepository.findAllByQuotationIdOrderByPositionAsc(quotation.getId()));
    }

    private static boolean isValidTransition(QuotationStatus current, QuotationStatus next) {
        if (current == next) return false;
        return switch (current) {
            case DRAFT -> next == QuotationStatus.SENT;
            case SENT -> Set.of(QuotationStatus.APPROVED, QuotationStatus.REJECTED).contains(next);
            case APPROVED, REJECTED -> false;
        };
    }

    private static List<QuotationItemEntity> buildItems(
            UUID tenantId,
            UUID quotationId,
            List<QuotationItemRequest> requests
    ) {
        List<QuotationItemEntity> items = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            var r = requests.get(i);
            BigDecimal lineTotal = r.quantity().multiply(r.unitPrice()).setScale(2, RoundingMode.HALF_UP);
            items.add(new QuotationItemEntity(
                    UUID.randomUUID(),
                    tenantId,
                    quotationId,
                    r.description().trim(),
                    r.quantity().setScale(2, RoundingMode.HALF_UP),
                    r.unitPrice().setScale(2, RoundingMode.HALF_UP),
                    lineTotal,
                    i
            ));
        }
        return items;
    }

    private static BigDecimal sumLineTotals(List<QuotationItemEntity> items) {
        return items.stream()
                .map(QuotationItemEntity::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal applyDiscount(BigDecimal subtotal, BigDecimal discountPct) {
        BigDecimal factor = BigDecimal.ONE.subtract(discountPct.divide(HUNDRED, 4, RoundingMode.HALF_UP));
        return subtotal.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    private static String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static QuotationResponse toResponse(QuotationEntity q, List<QuotationItemEntity> items) {
        return new QuotationResponse(
                q.getId(),
                q.getOpportunityId(),
                q.getEstimationId(),
                q.getVersionNumber(),
                q.getTitle(),
                q.getStatus(),
                q.getCurrency(),
                q.getSubtotal(),
                q.getDiscountPct(),
                q.getTotalAmount(),
                q.getValidUntil(),
                q.getNotes(),
                q.getCreatedBy(),
                q.getApprovedBy(),
                q.getApprovedAt(),
                q.getCreatedAt(),
                items.stream()
                        .map(i -> new QuotationItemResponse(
                                i.getId(),
                                i.getDescription(),
                                i.getQuantity(),
                                i.getUnitPrice(),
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

    @Transactional(readOnly = true)
    public void verifyExistsForTenant(UUID quotationId) {
        UUID tenantId = requirePrincipal().tenantId();
        var quotation = quotationRepository.findByIdAndTenantId(quotationId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QUOTATION_NOT_FOUND", "Không tìm thấy Quotation"));
        opportunityService.verifyReadAccess(quotation.getOpportunityId());
    }
}
