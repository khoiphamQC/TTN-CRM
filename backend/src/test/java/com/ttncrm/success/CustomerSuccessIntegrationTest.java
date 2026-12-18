package com.ttncrm.success;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.commercial.application.ContractService;
import com.ttncrm.commercial.domain.ContractStatus;
import com.ttncrm.commercial.web.CommercialDtos.CreateContractRequest;
import com.ttncrm.commercial.web.CommercialDtos.MilestoneRequest;
import com.ttncrm.commercial.web.CommercialDtos.UpdateContractStatusRequest;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.success.application.CustomerSuccessService;
import com.ttncrm.success.domain.HealthStatus;
import com.ttncrm.success.domain.RenewalStatus;
import com.ttncrm.success.web.CustomerSuccessDtos.CreateUpsellRequest;
import com.ttncrm.success.web.CustomerSuccessDtos.UpdateHealthRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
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

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class CustomerSuccessIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private AccountService accountService;
    @Autowired private OpportunityService opportunityService;
    @Autowired private ContractService contractService;
    @Autowired private CustomerSuccessService customerSuccessService;

    @AfterEach
    void cleanup() {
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
    void customerSuccessTracksHealthRenewalAlertCreatesUpsellAndIsolatesTenants() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var orgA = authService.signup(new SignupRequest(
                "CS Admin A",
                "cs-a-" + suffix + "@alpha.test",
                "StrongPass123!",
                "CS Org A " + suffix
        ));
        var orgB = authService.signup(new SignupRequest(
                "CS Admin B",
                "cs-b-" + suffix + "@beta.test",
                "StrongPass123!",
                "CS Org B " + suffix
        ));

        UUID tenantA = orgA.response().tenant().id();
        UUID userA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID userB = orgB.response().user().id();

        authenticate(tenantA, userA, "ORG_ADMIN");

        var account = accountService.createAccount(new CreateAccountRequest(
                "CS Client " + suffix,
                "SaaS",
                null,
                null
        ));
        PipelineStageResponse closedWon = opportunityService.listStages().stream()
                .filter(PipelineStageResponse::closedWon)
                .findFirst()
                .orElseThrow();
        var opp = opportunityService.createOpportunity(new CreateOpportunityRequest(
                account.id(),
                null,
                null,
                "Core Platform " + suffix,
                new BigDecimal("30000.00"),
                "USD",
                LocalDate.now(ZoneOffset.UTC),
                userA
        ));
        opportunityService.changeStage(opp.id(), new ChangeStageRequest(closedWon.id(), null));

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate expiringSoonDate = today.plusDays(12);
        var contract = contractService.createContract(new CreateContractRequest(
                opp.id(),
                null,
                "CTR-CS-" + suffix,
                "Core Platform MSA",
                "USD",
                new BigDecimal("30000.00"),
                today,
                today,
                expiringSoonDate,
                List.of(new MilestoneRequest("Deposit", new BigDecimal("30000.00"), today))
        ));
        contractService.updateStatus(contract.id(), new UpdateContractStatusRequest(ContractStatus.ACTIVE, today));

        // 1. Default overview shows expiringSoon alert (12 days <= 30) & default HEALTHY (85)
        var initialOverview = customerSuccessService.listOverview();
        assertThat(initialOverview.summary().totalTracked()).isEqualTo(1);
        assertThat(initialOverview.summary().expiringSoonCount()).isEqualTo(1);
        assertThat(initialOverview.items().getFirst().healthStatus()).isEqualTo(HealthStatus.HEALTHY);
        assertThat(initialOverview.items().getFirst().renewalAlert()).isTrue();

        // 2. Update health score -> 62 (AT_RISK)
        var updated = customerSuccessService.updateHealth(
                contract.id(),
                new UpdateHealthRequest(62, RenewalStatus.MONITORING, expiringSoonDate, "Needs QBR check-in")
        );
        assertThat(updated.healthStatus()).isEqualTo(HealthStatus.AT_RISK);
        assertThat(updated.lastCheckinAt()).isNotNull();

        // 3. Create Upsell Opportunity -> links upsellOpportunityId & shifts MONITORING -> RENEWAL_PROPOSED
        var withUpsell = customerSuccessService.createUpsellOpportunity(
                contract.id(),
                new CreateUpsellRequest("Phase 2 Expansion " + suffix, new BigDecimal("18000.00"), today.plusDays(25))
        );
        assertThat(withUpsell.upsellOpportunityId()).isNotNull();
        assertThat(withUpsell.renewalStatus()).isEqualTo(RenewalStatus.RENEWAL_PROPOSED);

        // Duplicate upsell attempt -> 409 CONFLICT
        assertThatThrownBy(() -> customerSuccessService.createUpsellOpportunity(
                contract.id(),
                new CreateUpsellRequest("Duplicate Upsell", new BigDecimal("5000.00"), null)
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

        // 4. Cross-tenant RLS isolation: Tenant B sees 0 contracts & gets 404 on updateHealth
        authenticate(tenantB, userB, "ORG_ADMIN");
        assertThat(customerSuccessService.listOverview().summary().totalTracked()).isZero();
        assertThatThrownBy(() -> customerSuccessService.updateHealth(
                contract.id(),
                new UpdateHealthRequest(90, RenewalStatus.RENEWED, expiringSoonDate, "Cross tenant")
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
