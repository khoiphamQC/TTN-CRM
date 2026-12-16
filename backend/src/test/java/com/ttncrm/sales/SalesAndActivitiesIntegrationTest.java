package com.ttncrm.sales;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.activities.application.ActivityService;
import com.ttncrm.activities.application.TaskService;
import com.ttncrm.activities.domain.ActivityType;
import com.ttncrm.activities.domain.TaskPriority;
import com.ttncrm.activities.domain.TaskStatus;
import com.ttncrm.activities.web.ActivityDtos.CreateActivityRequest;
import com.ttncrm.activities.web.ActivityDtos.CreateTaskRequest;
import com.ttncrm.activities.web.ActivityDtos.UpdateTaskStatusRequest;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.application.InvitationAcceptanceService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.notification.application.NotificationService;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.AssignPresalesRequest;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.shared.audit.AuditLogRepository;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantRlsService;
import com.ttncrm.tenancy.application.InvitationService;
import com.ttncrm.tenancy.domain.Role;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
 * Verifies Slice 4 Pipeline Stages, Opportunities RBAC (TC010, TC011, TC012, TC015, TC016),
 * Activities & Tasks (TC023), and Cross-Tenant RLS against live PostgreSQL 16.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class SalesAndActivitiesIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private InvitationService invitationService;
    @Autowired private InvitationAcceptanceService acceptanceService;
    @Autowired private AccountService accountService;
    @Autowired private OpportunityService opportunityService;
    @Autowired private ActivityService activityService;
    @Autowired private TaskService taskService;
    @Autowired private NotificationService notificationService;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private TenantRlsService tenantRlsService;
    @Autowired private TransactionTemplate transactionTemplate;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void pipelineStagesRbacActivitiesTasksAndCrossTenantIsolation() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var orgA = authService.signup(new SignupRequest(
                "Admin A", "sales-a-" + suffix + "@alpha.test", "StrongPass123!", "Alpha Sales " + suffix
        ));
        var orgB = authService.signup(new SignupRequest(
                "Admin B", "sales-b-" + suffix + "@beta.test", "StrongPass123!", "Beta Sales " + suffix
        ));

        UUID tenantA = orgA.response().tenant().id();
        UUID adminA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID adminB = orgB.response().user().id();

        // Invite SALES_REP, PRESALES, and DELIVERY in Tenant A
        setAuth(tenantA, adminA, "ORG_ADMIN");
        var repInvite = invitationService.createInvitation("rep-" + suffix + "@alpha.test", Role.SALES_REP);
        var presalesInvite = invitationService.createInvitation("pre-" + suffix + "@alpha.test", Role.PRESALES);
        var deliveryInvite = invitationService.createInvitation("del-" + suffix + "@alpha.test", Role.DELIVERY);

        cleanup();
        UUID repId = acceptanceService.accept(repInvite.rawToken(), "Sales Rep", "StrongPass123!").response().user().id();
        UUID presalesId = acceptanceService.accept(presalesInvite.rawToken(), "Presales Eng", "StrongPass123!").response().user().id();
        UUID deliveryId = acceptanceService.accept(deliveryInvite.rawToken(), "Delivery Mgr", "StrongPass123!").response().user().id();

        // SALES_REP creates Account + Opportunity
        setAuth(tenantA, repId, "SALES_REP");
        var account = accountService.createAccount(new CreateAccountRequest("Fintech Corp " + suffix, "FinTech", null, "VN"));
        var opp = opportunityService.createOpportunity(new CreateOpportunityRequest(
                account.id(), null, null, "Mobile Banking App", new BigDecimal("75000.00"), "USD", null, null
        ));
        assertThat(opp.stageCode()).isEqualTo("NEW");

        List<PipelineStageResponse> stages = opportunityService.listStages();
        UUID closedWonId = stages.stream().filter(PipelineStageResponse::closedWon).findFirst().orElseThrow().id();
        UUID closedLostId = stages.stream().filter(PipelineStageResponse::closedLost).findFirst().orElseThrow().id();
        UUID discoveryId = stages.stream().filter(s -> "DISCOVERY".equals(s.code())).findFirst().orElseThrow().id();

        // TC010: ORG_ADMIN/SALES_MANAGER assigns PRESALES -> Notification + AuditLog
        setAuth(tenantA, adminA, "ORG_ADMIN");
        var assigned = opportunityService.assignPresales(opp.id(), new AssignPresalesRequest(presalesId));
        assertThat(assigned.presalesId()).isEqualTo(presalesId);

        setAuth(tenantA, presalesId, "PRESALES");
        assertThat(notificationService.listMyNotifications()).isNotEmpty();
        assertThat(opportunityService.listOpportunities(null, null)).hasSize(1);

        // TC011: PRESALES cannot change stage
        assertThatThrownBy(() -> opportunityService.changeStage(opp.id(), new ChangeStageRequest(discoveryId, null)))
                .isInstanceOf(AccessDeniedException.class);

        // TC012: DELIVERY cannot see open deal, sees it after CLOSED_WON
        setAuth(tenantA, deliveryId, "DELIVERY");
        assertThat(opportunityService.listOpportunities(null, null)).isEmpty();
        assertThatThrownBy(() -> opportunityService.getOpportunity(opp.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        // TC015 & TC016: CLOSED_LOST requires lost_reason, SALES_REP cannot reopen, ORG_ADMIN can
        setAuth(tenantA, repId, "SALES_REP");
        assertThatThrownBy(() -> opportunityService.changeStage(opp.id(), new ChangeStageRequest(closedLostId, "")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("LOST_REASON_REQUIRED"));

        var lost = opportunityService.changeStage(opp.id(), new ChangeStageRequest(closedLostId, "Budget frozen"));
        assertThat(lost.closedLost()).isTrue();
        assertThat(lost.closedAt()).isNotNull();

        assertThatThrownBy(() -> opportunityService.changeStage(opp.id(), new ChangeStageRequest(discoveryId, null)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("REOPEN_FORBIDDEN"));

        setAuth(tenantA, adminA, "ORG_ADMIN");
        var reopened = opportunityService.changeStage(opp.id(), new ChangeStageRequest(discoveryId, null));
        assertThat(reopened.stageCode()).isEqualTo("DISCOVERY");

        // Move to CLOSED_WON -> DELIVERY can now see it
        opportunityService.changeStage(opp.id(), new ChangeStageRequest(closedWonId, null));
        setAuth(tenantA, deliveryId, "DELIVERY");
        assertThat(opportunityService.listOpportunities(null, null)).hasSize(1);

        // TC023: Create Activity & Task, mark Task DONE
        setAuth(tenantA, repId, "SALES_REP");
        var activity = activityService.createActivity(new CreateActivityRequest(
                "OPPORTUNITY", opp.id(), ActivityType.MEETING, "Discovery Call", "Discussed architecture", null
        ));
        assertThat(activity.activityType()).isEqualTo(ActivityType.MEETING);

        var task = taskService.createTask(new CreateTaskRequest(
                "OPPORTUNITY",
                opp.id(),
                "Send follow-up email",
                null,
                Instant.now().plus(1, ChronoUnit.DAYS),
                TaskPriority.HIGH,
                repId
        ));
        var doneTask = taskService.updateStatus(task.id(), new UpdateTaskStatusRequest(TaskStatus.DONE));
        assertThat(doneTask.status()).isEqualTo(TaskStatus.DONE);
        assertThat(doneTask.completedAt()).isNotNull();

        // AuditLog contains OPP_REOPENED and OPP_PRESALES_ASSIGNED
        var logs = transactionTemplate.execute(status -> {
            tenantRlsService.bindTenantToTransaction(tenantA);
            return auditLogRepository.findAllByEntityTypeAndEntityIdOrderByCreatedAtDesc("OPPORTUNITY", opp.id());
        });
        assertThat(logs).extracting("action").contains("OPP_PRESALES_ASSIGNED", "OPP_REOPENED", "OPP_STAGE_CHANGED");

        // Cross-tenant isolation: Tenant B sees 0 opportunities & cannot access activities
        setAuth(tenantB, adminB, "ORG_ADMIN");
        assertThat(opportunityService.listOpportunities(null, null)).isEmpty();
        assertThatThrownBy(() -> activityService.listActivities("OPPORTUNITY", opp.id()))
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
