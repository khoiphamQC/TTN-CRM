package com.ttncrm.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.ttncrm.activities.application.TaskService;
import com.ttncrm.activities.domain.TaskPriority;
import com.ttncrm.activities.web.ActivityDtos.CreateTaskRequest;
import com.ttncrm.commercial.application.ContractService;
import com.ttncrm.commercial.application.EstimationService;
import com.ttncrm.commercial.application.QuotationService;
import com.ttncrm.commercial.domain.QuotationStatus;
import com.ttncrm.commercial.web.CommercialDtos.CreateContractRequest;
import com.ttncrm.commercial.web.CommercialDtos.CreateEstimationRequest;
import com.ttncrm.commercial.web.CommercialDtos.CreateQuotationRequest;
import com.ttncrm.commercial.web.CommercialDtos.EstimationItemRequest;
import com.ttncrm.commercial.web.CommercialDtos.MilestoneRequest;
import com.ttncrm.commercial.web.CommercialDtos.TransitionQuotationRequest;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.application.InvitationAcceptanceService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.notification.application.DueReminderWorker;
import com.ttncrm.notification.application.EmailOutboxRelayWorker;
import com.ttncrm.notification.application.EmailOutboxService;
import com.ttncrm.notification.application.InMemoryEmailSenderAdapter;
import com.ttncrm.notification.domain.EmailEventType;
import com.ttncrm.notification.domain.EmailOutboxStatus;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.application.InvitationService;
import com.ttncrm.tenancy.domain.Role;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Verifies Phase 2 Email Worker (Outbox Pattern, Invitation/Quotation Approval emails,
 * Due Task/Milestone reminders with idempotency, and Cross-Tenant RLS) against PostgreSQL 16 + Flyway V10.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class EmailOutboxIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private InvitationService invitationService;
    @Autowired private InvitationAcceptanceService acceptanceService;
    @Autowired private AccountService accountService;
    @Autowired private OpportunityService opportunityService;
    @Autowired private EstimationService estimationService;
    @Autowired private QuotationService quotationService;
    @Autowired private ContractService contractService;
    @Autowired private TaskService taskService;
    @Autowired private EmailOutboxService emailOutboxService;
    @Autowired private EmailOutboxRelayWorker relayWorker;
    @Autowired private DueReminderWorker dueReminderWorker;
    @Autowired private InMemoryEmailSenderAdapter emailSender;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void outboxTriggersRelayRemindersIdempotencyAndCrossTenantIsolation() {
        emailSender.clear();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String adminAEmail = "em-a-" + suffix + "@alpha.test";
        String repEmail = "em-rep-" + suffix + "@alpha.test";

        var orgA = authService.signup(new SignupRequest("Admin A", adminAEmail, "StrongPass123!", "Email Alpha " + suffix));
        var orgB = authService.signup(new SignupRequest("Admin B", "em-b-" + suffix + "@beta.test", "StrongPass123!", "Email Beta " + suffix));

        UUID tenantA = orgA.response().tenant().id();
        UUID adminA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID adminB = orgB.response().user().id();

        // 1. Invitation creates INVITATION_CREATED outbox and relays invite URL
        setAuth(tenantA, adminA, "ORG_ADMIN");
        var invite = invitationService.createInvitation(repEmail, Role.SALES_REP);
        int relayed1 = relayWorker.relayForTenant(tenantA);
        assertThat(relayed1).isEqualTo(1);
        assertThat(emailSender.getSentEmails())
                .anySatisfy(sent -> {
                    assertThat(sent.to()).isEqualTo(repEmail);
                    assertThat(sent.htmlBody()).contains("/invite?token=" + invite.rawToken());
                });

        cleanup();
        UUID repId = acceptanceService.accept(invite.rawToken(), "Sales Rep", "StrongPass123!").response().user().id();

        // 2. SALES_REP creates Account + Opp + Estimation + Quotation -> sends to ORG_ADMIN
        setAuth(tenantA, repId, "SALES_REP");
        var acc = accountService.createAccount(new CreateAccountRequest("Mail Corp " + suffix, "IT", null, "VN"));
        var opp = opportunityService.createOpportunity(new CreateOpportunityRequest(
                acc.id(), null, null, "Mail Deal " + suffix, new BigDecimal("10000"), "USD", null, repId
        ));
        var est = estimationService.create(opp.id(), new CreateEstimationRequest(
                "Core Team", "USD", null,
                List.of(new EstimationItemRequest("Backend", "SENIOR", new BigDecimal("10"), new BigDecimal("500")))
        ));
        var quote = quotationService.create(opp.id(), new CreateQuotationRequest(
                est.id(), "Quote Mail", "USD", BigDecimal.ZERO, LocalDate.now().plusDays(7), null, null
        ));
        quotationService.transitionStatus(quote.id(), new TransitionQuotationRequest(QuotationStatus.SENT));

        // 3. ORG_ADMIN approves quotation -> triggers QUOTATION_APPROVED email to SALES_REP
        setAuth(tenantA, adminA, "ORG_ADMIN");
        quotationService.transitionStatus(quote.id(), new TransitionQuotationRequest(QuotationStatus.APPROVED));
        int relayed2 = relayWorker.relayForTenant(tenantA);
        assertThat(relayed2).isEqualTo(1);
        assertThat(emailSender.getSentEmails())
                .anySatisfy(sent -> {
                    assertThat(sent.to()).isEqualTo(repEmail);
                    assertThat(sent.subject()).contains("được phê duyệt");
                });

        // 4. Due Task + Due Milestone -> DueReminderWorker enqueues once (idempotent on 2nd run)
        taskService.createTask(new CreateTaskRequest(
                "OPPORTUNITY", opp.id(), "Follow up mail " + suffix, null,
                Instant.now().plus(6, ChronoUnit.HOURS), TaskPriority.HIGH, repId
        ));
        UUID wonId = opportunityService.listStages().stream()
                .filter(PipelineStageResponse::closedWon).findFirst().orElseThrow().id();
        opportunityService.changeStage(opp.id(), new ChangeStageRequest(wonId, null));
        contractService.createContract(new CreateContractRequest(
                opp.id(), quote.id(), "HD-MAIL-" + suffix, "Contract Mail", "USD",
                new BigDecimal("5000"), LocalDate.now(), LocalDate.now(), LocalDate.now().plusMonths(1),
                List.of(new MilestoneRequest("Deposit Due", new BigDecimal("2500"), LocalDate.now()))
        ));

        int enqueuedFirst = dueReminderWorker.scanTenant(tenantA);
        assertThat(enqueuedFirst).isEqualTo(2);
        // Running scanTenant again on the same day must not create duplicate outbox rows
        dueReminderWorker.scanTenant(tenantA);

        int relayed3 = relayWorker.relayForTenant(tenantA);
        assertThat(relayed3).isEqualTo(2);

        var outboxA = emailOutboxService.listForCurrentTenant();
        assertThat(outboxA).hasSize(4);
        assertThat(outboxA).allMatch(item -> item.status() == EmailOutboxStatus.SENT);
        assertThat(outboxA).extracting(EmailOutboxService.EmailOutboxResponse::eventType)
                .containsExactlyInAnyOrder(
                        EmailEventType.INVITATION_CREATED,
                        EmailEventType.QUOTATION_APPROVED,
                        EmailEventType.TASK_DUE_REMINDER,
                        EmailEventType.MILESTONE_DUE_REMINDER
                );

        // 5. Cross-Tenant Isolation: Tenant B cannot see Tenant A email outbox
        setAuth(tenantB, adminB, "ORG_ADMIN");
        assertThat(emailOutboxService.listForCurrentTenant()).isEmpty();
    }

    private static void setAuth(UUID tenantId, UUID userId, String role) {
        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, userId, role));
        var auth = new UsernamePasswordAuthenticationToken(
                userId.toString(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
