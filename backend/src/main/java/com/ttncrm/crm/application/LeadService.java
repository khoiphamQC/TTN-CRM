package com.ttncrm.crm.application;

import com.ttncrm.crm.domain.AccountEntity;
import com.ttncrm.crm.domain.ContactEntity;
import com.ttncrm.crm.domain.LeadEntity;
import com.ttncrm.crm.domain.LeadStatus;
import com.ttncrm.crm.persistence.AccountRepository;
import com.ttncrm.crm.persistence.ContactRepository;
import com.ttncrm.crm.persistence.LeadRepository;
import com.ttncrm.crm.web.CrmDtos.ConvertLeadRequest;
import com.ttncrm.crm.web.CrmDtos.ConvertLeadResponse;
import com.ttncrm.crm.web.CrmDtos.CreateLeadRequest;
import com.ttncrm.crm.web.CrmDtos.LeadResponse;
import com.ttncrm.crm.web.CrmDtos.UpdateLeadRequest;
import com.ttncrm.sales.application.OpportunityProvisioningService;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.events.CrmDomainEvent;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP')")
public class LeadService {

    private final LeadRepository leadRepository;
    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;
    private final OpportunityProvisioningService opportunityProvisioningService;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    public LeadService(
            LeadRepository leadRepository,
            AccountRepository accountRepository,
            ContactRepository contactRepository,
            OpportunityProvisioningService opportunityProvisioningService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.leadRepository = leadRepository;
        this.accountRepository = accountRepository;
        this.contactRepository = contactRepository;
        this.opportunityProvisioningService = opportunityProvisioningService;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<LeadResponse> listLeads(LeadStatus statusFilter, String search) {
        TenantPrincipal principal = requirePrincipal();
        List<LeadEntity> leads = "SALES_REP".equals(principal.role())
                ? leadRepository.findAllByOwnerIdOrderByCreatedAtDesc(principal.userId())
                : leadRepository.findAllByOrderByCreatedAtDesc();

        String q = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";
        return leads.stream()
                .filter(l -> statusFilter == null || l.getStatus() == statusFilter)
                .filter(l -> q.isEmpty() || matchesSearch(l, q))
                .map(LeadService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public LeadResponse getLead(UUID leadId) {
        TenantPrincipal principal = requirePrincipal();
        LeadEntity lead = findLeadInScope(leadId, principal);
        return toResponse(lead);
    }

    @Transactional
    public LeadResponse createLead(CreateLeadRequest request) {
        TenantPrincipal principal = requirePrincipal();
        UUID assignedOwner = ("ORG_ADMIN".equals(principal.role()) || "SALES_MANAGER".equals(principal.role()))
                && request.ownerId() != null
                ? request.ownerId()
                : principal.userId();

        LeadEntity saved = leadRepository.saveAndFlush(new LeadEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                request.fullName().trim(),
                trimOrNull(request.companyName()),
                trimOrNull(request.email()),
                trimOrNull(request.phone()),
                trimOrNull(request.source()),
                assignedOwner,
                principal.userId()
        ));

        Map<String, Object> eventPayload = new LinkedHashMap<>();
        eventPayload.put("leadId", saved.getId().toString());
        eventPayload.put("fullName", saved.getFullName());
        eventPayload.put("companyName", saved.getCompanyName());
        eventPayload.put("email", saved.getEmail());
        eventPayload.put("source", saved.getSource());
        eventPublisher.publishEvent(new CrmDomainEvent(
                principal.tenantId(),
                principal.userId(),
                "LEAD_CREATED",
                "LEAD",
                saved.getId(),
                saved.getFullName(),
                saved.getOwnerId(),
                eventPayload
        ));

        return toResponse(saved);
    }

    @Transactional
    public LeadResponse updateLead(UUID leadId, UpdateLeadRequest request) {
        TenantPrincipal principal = requirePrincipal();
        LeadEntity lead = findLeadInScope(leadId, principal);

        // BR-LEAD-02: Converted or Disqualified leads are read-only
        if (!lead.getStatus().isEditable()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "LEAD_READ_ONLY",
                    "Converted or disqualified lead cannot be modified"
            );
        }
        if (request.status() == LeadStatus.CONVERTED) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "USE_CONVERT_ENDPOINT",
                    "Use the convert endpoint to convert a lead"
            );
        }

        UUID nextOwner = null;
        if (request.ownerId() != null &&
                ("ORG_ADMIN".equals(principal.role()) || "SALES_MANAGER".equals(principal.role()))) {
            nextOwner = request.ownerId();
        }

        lead.updateDetails(
                request.fullName() != null ? request.fullName().trim() : null,
                trimOrNull(request.companyName()),
                trimOrNull(request.email()),
                trimOrNull(request.phone()),
                trimOrNull(request.source()),
                request.status(),
                nextOwner
        );
        return toResponse(lead);
    }

    @Transactional
    public ConvertLeadResponse convertLead(UUID leadId, ConvertLeadRequest request) {
        TenantPrincipal principal = requirePrincipal();
        LeadEntity lead = findLeadInScope(leadId, principal);

        // BR-LEAD-02: Only NEW, CONTACTED, QUALIFIED leads can be converted
        if (!lead.getStatus().isEditable()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "LEAD_NOT_CONVERTIBLE",
                    "Lead has already been converted or disqualified"
            );
        }

        UUID oppOwnerId = lead.getOwnerId() != null ? lead.getOwnerId() : principal.userId();
        AccountEntity account = resolveOrCreateAccount(principal.tenantId(), oppOwnerId, lead, request);

        ContactEntity contact = contactRepository.save(new ContactEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                account.getId(),
                request.contactFullName().trim(),
                trimOrNull(request.contactEmail()),
                trimOrNull(request.contactPhone()),
                trimOrNull(request.contactJobTitle()),
                true
        ));

        UUID opportunityId = opportunityProvisioningService.createFromLeadConversion(
                account.getId(),
                contact.getId(),
                request.opportunityTitle(),
                request.estimatedValue(),
                request.currency() != null ? request.currency().toUpperCase(Locale.ROOT) : "USD",
                oppOwnerId
        );

        lead.markConverted(account.getId(), contact.getId(), opportunityId);

        // BR-ACT-01: Audit log in same transaction
        auditLogService.record(
                "LEAD_CONVERTED",
                "LEAD",
                lead.getId(),
                Map.of(
                        "accountId", account.getId().toString(),
                        "contactId", contact.getId().toString(),
                        "opportunityId", opportunityId.toString()
                )
        );

        return new ConvertLeadResponse(lead.getId(), account.getId(), contact.getId(), opportunityId);
    }

    private AccountEntity resolveOrCreateAccount(
            UUID tenantId,
            UUID ownerId,
            LeadEntity lead,
            ConvertLeadRequest request
    ) {
        if (request.existingAccountId() != null) {
            return accountRepository.findByIdAndTenantIdAndDeletedAtIsNull(request.existingAccountId(), tenantId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account not found"));
        }
        String accountName = request.accountName() != null && !request.accountName().isBlank()
                ? request.accountName().trim()
                : (lead.getCompanyName() != null && !lead.getCompanyName().isBlank()
                        ? lead.getCompanyName()
                        : lead.getFullName() + " Company");

        return accountRepository.findByTenantIdAndNameIgnoreCaseAndDeletedAtIsNull(tenantId, accountName)
                .orElseGet(() -> accountRepository.save(new AccountEntity(
                        UUID.randomUUID(),
                        tenantId,
                        accountName,
                        null,
                        null,
                        null,
                        ownerId
                )));
    }

    private LeadEntity findLeadInScope(UUID leadId, TenantPrincipal principal) {
        LeadEntity lead = leadRepository.findByIdAndTenantId(leadId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LEAD_NOT_FOUND", "Lead not found"));

        if ("SALES_REP".equals(principal.role()) && !principal.userId().equals(lead.getOwnerId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied to another representative's lead");
        }
        return lead;
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }

    private static boolean matchesSearch(LeadEntity lead, String q) {
        return (lead.getFullName() != null && lead.getFullName().toLowerCase(Locale.ROOT).contains(q))
                || (lead.getCompanyName() != null && lead.getCompanyName().toLowerCase(Locale.ROOT).contains(q))
                || (lead.getEmail() != null && lead.getEmail().toLowerCase(Locale.ROOT).contains(q));
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private static LeadResponse toResponse(LeadEntity l) {
        return new LeadResponse(
                l.getId(),
                l.getFullName(),
                l.getCompanyName(),
                l.getEmail(),
                l.getPhone(),
                l.getSource(),
                l.getStatus(),
                l.getOwnerId(),
                l.getConvertedAccountId(),
                l.getConvertedContactId(),
                l.getConvertedOpportunityId(),
                l.getConvertedAt(),
                l.getCreatedAt(),
                l.getUpdatedAt()
        );
    }
}
