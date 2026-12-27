package com.ttncrm.sales.application;

import com.ttncrm.crm.application.AccountService;
import com.ttncrm.notification.application.NotificationService;
import com.ttncrm.sales.domain.OpportunityEntity;
import com.ttncrm.sales.domain.PipelineStageEntity;
import com.ttncrm.sales.persistence.OpportunityRepository;
import com.ttncrm.sales.persistence.PipelineStageRepository;
import com.ttncrm.sales.web.SalesDtos.AssignPresalesRequest;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.OpportunityResponse;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.sales.web.SalesDtos.UpdateOpportunityRequest;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.events.CrmDomainEvent;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import com.ttncrm.tenancy.application.MemberService;
import com.ttncrm.tenancy.persistence.MemberQueryRepository.MemberRow;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OpportunityService {

    private final OpportunityRepository opportunityRepository;
    private final PipelineStageRepository stageRepository;
    private final AccountService accountService;
    private final MemberService memberService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    public OpportunityService(
            OpportunityRepository opportunityRepository,
            PipelineStageRepository stageRepository,
            AccountService accountService,
            MemberService memberService,
            NotificationService notificationService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.opportunityRepository = opportunityRepository;
        this.stageRepository = stageRepository;
        this.accountService = accountService;
        this.memberService = memberService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<PipelineStageResponse> listStages() {
        return stageRepository.findAllByOrderByPositionAsc().stream()
                .map(s -> new PipelineStageResponse(
                        s.getId(),
                        s.getName(),
                        s.getCode(),
                        s.getPosition(),
                        s.getProbability(),
                        s.isClosedWon(),
                        s.isClosedLost()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OpportunityResponse> listOpportunities(UUID stageId, String search) {
        TenantPrincipal principal = requirePrincipal();
        Map<UUID, PipelineStageEntity> stageMap = loadStageMap();
        Map<UUID, String> accountNames = accountService.getAccountNamesMap();
        Map<UUID, String> memberNames = loadMemberNamesMap();

        String q = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";
        return opportunityRepository.findAllByDeletedAtIsNullOrderByCreatedAtDesc().stream()
                .filter(opp -> isReadableBy(opp, stageMap.get(opp.getStageId()), principal))
                .filter(opp -> stageId == null || opp.getStageId().equals(stageId))
                .filter(opp -> q.isEmpty() || matchesSearch(opp, accountNames.get(opp.getAccountId()), q))
                .map(opp -> toResponse(opp, stageMap.get(opp.getStageId()), accountNames, memberNames))
                .toList();
    }

    @Transactional(readOnly = true)
    public OpportunityResponse getOpportunity(UUID opportunityId) {
        TenantPrincipal principal = requirePrincipal();
        OpportunityEntity opp = findInScope(opportunityId, principal);
        Map<UUID, PipelineStageEntity> stageMap = loadStageMap();
        return toResponse(opp, stageMap.get(opp.getStageId()), accountService.getAccountNamesMap(), loadMemberNamesMap());
    }

    @Transactional(readOnly = true)
    public void verifyReadAccess(UUID opportunityId) {
        findInScope(opportunityId, requirePrincipal());
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public OpportunityResponse createOpportunity(CreateOpportunityRequest request) {
        TenantPrincipal principal = requirePrincipal();
        if (!accountService.existsActiveAccount(request.accountId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account not found");
        }
        if (request.primaryContactId() != null
                && !accountService.existsActiveContactForAccount(request.primaryContactId(), request.accountId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CONTACT", "Contact does not belong to the selected account");
        }

        List<PipelineStageEntity> stages = stageRepository.findAllByOrderByPositionAsc();
        if (stages.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "PIPELINE_NOT_SEEDED", "Pipeline stages are not configured");
        }
        PipelineStageEntity targetStage = request.stageId() != null
                ? stageRepository.findByIdAndTenantId(request.stageId(), principal.tenantId())
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "STAGE_NOT_FOUND", "Pipeline stage not found"))
                : stages.getFirst();
        if (targetStage.isClosedWon() || targetStage.isClosedLost()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_INITIAL_STAGE",
                    "New opportunity cannot start in a closed stage"
            );
        }

        UUID ownerId = principal.userId();
        if (("ORG_ADMIN".equals(principal.role()) || "SALES_MANAGER".equals(principal.role()))
                && request.ownerId() != null) {
            boolean validOwner = memberService.listMembers().stream()
                    .anyMatch(m -> m.userId().equals(request.ownerId()) && "ACTIVE".equals(m.status()));
            if (!validOwner) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_OWNER", "Owner must be an active member in this organization");
            }
            ownerId = request.ownerId();
        }

        OpportunityEntity saved = opportunityRepository.save(new OpportunityEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                request.accountId(),
                request.primaryContactId(),
                targetStage.getId(),
                request.title().trim(),
                request.estimatedValue(),
                request.currency() != null ? request.currency().toUpperCase(Locale.ROOT) : "USD",
                ownerId
        ));
        if (request.expectedCloseDate() != null) {
            saved.updateDetails(null, null, null, request.expectedCloseDate());
        }

        auditLogService.record(
                "OPP_CREATED",
                "OPPORTUNITY",
                saved.getId(),
                Map.of("title", saved.getTitle(), "stageCode", targetStage.getCode())
        );

        return toResponse(saved, targetStage, accountService.getAccountNamesMap(), loadMemberNamesMap());
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public OpportunityResponse updateOpportunity(UUID opportunityId, UpdateOpportunityRequest request) {
        TenantPrincipal principal = requirePrincipal();
        OpportunityEntity opp = findInScope(opportunityId, principal);

        opp.updateDetails(
                request.title() != null ? request.title().trim() : null,
                request.estimatedValue(),
                request.currency() != null ? request.currency().toUpperCase(Locale.ROOT) : null,
                request.expectedCloseDate()
        );

        Map<UUID, PipelineStageEntity> stageMap = loadStageMap();
        return toResponse(opp, stageMap.get(opp.getStageId()), accountService.getAccountNamesMap(), loadMemberNamesMap());
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
    public OpportunityResponse changeStage(UUID opportunityId, ChangeStageRequest request) {
        TenantPrincipal principal = requirePrincipal();
        OpportunityEntity opp = findInScope(opportunityId, principal);

        Map<UUID, PipelineStageEntity> stageMap = loadStageMap();
        PipelineStageEntity currentStage = stageMap.get(opp.getStageId());
        PipelineStageEntity targetStage = stageMap.get(request.stageId());
        if (targetStage == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "STAGE_NOT_FOUND", "Pipeline stage not found");
        }

        boolean currentlyClosed = currentStage != null && (currentStage.isClosedWon() || currentStage.isClosedLost());
        boolean movingStage = !opp.getStageId().equals(targetStage.getId());

        // BR-OPP-03: Only SALES_MANAGER or ORG_ADMIN can reopen a closed deal
        if (currentlyClosed && movingStage
                && !"ORG_ADMIN".equals(principal.role())
                && !"SALES_MANAGER".equals(principal.role())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "REOPEN_FORBIDDEN",
                    "Only SALES_MANAGER or ORG_ADMIN can reopen a closed opportunity"
            );
        }

        // BR-OPP-02: Moving to CLOSED_LOST requires lost_reason
        String normalizedReason = request.lostReason() != null && !request.lostReason().isBlank()
                ? request.lostReason().trim()
                : null;
        if (targetStage.isClosedLost() && normalizedReason == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "LOST_REASON_REQUIRED",
                    "lost_reason is required when closing an opportunity as lost"
            );
        }

        if (!movingStage) {
            return toResponse(opp, targetStage, accountService.getAccountNamesMap(), loadMemberNamesMap());
        }

        String previousCode = currentStage != null ? currentStage.getCode() : "UNKNOWN";
        opp.changeStage(targetStage.getId(), targetStage.isClosedWon(), targetStage.isClosedLost(), normalizedReason);

        boolean reopened = currentlyClosed && !targetStage.isClosedWon() && !targetStage.isClosedLost();
        auditLogService.record(
                reopened ? "OPP_REOPENED" : "OPP_STAGE_CHANGED",
                "OPPORTUNITY",
                opp.getId(),
                Map.of("fromStage", previousCode, "toStage", targetStage.getCode())
        );

        if (targetStage.isClosedWon() || targetStage.isClosedLost()) {
            opportunityRepository.saveAndFlush(opp);
            Map<String, Object> eventPayload = new LinkedHashMap<>();
            eventPayload.put("opportunityId", opp.getId().toString());
            eventPayload.put("title", opp.getTitle());
            eventPayload.put("estimatedValue", opp.getEstimatedValue());
            eventPayload.put("currency", opp.getCurrency());
            eventPayload.put("stageCode", targetStage.getCode());
            eventPayload.put("lostReason", opp.getLostReason());
            String eventType = targetStage.isClosedWon() ? "OPPORTUNITY_WON" : "OPPORTUNITY_LOST";
            eventPublisher.publishEvent(new CrmDomainEvent(
                    principal.tenantId(),
                    principal.userId(),
                    eventType,
                    "OPPORTUNITY",
                    opp.getId(),
                    opp.getTitle(),
                    opp.getOwnerId(),
                    eventPayload
            ));
        }

        return toResponse(opp, targetStage, accountService.getAccountNamesMap(), loadMemberNamesMap());
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public OpportunityResponse assignPresales(UUID opportunityId, AssignPresalesRequest request) {
        TenantPrincipal principal = requirePrincipal();
        OpportunityEntity opp = findInScope(opportunityId, principal);

        UUID presalesId = request.presalesId();
        if (presalesId != null) {
            boolean validPresales = memberService.listMembers().stream()
                    .anyMatch(m -> m.userId().equals(presalesId)
                            && "ACTIVE".equals(m.status())
                            && "PRESALES".equals(m.role()));
            if (!validPresales) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_PRESALES_USER",
                        "Assignee must be an active PRESALES member in this organization"
                );
            }
        }

        opp.assignPresales(presalesId);
        auditLogService.record(
                "OPP_PRESALES_ASSIGNED",
                "OPPORTUNITY",
                opp.getId(),
                Map.of("presalesId", presalesId != null ? presalesId.toString() : "UNASSIGNED")
        );

        if (presalesId != null) {
            notificationService.notify(
                    presalesId,
                    "OPP_PRESALES_ASSIGNED",
                    "Bạn được phân công Presales cho Opportunity",
                    "Opportunity: " + opp.getTitle(),
                    "OPPORTUNITY",
                    opp.getId()
            );
        }

        Map<UUID, PipelineStageEntity> stageMap = loadStageMap();
        return toResponse(opp, stageMap.get(opp.getStageId()), accountService.getAccountNamesMap(), loadMemberNamesMap());
    }

    private OpportunityEntity findInScope(UUID opportunityId, TenantPrincipal principal) {
        OpportunityEntity opp = opportunityRepository
                .findByIdAndTenantIdAndDeletedAtIsNull(opportunityId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "OPPORTUNITY_NOT_FOUND", "Opportunity not found"));

        Map<UUID, PipelineStageEntity> stageMap = loadStageMap();
        if (!isReadableBy(opp, stageMap.get(opp.getStageId()), principal)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "You do not have access to this opportunity");
        }
        return opp;
    }

    private boolean isReadableBy(OpportunityEntity opp, PipelineStageEntity stage, TenantPrincipal principal) {
        return switch (principal.role()) {
            case "ORG_ADMIN", "SALES_MANAGER" -> true;
            case "SALES_REP" -> principal.userId().equals(opp.getOwnerId());
            case "PRESALES" -> principal.userId().equals(opp.getPresalesId());
            case "DELIVERY" -> stage != null && stage.isClosedWon();
            default -> false;
        };
    }

    private Map<UUID, PipelineStageEntity> loadStageMap() {
        return stageRepository.findAllByOrderByPositionAsc().stream()
                .collect(Collectors.toMap(PipelineStageEntity::getId, s -> s));
    }

    private Map<UUID, String> loadMemberNamesMap() {
        return memberService.listMembers().stream()
                .collect(Collectors.toMap(MemberRow::userId, MemberRow::fullName, (a, b) -> a));
    }

    private static boolean matchesSearch(OpportunityEntity opp, String accountName, String q) {
        return opp.getTitle().toLowerCase(Locale.ROOT).contains(q)
                || (accountName != null && accountName.toLowerCase(Locale.ROOT).contains(q));
    }

    private static OpportunityResponse toResponse(
            OpportunityEntity opp,
            PipelineStageEntity stage,
            Map<UUID, String> accountNames,
            Map<UUID, String> memberNames
    ) {
        return new OpportunityResponse(
                opp.getId(),
                opp.getAccountId(),
                accountNames.getOrDefault(opp.getAccountId(), "—"),
                opp.getPrimaryContactId(),
                opp.getStageId(),
                stage != null ? stage.getCode() : "UNKNOWN",
                stage != null ? stage.getName() : "Unknown",
                stage != null && stage.isClosedWon(),
                stage != null && stage.isClosedLost(),
                opp.getTitle(),
                opp.getEstimatedValue(),
                opp.getCurrency(),
                opp.getExpectedCloseDate(),
                opp.getOwnerId(),
                memberNames.getOrDefault(opp.getOwnerId(), "—"),
                opp.getPresalesId(),
                opp.getPresalesId() != null ? memberNames.getOrDefault(opp.getPresalesId(), "—") : null,
                opp.getLostReason(),
                opp.getClosedAt(),
                opp.getCreatedAt(),
                opp.getUpdatedAt()
        );
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }
}
