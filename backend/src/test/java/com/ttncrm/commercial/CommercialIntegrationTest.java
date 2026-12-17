package com.ttncrm.commercial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.commercial.application.ContractService;
import com.ttncrm.commercial.application.EstimationService;
import com.ttncrm.commercial.application.QuotationService;
import com.ttncrm.commercial.domain.ContractStatus;
import com.ttncrm.commercial.domain.MilestoneStatus;
import com.ttncrm.commercial.domain.QuotationStatus;
import com.ttncrm.commercial.web.CommercialDtos.CreateContractRequest;
import com.ttncrm.commercial.web.CommercialDtos.CreateEstimationRequest;
import com.ttncrm.commercial.web.CommercialDtos.CreateQuotationRequest;
import com.ttncrm.commercial.web.CommercialDtos.EstimationItemRequest;
import com.ttncrm.commercial.web.CommercialDtos.MilestoneRequest;
import com.ttncrm.commercial.web.CommercialDtos.TransitionQuotationRequest;
import com.ttncrm.commercial.web.CommercialDtos.UpdateContractStatusRequest;
import com.ttncrm.commercial.web.CommercialDtos.UpdateMilestoneStatusRequest;
import com.ttncrm.commercial.web.CommercialDtos.UpdateQuotationRequest;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.application.InvitationAcceptanceService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.application.InvitationService;
import com.ttncrm.tenancy.domain.Role;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Verifies Phase 2 Commercial Core (BR-COM-01, BR-COM-02, BR-COM-03, RBAC, and Cross-Tenant RLS)
 * against live PostgreSQL 16 + Flyway V8.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class CommercialIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private InvitationService invitationService;
    @Autowired private InvitationAcceptanceService acceptanceService;
    @Autowired private AccountService accountService;
    @Autowired private OpportunityService opportunityService;
    @Autowired private EstimationService estimationService;
    @Autowired private QuotationService quotationService;
    @Autowired private ContractService contractService;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void estimationQuotationContractLifecycleAndCrossTenantIsolation() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var orgA = authService.signup(new SignupRequest(
                "Admin A", "com-a-" + suffix + "@alpha.test", "StrongPass123!", "Alpha Com " + suffix
        ));
        var orgB = authService.signup(new SignupRequest(
                "Admin B", "com-b-" + suffix + "@beta.test", "StrongPass123!", "Beta Com " + suffix
        ));

        UUID tenantA = orgA.response().tenant().id();
        UUID adminA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID adminB = orgB.response().user().id();

        setAuth(tenantA, adminA, "ORG_ADMIN");
        var repInvite = invitationService.createInvitation("rep-c-" + suffix + "@alpha.test", Role.SALES_REP);
        cleanup();
        UUID repId = acceptanceService.accept(repInvite.rawToken(), "Sales Rep", "StrongPass123!").response().user().id();

        // SALES_REP creates Account + Opportunity + Estimation + Quotation
        setAuth(tenantA, repId, "SALES_REP");
        var account = accountService.createAccount(new CreateAccountRequest("Commercial Corp " + suffix, "SaaS", null, "VN"));
        var opp = opportunityService.createOpportunity(new CreateOpportunityRequest(
                account.id(), null, null, "Cloud Migration", new BigDecimal("50000.00"), "USD", null, null
        ));

        // BR-COM-01: Resource Estimation auto-calculates totalManDays & totalCost
        var est = estimationService.create(opp.id(), new CreateEstimationRequest(
                "Phase 1 Squad",
                "USD",
                "2 engineers",
                List.of(
                        new EstimationItemRequest("Backend Java", "SENIOR", new BigDecimal("20"), new BigDecimal("500")),
                        new EstimationItemRequest("Frontend Next.js", "MIDDLE", new BigDecimal("15"), new BigDecimal("400"))
                )
        ));
        assertThat(est.totalManDays()).isEqualByComparingTo("35.00");
        assertThat(est.totalCost()).isEqualByComparingTo("16000.00");

        // BR-COM-02: Quotation from Estimation with 10% discount -> 14400.00
        var quote = quotationService.create(opp.id(), new CreateQuotationRequest(
                est.id(), "Quote v1", "USD", new BigDecimal("10.00"), LocalDate.now().plusDays(14), null, null
        ));
        assertThat(quote.versionNumber()).isEqualTo(1);
        assertThat(quote.totalAmount()).isEqualByComparingTo("14400.00");

        // Send quotation -> SENT -> locked for editing
        var sentQuote = quotationService.transitionStatus(quote.id(), new TransitionQuotationRequest(QuotationStatus.SENT));
        assertThat(sentQuote.status()).isEqualTo(QuotationStatus.SENT);

        assertThatThrownBy(() -> quotationService.updateDraft(quote.id(), new UpdateQuotationRequest(
                "Tampered", "USD", BigDecimal.ZERO, null, null,
                List.of(new com.ttncrm.commercial.web.CommercialDtos.QuotationItemRequest("Item", BigDecimal.ONE, BigDecimal.TEN))
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("QUOTATION_LOCKED"));

        // SALES_REP cannot approve quotation -> 403
        assertThatThrownBy(() -> quotationService.transitionStatus(quote.id(), new TransitionQuotationRequest(QuotationStatus.APPROVED)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        // ORG_ADMIN approves quotation
        setAuth(tenantA, adminA, "ORG_ADMIN");
        var approvedQuote = quotationService.transitionStatus(quote.id(), new TransitionQuotationRequest(QuotationStatus.APPROVED));
        assertThat(approvedQuote.status()).isEqualTo(QuotationStatus.APPROVED);
        assertThat(approvedQuote.approvedAt()).isNotNull();

        // BR-COM-03: Contract blocked before CLOSED_WON
        assertThatThrownBy(() -> contractService.createContract(new CreateContractRequest(
                opp.id(), quote.id(), "HD-" + suffix, "Cloud Contract", "USD", new BigDecimal("14400.00"),
                null, null, null, List.of()
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("OPPORTUNITY_NOT_WON"));

        // Move opp to CLOSED_WON -> milestones exceeding contractValue blocked
        UUID wonId = opportunityService.listStages().stream()
                .filter(PipelineStageResponse::closedWon).findFirst().orElseThrow().id();
        opportunityService.changeStage(opp.id(), new ChangeStageRequest(wonId, null));

        assertThatThrownBy(() -> contractService.createContract(new CreateContractRequest(
                opp.id(), quote.id(), "HD-" + suffix, "Cloud Contract", "USD", new BigDecimal("14400.00"),
                null, null, null, List.of(new MilestoneRequest("Over", new BigDecimal("20000.00"), null))
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("MILESTONES_EXCEED_CONTRACT_VALUE"));

        var contract = contractService.createContract(new CreateContractRequest(
                opp.id(), quote.id(), "HD-" + suffix, "Cloud Contract", "USD", new BigDecimal("14400.00"),
                LocalDate.now(), LocalDate.now(), LocalDate.now().plusMonths(3),
                List.of(
                        new MilestoneRequest("Deposit 50%", new BigDecimal("7200.00"), LocalDate.now().plusDays(7)),
                        new MilestoneRequest("Go-live 50%", new BigDecimal("7200.00"), LocalDate.now().plusMonths(3))
                )
        ));
        assertThat(contract.milestones()).hasSize(2);

        var activeContract = contractService.updateStatus(contract.id(), new UpdateContractStatusRequest(ContractStatus.ACTIVE, LocalDate.now()));
        assertThat(activeContract.status()).isEqualTo(ContractStatus.ACTIVE);

        var paidMilestone = contractService.updateMilestoneStatus(
                contract.id(), contract.milestones().getFirst().id(), new UpdateMilestoneStatusRequest(MilestoneStatus.PAID)
        );
        assertThat(paidMilestone.status()).isEqualTo(MilestoneStatus.PAID);
        assertThat(paidMilestone.paidAt()).isNotNull();

        // Cross-tenant isolation: Tenant B sees 0 contracts & cannot access Tenant A's estimations
        setAuth(tenantB, adminB, "ORG_ADMIN");
        assertThat(contractService.listContracts()).isEmpty();
        assertThatThrownBy(() -> estimationService.listByOpportunity(opp.id()))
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
