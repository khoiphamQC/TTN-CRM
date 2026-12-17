package com.ttncrm.sales;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.application.InvitationAcceptanceService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.application.PipelineStageManagementService;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.CreatePipelineStageRequest;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.sales.web.SalesDtos.ReorderPipelineStagesRequest;
import com.ttncrm.sales.web.SalesDtos.UpdatePipelineStageRequest;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.application.InvitationService;
import com.ttncrm.tenancy.domain.Role;
import java.math.BigDecimal;
import java.util.ArrayList;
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

/**
 * Verifies Phase 2 Multi-org Switcher (listOrganizations, switchTenant, unauthorized tenant rejection)
 * and Custom Pipeline Stages (create, update, reorder without unique-pos collision, delete protection, RBAC, RLS).
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class MultiOrgAndCustomPipelineIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private InvitationService invitationService;
    @Autowired private InvitationAcceptanceService acceptanceService;
    @Autowired private AccountService accountService;
    @Autowired private OpportunityService opportunityService;
    @Autowired private PipelineStageManagementService stageManagementService;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void multiOrgSwitcherAndCustomPipelineStagesWorkSafely() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String multiUserEmail = "multi-" + suffix + "@alpha.test";

        var org1 = authService.signup(new SignupRequest("Multi User", multiUserEmail, "StrongPass123!", "Org One " + suffix));
        var org2 = authService.signup(new SignupRequest("Org2 Admin", "org2-" + suffix + "@beta.test", "StrongPass123!", "Org Two " + suffix));
        var org3 = authService.signup(new SignupRequest("Org3 Admin", "org3-" + suffix + "@gamma.test", "StrongPass123!", "Org Three " + suffix));

        UUID userId = org1.response().user().id();
        UUID tenant1 = org1.response().tenant().id();
        UUID tenant2 = org2.response().tenant().id();
        UUID tenant3 = org3.response().tenant().id();

        // Org 2 invites existing Multi User as SALES_REP
        setAuth(tenant2, org2.response().user().id(), "ORG_ADMIN");
        var invite = invitationService.createInvitation(multiUserEmail, Role.SALES_REP);
        cleanup();
        acceptanceService.accept(invite.rawToken(), "Multi User", "StrongPass123!");

        // 1. Multi-org Switcher: listOrganizations returns both Org 1 (current) and Org 2
        var principalOrg1 = new TenantContext.TenantPrincipal(tenant1, userId, "ORG_ADMIN");
        var orgs = authService.listOrganizations(principalOrg1);
        assertThat(orgs).hasSize(2);
        assertThat(orgs).anyMatch(o -> o.tenantId().equals(tenant1) && o.current() && "ORG_ADMIN".equals(o.role()));
        assertThat(orgs).anyMatch(o -> o.tenantId().equals(tenant2) && !o.current() && "SALES_REP".equals(o.role()));

        // Switch to Org 2 -> gets SALES_REP role in tenant2
        var switched = authService.switchTenant(principalOrg1, tenant2, null);
        assertThat(switched.response().tenant().id()).isEqualTo(tenant2);
        assertThat(switched.response().role()).isEqualTo("SALES_REP");

        // Switch to Org 3 (not a member) -> 403 TENANT_ACCESS_DENIED
        assertThatThrownBy(() -> authService.switchTenant(principalOrg1, tenant3, null))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(api.getCode()).isEqualTo("TENANT_ACCESS_DENIED");
                });

        // 2. Custom Pipeline Stages in Org 1 (ORG_ADMIN)
        setAuth(tenant1, userId, "ORG_ADMIN");
        var created = stageManagementService.createStage(new CreatePipelineStageRequest("Technical Review", 40));
        assertThat(created.code()).isEqualTo("TECHNICAL_REVIEW");
        assertThat(created.probability()).isEqualTo(40);
        assertThat(opportunityService.listStages()).hasSize(7);

        // Update name & probability
        var updated = stageManagementService.updateStage(created.id(), new UpdatePipelineStageRequest("Solution Review", 45));
        assertThat(updated.name()).isEqualTo("Solution Review");
        assertThat(updated.probability()).isEqualTo(45);

        // Reorder: move Solution Review to position #1 without violating uq_pipeline_stages_tenant_pos
        List<PipelineStageResponse> currentStages = opportunityService.listStages();
        List<UUID> reorderedIds = new ArrayList<>();
        reorderedIds.add(created.id());
        currentStages.stream().map(PipelineStageResponse::id).filter(id -> !id.equals(created.id())).forEach(reorderedIds::add);

        var reordered = stageManagementService.reorderStages(new ReorderPipelineStagesRequest(reorderedIds));
        assertThat(reordered.getFirst().id()).isEqualTo(created.id());
        assertThat(reordered.getFirst().position()).isEqualTo(1);

        // Protect Closed Won from deletion
        UUID closedWonId = reordered.stream().filter(PipelineStageResponse::closedWon).findFirst().orElseThrow().id();
        assertThatThrownBy(() -> stageManagementService.deleteStage(closedWonId))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("SYSTEM_STAGE_LOCKED"));

        // Protect stage in use by an Opportunity
        var acc = accountService.createAccount(new CreateAccountRequest("Stage Corp " + suffix, "IT", null, "VN"));
        var opp = opportunityService.createOpportunity(new CreateOpportunityRequest(
                acc.id(), null, created.id(), "Stage Deal " + suffix, new BigDecimal("8000"), "USD", null, userId
        ));
        assertThatThrownBy(() -> stageManagementService.deleteStage(created.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("STAGE_IN_USE"));

        // Move opportunity to another stage -> delete succeeds
        UUID otherStageId = reordered.get(1).id();
        opportunityService.changeStage(opp.id(), new ChangeStageRequest(otherStageId, null));
        stageManagementService.deleteStage(created.id());
        assertThat(opportunityService.listStages()).hasSize(6);

        // 3. RBAC & Cross-Tenant RLS in Org 2 (SALES_REP cannot create custom stages; Org 2 sees only its own 6 stages)
        setAuth(tenant2, userId, "SALES_REP");
        assertThat(opportunityService.listStages()).hasSize(6);
        assertThatThrownBy(() -> stageManagementService.createStage(new CreatePipelineStageRequest("Blocked", 20)))
                .isInstanceOf(AccessDeniedException.class);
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
