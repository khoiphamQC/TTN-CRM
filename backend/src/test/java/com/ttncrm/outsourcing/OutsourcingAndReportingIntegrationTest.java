package com.ttncrm.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.application.InvitationAcceptanceService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.notification.application.NotificationService;
import com.ttncrm.outsourcing.application.DeliveryHandoverService;
import com.ttncrm.outsourcing.application.RequirementBriefService;
import com.ttncrm.outsourcing.domain.HandoverStatus;
import com.ttncrm.outsourcing.domain.ProjectType;
import com.ttncrm.outsourcing.web.OutsourcingDtos.CreateHandoverRequest;
import com.ttncrm.outsourcing.web.OutsourcingDtos.TransitionHandoverRequest;
import com.ttncrm.outsourcing.web.OutsourcingDtos.UpsertRequirementBriefRequest;
import com.ttncrm.reporting.application.DashboardService;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.AssignPresalesRequest;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.application.InvitationService;
import com.ttncrm.tenancy.domain.Role;
import java.math.BigDecimal;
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
 * Verifies Slice 5 Requirement Brief (TC017, TC018), Delivery Handover (TC019-TC022),
 * Dashboard KPI (TC024), and Cross-Tenant RLS against live PostgreSQL 16.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class OutsourcingAndReportingIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private InvitationService invitationService;
    @Autowired private InvitationAcceptanceService acceptanceService;
    @Autowired private AccountService accountService;
    @Autowired private OpportunityService opportunityService;
    @Autowired private RequirementBriefService briefService;
    @Autowired private DeliveryHandoverService handoverService;
    @Autowired private DashboardService dashboardService;
    @Autowired private NotificationService notificationService;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void outsourcingWorkflowDashboardKpiAndCrossTenantIsolation() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var orgA = authService.signup(new SignupRequest(
                "Admin A", "out-a-" + suffix + "@alpha.test", "StrongPass123!", "Alpha Out " + suffix
        ));
        var orgB = authService.signup(new SignupRequest(
                "Admin B", "out-b-" + suffix + "@beta.test", "StrongPass123!", "Beta Out " + suffix
        ));

        UUID tenantA = orgA.response().tenant().id();
        UUID adminA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID adminB = orgB.response().user().id();

        setAuth(tenantA, adminA, "ORG_ADMIN");
        var repInvite = invitationService.createInvitation("rep-o-" + suffix + "@alpha.test", Role.SALES_REP);
        var preInvite = invitationService.createInvitation("pre-o-" + suffix + "@alpha.test", Role.PRESALES);
        var delInvite = invitationService.createInvitation("del-o-" + suffix + "@alpha.test", Role.DELIVERY);

        cleanup();
        UUID repId = acceptanceService.accept(repInvite.rawToken(), "Sales Rep", "StrongPass123!").response().user().id();
        UUID presalesId = acceptanceService.accept(preInvite.rawToken(), "Presales", "StrongPass123!").response().user().id();
        UUID deliveryId = acceptanceService.accept(delInvite.rawToken(), "Delivery", "StrongPass123!").response().user().id();

        // Admin creates Deal 1 ($50k), Rep creates Deal 2 ($30k)
        setAuth(tenantA, adminA, "ORG_ADMIN");
        var account = accountService.createAccount(new CreateAccountRequest("Global Bank " + suffix, "Banking", null, "VN"));
        var wonDeal = opportunityService.createOpportunity(new CreateOpportunityRequest(
                account.id(), null, null, "Core Banking Portal", new BigDecimal("50000.00"), "USD", null, adminA
        ));
        opportunityService.assignPresales(wonDeal.id(), new AssignPresalesRequest(presalesId));

        setAuth(tenantA, repId, "SALES_REP");
        opportunityService.createOpportunity(new CreateOpportunityRequest(
                account.id(), null, null, "Mobile Wallet", new BigDecimal("30000.00"), "USD", null, null
        ));

        // TC019: Handover blocked when deal is not CLOSED_WON
        setAuth(tenantA, adminA, "ORG_ADMIN");
        assertThatThrownBy(() -> handoverService.createHandover(new CreateHandoverRequest(
                wonDeal.id(), deliveryId, "Summary", null, null, null
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("OPPORTUNITY_NOT_WON"));

        // Move Deal 1 to CLOSED_WON
        List<PipelineStageResponse> stages = opportunityService.listStages();
        UUID closedWonId = stages.stream().filter(PipelineStageResponse::closedWon).findFirst().orElseThrow().id();
        opportunityService.changeStage(wonDeal.id(), new ChangeStageRequest(closedWonId, null));

        // TC020: Handover blocked when Requirement Brief summary is missing
        assertThatThrownBy(() -> handoverService.createHandover(new CreateHandoverRequest(
                wonDeal.id(), deliveryId, null, null, null, null
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("BRIEF_SUMMARY_REQUIRED"));

        // TC017 & TC018: PRESALES creates Requirement Brief
        setAuth(tenantA, presalesId, "PRESALES");
        var brief = briefService.upsert(wonDeal.id(), new UpsertRequirementBriefRequest(
                ProjectType.WEB,
                "Build Core Banking Portal MVP",
                "Auth, Transfers, Reporting",
                "Next.js, Java 21, PostgreSQL",
                "4 months",
                new BigDecimal("40000.00"),
                new BigDecimal("55000.00"),
                "USD",
                "Needs security review"
        ));
        assertThat(brief.budgetMin()).isEqualByComparingTo("40000.00");

        // TC021 & TC022: Create Handover, Reject requires notes, Accept sets acceptedAt
        setAuth(tenantA, adminA, "ORG_ADMIN");
        var handover = handoverService.createHandover(new CreateHandoverRequest(
                wonDeal.id(), deliveryId, null, "Go-live Q3", null, List.of("Scope", "Repo", "Kickoff")
        ));
        assertThat(handover.status()).isEqualTo(HandoverStatus.PENDING);
        assertThat(handover.checklist()).hasSize(3);

        setAuth(tenantA, deliveryId, "DELIVERY");
        assertThat(notificationService.listMyNotifications()).isNotEmpty();

        var inReview = handoverService.transitionStatus(
                handover.id(), new TransitionHandoverRequest(HandoverStatus.IN_REVIEW, null)
        );
        assertThat(inReview.status()).isEqualTo(HandoverStatus.IN_REVIEW);

        assertThatThrownBy(() -> handoverService.transitionStatus(
                handover.id(), new TransitionHandoverRequest(HandoverStatus.REJECTED, "  ")
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("RISKS_NOTES_REQUIRED"));

        var accepted = handoverService.transitionStatus(
                handover.id(), new TransitionHandoverRequest(HandoverStatus.ACCEPTED, "Ready for kickoff")
        );
        assertThat(accepted.status()).isEqualTo(HandoverStatus.ACCEPTED);
        assertThat(accepted.acceptedAt()).isNotNull();

        // TC024: Dashboard KPI by Role
        setAuth(tenantA, adminA, "ORG_ADMIN");
        var adminKpi = dashboardService.getSummary();
        assertThat(adminKpi.wonDealsCount()).isEqualTo(1);
        assertThat(adminKpi.wonDealsValue()).isEqualByComparingTo("50000.00");
        assertThat(adminKpi.openDealsCount()).isEqualTo(1);
        assertThat(adminKpi.openPipelineValue()).isEqualByComparingTo("30000.00");
        assertThat(adminKpi.acceptedHandoversCount()).isEqualTo(1);

        setAuth(tenantA, repId, "SALES_REP");
        var repKpi = dashboardService.getSummary();
        assertThat(repKpi.wonDealsCount()).isEqualTo(0);
        assertThat(repKpi.openDealsCount()).isEqualTo(1);
        assertThat(repKpi.openPipelineValue()).isEqualByComparingTo("30000.00");

        // Cross-tenant isolation
        setAuth(tenantB, adminB, "ORG_ADMIN");
        assertThat(handoverService.listHandovers()).isEmpty();
        assertThatThrownBy(() -> briefService.getByOpportunity(wonDeal.id()))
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
