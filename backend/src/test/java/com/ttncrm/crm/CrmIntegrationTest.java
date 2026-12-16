package com.ttncrm.crm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.application.LeadService;
import com.ttncrm.crm.domain.LeadStatus;
import com.ttncrm.crm.web.CrmDtos.ConvertLeadRequest;
import com.ttncrm.crm.web.CrmDtos.CreateLeadRequest;
import com.ttncrm.crm.web.CrmDtos.UpdateLeadRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.shared.audit.AuditLogRepository;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantRlsService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Verifies Slice 3 Lead Conversion, RBAC (TC011, TC013, TC014) and Cross-Tenant RLS.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class CrmIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private LeadService leadService;
    @Autowired private AccountService accountService;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private TenantRlsService tenantRlsService;
    @Autowired private TransactionTemplate transactionTemplate;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void atomicLeadConversionRbacAndCrossTenantIsolation() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var orgA = authService.signup(new SignupRequest(
                "Admin A", "crm-a-" + suffix + "@alpha.test", "StrongPass123!", "Alpha CRM " + suffix
        ));
        var orgB = authService.signup(new SignupRequest(
                "Admin B", "crm-b-" + suffix + "@beta.test", "StrongPass123!", "Beta CRM " + suffix
        ));

        UUID tenantA = orgA.response().tenant().id();
        UUID userA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID userB = orgB.response().user().id();

        // Tenant A creates and converts a Lead atomically (TC013)
        setAuth(tenantA, userA, "SALES_REP");
        var createdLead = leadService.createLead(new CreateLeadRequest(
                "John Doe", "Acme Corp " + suffix, "john@acme.test", "+84901234567", "Website", null
        ));
        assertThat(createdLead.status()).isEqualTo(LeadStatus.NEW);

        var qualifiedLead = leadService.updateLead(createdLead.id(), new UpdateLeadRequest(
                null, null, null, null, null, LeadStatus.QUALIFIED, null
        ));
        assertThat(qualifiedLead.status()).isEqualTo(LeadStatus.QUALIFIED);

        var converted = leadService.convertLead(createdLead.id(), new ConvertLeadRequest(
                null,
                "Acme Corp " + suffix,
                "John Doe",
                "john@acme.test",
                "+84901234567",
                "CTO",
                "Acme Web Portal",
                new BigDecimal("45000.00"),
                "USD"
        ));

        assertThat(converted.accountId()).isNotNull();
        assertThat(converted.contactId()).isNotNull();
        assertThat(converted.opportunityId()).isNotNull();

        // Account & Contact exist in Tenant A
        var accountDetail = accountService.getAccountDetail(converted.accountId());
        assertThat(accountDetail.account().name()).isEqualTo("Acme Corp " + suffix);
        assertThat(accountDetail.contacts()).hasSize(1);

        // AuditLog recorded LEAD_CONVERTED
        var logs = transactionTemplate.execute(status -> {
            tenantRlsService.bindTenantToTransaction(tenantA);
            return auditLogRepository.findAllByEntityTypeAndEntityIdOrderByCreatedAtDesc("LEAD", createdLead.id());
        });
        assertThat(logs).hasSize(1);
        assertThat(logs.getFirst().getAction()).isEqualTo("LEAD_CONVERTED");

        // TC014: Re-converting is blocked
        assertThatThrownBy(() -> leadService.convertLead(createdLead.id(), new ConvertLeadRequest(
                null, "Acme", "John", null, null, null, "Dup", BigDecimal.ONE, "USD"
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

        // TC011: PRESALES cannot access Leads
        setAuth(tenantA, UUID.randomUUID(), "PRESALES");
        assertThatThrownBy(() -> leadService.listLeads(null, null))
                .isInstanceOf(AccessDeniedException.class);

        // Cross-tenant isolation: Tenant B sees 0 leads from Tenant A
        setAuth(tenantB, userB, "ORG_ADMIN");
        assertThat(leadService.listLeads(null, null)).isEmpty();
        assertThatThrownBy(() -> leadService.getLead(createdLead.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    private static void setAuth(UUID tenantId, UUID userId, String role) {
        var principal = new TenantContext.TenantPrincipal(tenantId, userId, role);
        TenantContext.set(principal);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))
                )
        );
    }
}
