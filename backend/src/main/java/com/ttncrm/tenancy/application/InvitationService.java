package com.ttncrm.tenancy.application;

import com.ttncrm.notification.application.EmailOutboxService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.security.TokenUtil;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.domain.Role;
import com.ttncrm.tenancy.domain.TenantInvitationEntity;
import com.ttncrm.tenancy.persistence.InvitationLookupRepository;
import com.ttncrm.tenancy.persistence.InvitationLookupRepository.ResolvedInvitation;
import com.ttncrm.tenancy.persistence.MemberQueryRepository;
import com.ttncrm.tenancy.persistence.TenantInvitationRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitationService {

    private static final Duration INVITE_TTL = Duration.ofDays(7);

    public record CreatedInvitation(UUID id, String email, Role role, Instant expiresAt, String rawToken) {}

    public record PendingInvitationSummary(UUID id, String email, Role role, Instant expiresAt, Instant createdAt) {}

    private final TenantInvitationRepository invitationRepository;
    private final InvitationLookupRepository lookupRepository;
    private final MemberQueryRepository memberQueryRepository;
    private final EmailOutboxService emailOutboxService;

    public InvitationService(
            TenantInvitationRepository invitationRepository,
            InvitationLookupRepository lookupRepository,
            MemberQueryRepository memberQueryRepository,
            EmailOutboxService emailOutboxService
    ) {
        this.invitationRepository = invitationRepository;
        this.lookupRepository = lookupRepository;
        this.memberQueryRepository = memberQueryRepository;
        this.emailOutboxService = emailOutboxService;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public List<PendingInvitationSummary> listPendingInvitations() {
        UUID tenantId = TenantContext.requireTenantId();
        return invitationRepository.findAllByTenantIdAndAcceptedAtIsNullOrderByCreatedAtDesc(tenantId).stream()
                .map(inv -> new PendingInvitationSummary(
                        inv.getId(),
                        inv.getEmail(),
                        inv.getRole(),
                        inv.getExpiresAt(),
                        inv.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public CreatedInvitation createInvitation(String rawEmail, Role role) {
        var principal = TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));

        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        // BR-TEN-03: Reject if already an active member in this organization
        if (memberQueryRepository.existsActiveMemberByEmail(principal.tenantId(), normalizedEmail)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "MEMBER_ALREADY_EXISTS",
                    "User is already an active member of this organization"
            );
        }

        String rawToken = TokenUtil.generateOpaqueToken();
        Instant expiresAt = Instant.now().plus(INVITE_TTL);
        var entity = invitationRepository.save(new TenantInvitationEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                normalizedEmail,
                role,
                TokenUtil.sha256Hex(rawToken),
                principal.userId(),
                expiresAt
        ));

        emailOutboxService.enqueueInvitation(
                principal.tenantId(), entity.getId(), entity.getEmail(), entity.getRole().name(), rawToken
        );

        return new CreatedInvitation(entity.getId(), entity.getEmail(), entity.getRole(), entity.getExpiresAt(), rawToken);
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public void revokeInvitation(UUID invitationId) {
        UUID tenantId = TenantContext.requireTenantId();
        TenantInvitationEntity invitation = invitationRepository.findByIdAndTenantId(invitationId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INVITATION_NOT_FOUND", "Invitation not found"));
        invitationRepository.delete(invitation);
    }

    @Transactional(readOnly = true)
    public ResolvedInvitation resolveValidInvitation(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Invitation token is required");
        }
        ResolvedInvitation resolved = lookupRepository.findByTokenHash(TokenUtil.sha256Hex(rawToken))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INVITATION_NOT_FOUND", "Invitation not found"));

        if (resolved.acceptedAt() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "INVITATION_ALREADY_USED", "Invitation has already been accepted");
        }
        if (resolved.expiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.GONE, "INVITATION_EXPIRED", "Invitation has expired");
        }
        return resolved;
    }

    @Transactional
    public void markAccepted(UUID invitationId, UUID tenantId) {
        TenantInvitationEntity entity = invitationRepository.findByIdAndTenantId(invitationId, tenantId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INVITATION_NOT_FOUND", "Invitation not found"));
        if (entity.getAcceptedAt() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "INVITATION_ALREADY_USED", "Invitation has already been accepted");
        }
        entity.markAccepted(Instant.now());
    }
}
