package com.ttncrm.activities.application;

import com.ttncrm.activities.domain.ActivityEntity;
import com.ttncrm.activities.persistence.ActivityRepository;
import com.ttncrm.activities.web.ActivityDtos.ActivityResponse;
import com.ttncrm.activities.web.ActivityDtos.CreateActivityRequest;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.application.LeadService;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.application.MemberService;
import com.ttncrm.tenancy.persistence.MemberQueryRepository.MemberRow;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityService {

    private final ActivityRepository activityRepository;
    private final OpportunityService opportunityService;
    private final LeadService leadService;
    private final AccountService accountService;
    private final MemberService memberService;

    public ActivityService(
            ActivityRepository activityRepository,
            OpportunityService opportunityService,
            LeadService leadService,
            AccountService accountService,
            MemberService memberService
    ) {
        this.activityRepository = activityRepository;
        this.opportunityService = opportunityService;
        this.leadService = leadService;
        this.accountService = accountService;
        this.memberService = memberService;
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> listActivities(String entityType, UUID entityId) {
        String normalizedType = normalizeEntityType(entityType);
        verifyEntityAccess(normalizedType, entityId);
        Map<UUID, String> memberNames = loadMemberNames();

        return activityRepository
                .findAllByEntityTypeAndEntityIdOrderByOccurredAtDesc(normalizedType, entityId)
                .stream()
                .map(a -> toResponse(a, memberNames))
                .toList();
    }

    @Transactional
    public ActivityResponse createActivity(CreateActivityRequest request) {
        var principal = TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
        String normalizedType = normalizeEntityType(request.entityType());
        verifyEntityAccess(normalizedType, request.entityId());

        ActivityEntity saved = activityRepository.save(new ActivityEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                normalizedType,
                request.entityId(),
                request.activityType(),
                request.subject().trim(),
                request.description() != null && !request.description().isBlank()
                        ? request.description().trim()
                        : null,
                request.occurredAt(),
                principal.userId()
        ));

        return toResponse(saved, loadMemberNames());
    }

    private void verifyEntityAccess(String entityType, UUID entityId) {
        switch (entityType) {
            case "OPPORTUNITY" -> opportunityService.verifyReadAccess(entityId);
            case "LEAD" -> leadService.getLead(entityId);
            case "ACCOUNT" -> accountService.getAccountDetail(entityId);
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ENTITY_TYPE", "Unsupported entityType");
        }
    }

    private static String normalizeEntityType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ENTITY_TYPE", "entityType is required");
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (!List.of("OPPORTUNITY", "LEAD", "ACCOUNT").contains(upper)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ENTITY_TYPE", "Unsupported entityType");
        }
        return upper;
    }

    private Map<UUID, String> loadMemberNames() {
        return memberService.listMembers().stream()
                .collect(Collectors.toMap(MemberRow::userId, MemberRow::fullName, (a, b) -> a));
    }

    private static ActivityResponse toResponse(ActivityEntity entity, Map<UUID, String> memberNames) {
        return new ActivityResponse(
                entity.getId(),
                entity.getEntityType(),
                entity.getEntityId(),
                entity.getActivityType(),
                entity.getSubject(),
                entity.getDescription(),
                entity.getOccurredAt(),
                entity.getCreatedBy(),
                memberNames.getOrDefault(entity.getCreatedBy(), "—"),
                entity.getCreatedAt()
        );
    }
}
