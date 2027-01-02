package com.ttncrm.activities.application;

import com.ttncrm.activities.domain.ActivityEntity;
import com.ttncrm.activities.domain.ActivityType;
import com.ttncrm.activities.persistence.ActivityRepository;
import com.ttncrm.activities.web.ActivityDtos.ActivityResponse;
import com.ttncrm.activities.web.ActivityDtos.ScheduleMeetingRequest;
import com.ttncrm.activities.web.ActivityDtos.SendCrmEmailRequest;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.application.LeadService;
import com.ttncrm.notification.application.EmailOutboxService;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import com.ttncrm.tenancy.application.MemberService;
import com.ttncrm.tenancy.persistence.MemberQueryRepository.MemberRow;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
public class CalendarAndEmailService {

    private final ActivityRepository activityRepository;
    private final OpportunityService opportunityService;
    private final LeadService leadService;
    private final AccountService accountService;
    private final EmailOutboxService emailOutboxService;
    private final MemberService memberService;
    private final AuditLogService auditLogService;

    public CalendarAndEmailService(
            ActivityRepository activityRepository,
            OpportunityService opportunityService,
            LeadService leadService,
            AccountService accountService,
            EmailOutboxService emailOutboxService,
            MemberService memberService,
            AuditLogService auditLogService
    ) {
        this.activityRepository = activityRepository;
        this.opportunityService = opportunityService;
        this.leadService = leadService;
        this.accountService = accountService;
        this.emailOutboxService = emailOutboxService;
        this.memberService = memberService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP', 'PRESALES')")
    public ActivityResponse sendCrmEmail(SendCrmEmailRequest request) {
        TenantPrincipal principal = requirePrincipal();
        String normalizedType = normalizeEntityType(request.entityType());
        verifyEntityAccess(normalizedType, request.entityId());

        String recipient = request.recipientEmail().trim();
        String subject = request.subject().trim();
        String body = request.body().trim();
        String description = "To: " + recipient + "\n\n" + body;

        ActivityEntity saved = activityRepository.save(new ActivityEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                normalizedType,
                request.entityId(),
                ActivityType.EMAIL,
                subject,
                description,
                Instant.now(),
                principal.userId()
        ));

        Map<UUID, String> memberNames = loadMemberNames();
        String senderName = memberNames.getOrDefault(principal.userId(), "TTNCRM User");
        emailOutboxService.enqueueOutboundEmail(
                principal.tenantId(),
                saved.getId(),
                recipient,
                subject,
                body,
                senderName
        );

        auditLogService.record(
                "CRM_EMAIL_SENT",
                normalizedType,
                request.entityId(),
                Map.of("activityId", saved.getId().toString(), "recipientEmail", recipient, "subject", subject)
        );

        return toResponse(saved, memberNames);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP', 'PRESALES', 'DELIVERY')")
    public ActivityResponse scheduleMeeting(ScheduleMeetingRequest request) {
        TenantPrincipal principal = requirePrincipal();
        String normalizedType = normalizeEntityType(request.entityType());
        verifyEntityAccess(normalizedType, request.entityId());

        int durationMinutes = request.durationMinutes() != null ? request.durationMinutes() : 60;
        Instant startAt = request.startAt();
        Instant endAt = startAt.plus(durationMinutes, ChronoUnit.MINUTES);
        String subject = request.subject().trim();
        String attendee = request.attendeeEmail() != null && !request.attendeeEmail().isBlank()
                ? request.attendeeEmail().trim()
                : null;

        StringBuilder descBuilder = new StringBuilder();
        descBuilder.append("Thời lượng: ").append(durationMinutes).append(" phút");
        if (attendee != null) {
            descBuilder.append("\nKhách mời: ").append(attendee);
        }
        if (request.description() != null && !request.description().isBlank()) {
            descBuilder.append("\n\n").append(request.description().trim());
        }

        ActivityEntity saved = activityRepository.save(new ActivityEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                normalizedType,
                request.entityId(),
                ActivityType.MEETING,
                subject,
                descBuilder.toString(),
                startAt,
                principal.userId()
        ));

        if (attendee != null) {
            emailOutboxService.enqueueMeetingInvite(
                    principal.tenantId(),
                    saved.getId(),
                    attendee,
                    subject,
                    request.description(),
                    startAt,
                    endAt,
                    "/api/v1/activities/" + saved.getId() + "/calendar.ics"
            );
        }

        auditLogService.record(
                "MEETING_SCHEDULED",
                normalizedType,
                request.entityId(),
                Map.of("activityId", saved.getId().toString(), "subject", subject, "startAt", startAt.toString())
        );

        return toResponse(saved, loadMemberNames());
    }

    @Transactional(readOnly = true)
    public String exportActivityIcs(UUID activityId) {
        TenantPrincipal principal = requirePrincipal();
        ActivityEntity entity = activityRepository.findByIdAndTenantId(activityId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ACTIVITY_NOT_FOUND", "Activity not found"));

        verifyEntityAccess(entity.getEntityType(), entity.getEntityId());

        if (entity.getActivityType() != ActivityType.MEETING) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "NOT_A_MEETING",
                    "Only MEETING activities can be exported as iCalendar (.ics)"
            );
        }

        return ICalendarGenerator.generate(
                entity.getId(),
                entity.getSubject(),
                entity.getDescription(),
                entity.getOccurredAt(),
                entity.getOccurredAt().plus(60, ChronoUnit.MINUTES)
        );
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

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }
}
