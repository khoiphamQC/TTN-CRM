package com.ttncrm.outsourcing.application;

import com.ttncrm.notification.application.NotificationService;
import com.ttncrm.outsourcing.domain.DeliveryHandoverEntity;
import com.ttncrm.outsourcing.domain.HandoverChecklistItemEntity;
import com.ttncrm.outsourcing.domain.HandoverStatus;
import com.ttncrm.outsourcing.domain.RequirementBriefEntity;
import com.ttncrm.outsourcing.persistence.DeliveryHandoverRepository;
import com.ttncrm.outsourcing.persistence.HandoverChecklistItemRepository;
import com.ttncrm.outsourcing.persistence.RequirementBriefRepository;
import com.ttncrm.outsourcing.web.OutsourcingDtos.ChecklistItemResponse;
import com.ttncrm.outsourcing.web.OutsourcingDtos.CreateHandoverRequest;
import com.ttncrm.outsourcing.web.OutsourcingDtos.HandoverResponse;
import com.ttncrm.outsourcing.web.OutsourcingDtos.TransitionHandoverRequest;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.OpportunityResponse;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import com.ttncrm.tenancy.application.MemberService;
import com.ttncrm.tenancy.persistence.MemberQueryRepository.MemberRow;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryHandoverService {

    private static final List<String> DEFAULT_CHECKLIST = List.of(
            "Tài liệu Requirement Brief & Scope đã thống nhất",
            "Tài khoản môi trường & quyền truy cập Source Repo",
            "Lịch họp Kick-off bàn giao với khách hàng"
    );

    private final DeliveryHandoverRepository handoverRepository;
    private final HandoverChecklistItemRepository checklistRepository;
    private final RequirementBriefRepository briefRepository;
    private final OpportunityService opportunityService;
    private final MemberService memberService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public DeliveryHandoverService(
            DeliveryHandoverRepository handoverRepository,
            HandoverChecklistItemRepository checklistRepository,
            RequirementBriefRepository briefRepository,
            OpportunityService opportunityService,
            MemberService memberService,
            NotificationService notificationService,
            AuditLogService auditLogService
    ) {
        this.handoverRepository = handoverRepository;
        this.checklistRepository = checklistRepository;
        this.briefRepository = briefRepository;
        this.opportunityService = opportunityService;
        this.memberService = memberService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<HandoverResponse> listHandovers() {
        TenantPrincipal principal = requirePrincipal();
        Map<UUID, OpportunityResponse> oppMap = opportunityService.listOpportunities(null, null).stream()
                .collect(Collectors.toMap(OpportunityResponse::id, o -> o, (a, b) -> a));
        Map<UUID, String> memberNames = loadMemberNames();

        List<DeliveryHandoverEntity> raw = "DELIVERY".equals(principal.role())
                ? handoverRepository.findAllByDeliveryManagerIdOrderByCreatedAtDesc(principal.userId())
                : handoverRepository.findAllByOrderByCreatedAtDesc().stream()
                        .filter(h -> "ORG_ADMIN".equals(principal.role())
                                || "SALES_MANAGER".equals(principal.role())
                                || oppMap.containsKey(h.getOpportunityId()))
                        .toList();

        return raw.stream()
                .map(h -> toResponse(
                        h,
                        oppMap.get(h.getOpportunityId()),
                        memberNames,
                        checklistRepository.findAllByHandoverIdOrderByPositionAsc(h.getId())
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public HandoverResponse getHandover(UUID handoverId) {
        TenantPrincipal principal = requirePrincipal();
        DeliveryHandoverEntity handover = findInScope(handoverId, principal);
        OpportunityResponse opp = opportunityService.getOpportunity(handover.getOpportunityId());
        return toResponse(
                handover,
                opp,
                loadMemberNames(),
                checklistRepository.findAllByHandoverIdOrderByPositionAsc(handover.getId())
        );
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public HandoverResponse createHandover(CreateHandoverRequest request) {
        TenantPrincipal principal = requirePrincipal();
        OpportunityResponse opp = opportunityService.getOpportunity(request.opportunityId());

        // BR-OUT-02: Opportunity must be CLOSED_WON
        if (!opp.closedWon()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "OPPORTUNITY_NOT_WON",
                    "Opportunity must be CLOSED_WON before creating a Delivery Handover"
            );
        }

        // BR-OUT-02: Requirement Brief must exist with non-blank summary
        RequirementBriefEntity brief = briefRepository
                .findByOpportunityIdAndTenantId(opp.id(), principal.tenantId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.CONFLICT,
                        "BRIEF_SUMMARY_REQUIRED",
                        "Requirement Brief with summary is required before creating a Delivery Handover"
                ));
        if (brief.getSummary() == null || brief.getSummary().isBlank()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "BRIEF_SUMMARY_REQUIRED",
                    "Requirement Brief summary is required before creating a Delivery Handover"
            );
        }

        if (handoverRepository.findByOpportunityIdAndTenantId(opp.id(), principal.tenantId()).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "HANDOVER_ALREADY_EXISTS",
                    "A Delivery Handover already exists for this opportunity"
            );
        }

        UUID deliveryManagerId = request.deliveryManagerId();
        if (deliveryManagerId != null) {
            boolean validDm = memberService.listMembers().stream()
                    .anyMatch(m -> m.userId().equals(deliveryManagerId)
                            && "ACTIVE".equals(m.status())
                            && "DELIVERY".equals(m.role()));
            if (!validDm) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_DELIVERY_MANAGER",
                        "Assignee must be an active DELIVERY member in this organization"
                );
            }
        }

        DeliveryHandoverEntity saved = handoverRepository.save(new DeliveryHandoverEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                opp.id(),
                brief.getId(),
                deliveryManagerId,
                principal.userId(),
                trimOrNull(request.projectSummary()) != null ? trimOrNull(request.projectSummary()) : brief.getSummary(),
                trimOrNull(request.keyCommitments()),
                trimOrNull(request.risksAndNotes())
        ));

        List<String> titles = (request.checklistTitles() != null && !request.checklistTitles().isEmpty())
                ? request.checklistTitles().stream().filter(t -> t != null && !t.isBlank()).map(String::trim).toList()
                : DEFAULT_CHECKLIST;

        List<HandoverChecklistItemEntity> items = new ArrayList<>();
        for (int i = 0; i < titles.size(); i++) {
            items.add(checklistRepository.save(new HandoverChecklistItemEntity(
                    UUID.randomUUID(),
                    principal.tenantId(),
                    saved.getId(),
                    titles.get(i),
                    i
            )));
        }

        auditLogService.record(
                "HANDOVER_CREATED",
                "DELIVERY_HANDOVER",
                saved.getId(),
                Map.of("opportunityId", opp.id().toString())
        );

        if (deliveryManagerId != null) {
            notificationService.notify(
                    deliveryManagerId,
                    "HANDOVER_ASSIGNED",
                    "Bạn có Delivery Handover mới cần tiếp nhận",
                    "Opportunity: " + opp.title(),
                    "DELIVERY_HANDOVER",
                    saved.getId()
            );
        }

        return toResponse(saved, opp, loadMemberNames(), items);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'DELIVERY')")
    public HandoverResponse transitionStatus(UUID handoverId, TransitionHandoverRequest request) {
        TenantPrincipal principal = requirePrincipal();
        DeliveryHandoverEntity handover = findInScope(handoverId, principal);

        HandoverStatus current = handover.getStatus();
        HandoverStatus next = request.status();

        if (!isValidTransition(current, next)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_HANDOVER_TRANSITION",
                    "Cannot transition handover from " + current + " to " + next
            );
        }

        // BR-OUT-03: REJECTED requires risks_and_notes
        String notes = trimOrNull(request.risksAndNotes());
        if (next == HandoverStatus.REJECTED && notes == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "RISKS_NOTES_REQUIRED",
                    "risks_and_notes is required when rejecting a Delivery Handover"
            );
        }

        handover.transitionTo(next, notes);
        auditLogService.record(
                "HANDOVER_STATUS_CHANGED",
                "DELIVERY_HANDOVER",
                handover.getId(),
                Map.of("fromStatus", current.name(), "toStatus", next.name())
        );

        OpportunityResponse opp = opportunityService.getOpportunity(handover.getOpportunityId());
        if (next == HandoverStatus.ACCEPTED || next == HandoverStatus.REJECTED) {
            String title = next == HandoverStatus.ACCEPTED
                    ? "Delivery Handover đã được tiếp nhận (ACCEPTED)"
                    : "Delivery Handover bị từ chối (REJECTED)";
            notificationService.notify(
                    handover.getHandedOverBy(),
                    "HANDOVER_" + next.name(),
                    title,
                    "Opportunity: " + opp.title(),
                    "DELIVERY_HANDOVER",
                    handover.getId()
            );
            if (next == HandoverStatus.ACCEPTED) {
                memberService.listMembers().stream()
                        .filter(m -> "ACTIVE".equals(m.status())
                                && "SALES_MANAGER".equals(m.role())
                                && !m.userId().equals(handover.getHandedOverBy()))
                        .forEach(mgr -> notificationService.notify(
                                mgr.userId(),
                                "HANDOVER_ACCEPTED",
                                title,
                                "Opportunity: " + opp.title(),
                                "DELIVERY_HANDOVER",
                                handover.getId()
                        ));
            }
        }

        return toResponse(
                handover,
                opp,
                loadMemberNames(),
                checklistRepository.findAllByHandoverIdOrderByPositionAsc(handover.getId())
        );
    }

    @Transactional
    public ChecklistItemResponse toggleChecklistItem(UUID handoverId, UUID itemId, boolean completed) {
        TenantPrincipal principal = requirePrincipal();
        findInScope(handoverId, principal);
        HandoverChecklistItemEntity item = checklistRepository
                .findByIdAndTenantIdAndHandoverId(itemId, principal.tenantId(), handoverId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CHECKLIST_ITEM_NOT_FOUND", "Checklist item not found"));
        item.setCompleted(completed, principal.userId());
        return new ChecklistItemResponse(
                item.getId(),
                item.getTitle(),
                item.isCompleted(),
                item.getCompletedBy(),
                item.getCompletedAt(),
                item.getPosition()
        );
    }

    private DeliveryHandoverEntity findInScope(UUID handoverId, TenantPrincipal principal) {
        DeliveryHandoverEntity handover = handoverRepository
                .findByIdAndTenantId(handoverId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "HANDOVER_NOT_FOUND", "Delivery handover not found"));

        if ("DELIVERY".equals(principal.role())) {
            if (!principal.userId().equals(handover.getDeliveryManagerId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You do not have access to this handover");
            }
            return handover;
        }
        if (!"ORG_ADMIN".equals(principal.role()) && !"SALES_MANAGER".equals(principal.role())) {
            opportunityService.verifyReadAccess(handover.getOpportunityId());
        }
        return handover;
    }

    private static boolean isValidTransition(HandoverStatus current, HandoverStatus next) {
        if (current == next) return false;
        return switch (current) {
            case PENDING -> Set.of(HandoverStatus.IN_REVIEW, HandoverStatus.ACCEPTED, HandoverStatus.REJECTED).contains(next);
            case IN_REVIEW -> Set.of(HandoverStatus.ACCEPTED, HandoverStatus.REJECTED).contains(next);
            case REJECTED -> next == HandoverStatus.IN_REVIEW;
            case ACCEPTED -> false;
        };
    }

    private Map<UUID, String> loadMemberNames() {
        return memberService.listMembers().stream()
                .collect(Collectors.toMap(MemberRow::userId, MemberRow::fullName, (a, b) -> a));
    }

    private static String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static HandoverResponse toResponse(
            DeliveryHandoverEntity entity,
            OpportunityResponse opp,
            Map<UUID, String> memberNames,
            List<HandoverChecklistItemEntity> items
    ) {
        return new HandoverResponse(
                entity.getId(),
                entity.getOpportunityId(),
                opp != null ? opp.title() : "—",
                opp != null ? opp.accountName() : "—",
                entity.getRequirementBriefId(),
                entity.getDeliveryManagerId(),
                entity.getDeliveryManagerId() != null ? memberNames.getOrDefault(entity.getDeliveryManagerId(), "—") : null,
                entity.getHandedOverBy(),
                memberNames.getOrDefault(entity.getHandedOverBy(), "—"),
                entity.getStatus(),
                entity.getProjectSummary(),
                entity.getKeyCommitments(),
                entity.getRisksAndNotes(),
                entity.getAcceptedAt(),
                entity.getCreatedAt(),
                items.stream()
                        .map(i -> new ChecklistItemResponse(
                                i.getId(),
                                i.getTitle(),
                                i.isCompleted(),
                                i.getCompletedBy(),
                                i.getCompletedAt(),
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
