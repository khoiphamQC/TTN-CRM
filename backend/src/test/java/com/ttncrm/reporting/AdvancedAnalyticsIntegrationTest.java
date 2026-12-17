package com.ttncrm.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.commercial.application.ContractService;
import com.ttncrm.commercial.domain.ContractStatus;
import com.ttncrm.commercial.domain.MilestoneStatus;
import com.ttncrm.commercial.web.CommercialDtos.CreateContractRequest;
import com.ttncrm.commercial.web.CommercialDtos.MilestoneRequest;
import com.ttncrm.commercial.web.CommercialDtos.UpdateContractStatusRequest;
import com.ttncrm.commercial.web.CommercialDtos.UpdateMilestoneStatusRequest;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.reporting.application.AdvancedAnalyticsService;
import com.ttncrm.reporting.application.AdvancedAnalyticsService.AdvancedAnalyticsResponse;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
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
 * Verifies Advanced Analytics (weighted revenue forecast, contract milestone cashflow,
 * loss reason analysis, sales rep leaderboard, validation, and cross-tenant RLS isolation).
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class AdvancedAnalyticsIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private OpportunityService opportunityService;

    @Autowired
    private ContractService contractService;

    @Autowired
    private AdvancedAnalyticsService analyticsService;

    @AfterEach
    void cleanupContext() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    private void authenticate(UUID tenantId, UUID userId, String role) {
        var principal = new TenantContext.TenantPrincipal(tenantId, userId, role);
        TenantContext.set(principal);
        var auth = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void analyticsComputesForecastMilestonesLossReasonsAndIsolatesTenants() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var orgA = authService.signup(new SignupRequest(
                "Admin A",
                "analytics-a-" + suffix + "@example.com",
                "Secret123!",
                "Analytics Org A " + suffix
        ));
        var orgB = authService.signup(new SignupRequest(
                "Admin B",
                "analytics-b-" + suffix + "@example.com",
                "Secret123!",
                "Analytics Org B " + suffix
        ));

        UUID tenantA = orgA.response().tenant().id();
        UUID userA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID userB = orgB.response().user().id();

        authenticate(tenantA, userA, "ORG_ADMIN");

        var account = accountService.createAccount(new CreateAccountRequest(
                "Enterprise Client " + suffix,
                "FinTech",
                null,
                null
        ));

        List<PipelineStageResponse> stages = opportunityService.listStages();
        PipelineStageResponse negotiation = stages.stream()
                .filter(s -> "NEGOTIATION".equals(s.code()))
                .findFirst()
                .orElseThrow();
        PipelineStageResponse closedWon = stages.stream()
                .filter(PipelineStageResponse::closedWon)
                .findFirst()
                .orElseThrow();
        PipelineStageResponse closedLost = stages.stream()
                .filter(PipelineStageResponse::closedLost)
                .findFirst()
                .orElseThrow();

        LocalDate thisMonthDate = YearMonth.now(ZoneOffset.UTC).atDay(15);
        LocalDate nextMonthDate = YearMonth.now(ZoneOffset.UTC).plusMonths(1).atDay(20);

        // 1. Open deal in Negotiation (75% of 10000 = 7500 weighted)
        opportunityService.createOpportunity(new CreateOpportunityRequest(
                account.id(),
                null,
                negotiation.id(),
                "Open Deal " + suffix,
                new BigDecimal("10000.00"),
                "USD",
                nextMonthDate,
                userA
        ));

        // 2. Won deal (20000) + Contract with 1 PAID milestone (8000) & 1 PLANNED milestone next month (12000)
        var wonDeal = opportunityService.createOpportunity(new CreateOpportunityRequest(
                account.id(),
                null,
                negotiation.id(),
                "Won Deal " + suffix,
                new BigDecimal("20000.00"),
                "USD",
                thisMonthDate,
                userA
        ));
        opportunityService.changeStage(wonDeal.id(), new ChangeStageRequest(closedWon.id(), null));

        var contract = contractService.createContract(new CreateContractRequest(
                wonDeal.id(),
                null,
                "CTR-ANA-" + suffix,
                "Contract " + suffix,
                "USD",
                new BigDecimal("20000.00"),
                thisMonthDate,
                thisMonthDate,
                nextMonthDate,
                List.of(
                        new MilestoneRequest("Deposit", new BigDecimal("8000.00"), thisMonthDate),
                        new MilestoneRequest("Final", new BigDecimal("12000.00"), nextMonthDate)
                )
        ));
        contractService.updateStatus(contract.id(), new UpdateContractStatusRequest(ContractStatus.ACTIVE, thisMonthDate));
        UUID firstMilestoneId = contract.milestones().getFirst().id();
        contractService.updateMilestoneStatus(contract.id(), firstMilestoneId, new UpdateMilestoneStatusRequest(MilestoneStatus.PAID));

        // 3. Lost deal with reason
        var lostDeal = opportunityService.createOpportunity(new CreateOpportunityRequest(
                account.id(),
                null,
                negotiation.id(),
                "Lost Deal " + suffix,
                new BigDecimal("5000.00"),
                "USD",
                thisMonthDate,
                userA
        ));
        opportunityService.changeStage(lostDeal.id(), new ChangeStageRequest(closedLost.id(), "Budget cut"));

        // Verify Tenant A analytics
        AdvancedAnalyticsResponse analyticsA = analyticsService.getAnalytics(6);
        assertThat(analyticsA.forecastMonths()).isEqualTo(6);
        assertThat(analyticsA.overview().weightedPipelineValue()).isEqualByComparingTo("7500.00");
        assertThat(analyticsA.overview().unweightedPipelineValue()).isEqualByComparingTo("10000.00");
        assertThat(analyticsA.overview().wonDealsCount()).isEqualTo(1);
        assertThat(analyticsA.overview().lostDealsCount()).isEqualTo(1);
        assertThat(analyticsA.overview().winRatePercent()).isEqualTo(50);
        assertThat(analyticsA.overview().contractedValue()).isEqualByComparingTo("20000.00");
        assertThat(analyticsA.overview().collectedRevenue()).isEqualByComparingTo("8000.00");
        assertThat(analyticsA.overview().pendingMilestoneRevenue()).isEqualByComparingTo("12000.00");

        assertThat(analyticsA.monthlyForecast()).hasSize(6);
        assertThat(analyticsA.monthlyForecast().get(0).collectedMilestones()).isEqualByComparingTo("8000.00");
        assertThat(analyticsA.monthlyForecast().get(1).weightedPipeline()).isEqualByComparingTo("7500.00");
        assertThat(analyticsA.monthlyForecast().get(1).committedMilestones()).isEqualByComparingTo("12000.00");
        assertThat(analyticsA.monthlyForecast().get(1).totalExpected()).isEqualByComparingTo("19500.00");

        assertThat(analyticsA.lossReasons()).hasSize(1);
        assertThat(analyticsA.lossReasons().getFirst().reason()).isEqualTo("Budget cut");
        assertThat(analyticsA.lossReasons().getFirst().percent()).isEqualTo(100);

        assertThat(analyticsA.salesRepLeaderboard()).hasSize(1);
        assertThat(analyticsA.salesRepLeaderboard().getFirst().wonValue()).isEqualByComparingTo("20000.00");

        // Negative validation
        assertThatThrownBy(() -> analyticsService.getAnalytics(2))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        // Cross-tenant isolation: Tenant B sees zero data
        authenticate(tenantB, userB, "ORG_ADMIN");
        AdvancedAnalyticsResponse analyticsB = analyticsService.getAnalytics(6);
        assertThat(analyticsB.overview().openDealsCount()).isZero();
        assertThat(analyticsB.overview().wonDealsCount()).isZero();
        assertThat(analyticsB.overview().contractedValue()).isEqualByComparingTo("0.00");
        assertThat(analyticsB.lossReasons()).isEmpty();
        assertThat(analyticsB.salesRepLeaderboard()).isEmpty();
    }
}
