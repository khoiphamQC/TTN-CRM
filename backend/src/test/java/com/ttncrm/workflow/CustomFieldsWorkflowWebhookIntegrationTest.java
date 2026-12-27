package com.ttncrm.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.activities.application.TaskService;
import com.ttncrm.crm.application.AccountService;
import com.ttncrm.crm.application.LeadService;
import com.ttncrm.crm.web.CrmDtos.CreateAccountRequest;
import com.ttncrm.crm.web.CrmDtos.CreateLeadRequest;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.application.InvitationAcceptanceService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.integration.application.InMemoryWebhookSenderAdapter;
import com.ttncrm.integration.application.WebhookService;
import com.ttncrm.integration.application.WebhookSignatureUtil;
import com.ttncrm.integration.web.WebhookDtos.CreateWebhookEndpointRequest;
import com.ttncrm.notification.application.NotificationService;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.sales.web.SalesDtos.CreateOpportunityRequest;
import com.ttncrm.sales.web.SalesDtos.PipelineStageResponse;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.application.InvitationService;
import com.ttncrm.tenancy.domain.Role;
import com.ttncrm.workflow.application.CustomFieldService;
import com.ttncrm.workflow.application.WorkflowService;
import com.ttncrm.workflow.domain.CustomFieldEntityType;
import com.ttncrm.workflow.domain.CustomFieldType;
import com.ttncrm.workflow.domain.WorkflowActionType;
import com.ttncrm.workflow.domain.WorkflowTriggerEvent;
import com.ttncrm.workflow.web.CustomFieldDtos.CreateCustomFieldRequest;
import com.ttncrm.workflow.web.WorkflowDtos.CreateWorkflowRuleRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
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

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class CustomFieldsWorkflowWebhookIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private InvitationService invitationService;
    @Autowired private InvitationAcceptanceService acceptanceService;
    @Autowired private AccountService accountService;
    @Autowired private LeadService leadService;
    @Autowired private OpportunityService opportunityService;
    @Autowired private TaskService taskService;
    @Autowired private NotificationService notificationService;
    @Autowired private CustomFieldService customFieldService;
    @Autowired private WorkflowService workflowService;
    @Autowired private WebhookService webhookService;
    @Autowired private InMemoryWebhookSenderAdapter webhookSender;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
        webhookSender.clear();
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
    void customFieldsWorkflowAutomationWebhooksAndRlsWorkEndToEnd() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var orgA = authService.signup(new SignupRequest(
                "WF Admin A",
                "wf-a-" + suffix + "@alpha.test",
                "StrongPass123!",
                "WF Org A " + suffix
        ));
        var orgB = authService.signup(new SignupRequest(
                "WF Admin B",
                "wf-b-" + suffix + "@beta.test",
                "StrongPass123!",
                "WF Org B " + suffix
        ));

        UUID tenantA = orgA.response().tenant().id();
        UUID userA = orgA.response().user().id();
        UUID tenantB = orgB.response().tenant().id();
        UUID userB = orgB.response().user().id();

        authenticate(tenantA, userA, "ORG_ADMIN");

        // Create a SALES_REP in Org A for RBAC check
        String repEmail = "wf-rep-" + suffix + "@alpha.test";
        var invite = invitationService.createInvitation(repEmail, Role.SALES_REP);
        cleanup();
        var accepted = acceptanceService.accept(invite.rawToken(), "WF Rep", "StrongPass123!");
        UUID repId = accepted.response().user().id();

        // 1. Custom Fields RBAC + Definitions + Validation
        authenticate(tenantA, repId, "SALES_REP");
        assertThatThrownBy(() -> customFieldService.createDefinition(new CreateCustomFieldRequest(
                CustomFieldEntityType.OPPORTUNITY,
                "forbidden_key",
                "Forbidden",
                CustomFieldType.TEXT,
                List.of(),
                false,
                0
        ))).isInstanceOf(AccessDeniedException.class);

        authenticate(tenantA, userA, "ORG_ADMIN");
        customFieldService.createDefinition(new CreateCustomFieldRequest(
                CustomFieldEntityType.OPPORTUNITY,
                "delivery_model",
                "Delivery Model",
                CustomFieldType.SELECT,
                List.of("DEDICATED_TEAM", "FIXED_PRICE", "T_AND_M"),
                true,
                1
        ));
        customFieldService.createDefinition(new CreateCustomFieldRequest(
                CustomFieldEntityType.OPPORTUNITY,
                "team_size",
                "Team Size",
                CustomFieldType.NUMBER,
                List.of(),
                false,
                2
        ));

        var account = accountService.createAccount(new CreateAccountRequest(
                "WF Client " + suffix,
                "FinTech",
                null,
                null
        ));
        var opp = opportunityService.createOpportunity(new CreateOpportunityRequest(
                account.id(),
                null,
                null,
                "WF Deal " + suffix,
                new BigDecimal("42000.00"),
                "USD",
                LocalDate.now(ZoneOffset.UTC).plusDays(20),
                userA
        ));

        // Missing required SELECT field -> 400
        assertThatThrownBy(() -> customFieldService.upsertValues(
                CustomFieldEntityType.OPPORTUNITY,
                opp.id(),
                Map.of("team_size", 5)
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        // Invalid SELECT option -> 400
        assertThatThrownBy(() -> customFieldService.upsertValues(
                CustomFieldEntityType.OPPORTUNITY,
                opp.id(),
                Map.of("delivery_model", "INVALID_OPTION")
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        // Valid custom field upsert
        var savedValues = customFieldService.upsertValues(
                CustomFieldEntityType.OPPORTUNITY,
                opp.id(),
                Map.of("delivery_model", "DEDICATED_TEAM", "team_size", 6)
        );
        assertThat(savedValues.values()).containsEntry("delivery_model", "DEDICATED_TEAM");

        // 2. Webhook SSRF protection + Creation + One-time secret
        assertThatThrownBy(() -> webhookService.createEndpoint(new CreateWebhookEndpointRequest(
                "Localhost SSRF",
                "http://127.0.0.1:8080/internal",
                List.of("OPPORTUNITY_WON")
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(api.getCode()).isEqualTo("INVALID_WEBHOOK_URL");
                });

        assertThatThrownBy(() -> webhookService.createEndpoint(new CreateWebhookEndpointRequest(
                "Metadata SSRF",
                "http://169.254.169.254/latest/meta-data",
                List.of("OPPORTUNITY_WON")
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("INVALID_WEBHOOK_URL"));

        var createdWebhook = webhookService.createEndpoint(new CreateWebhookEndpointRequest(
                "ERP Sync Hook",
                "https://hooks.example.com/ttncrm",
                List.of("OPPORTUNITY_WON")
        ));
        String signingSecret = createdWebhook.signingSecret();
        assertThat(signingSecret).startsWith("whsec_");
        assertThat(webhookService.listEndpoints().getFirst().secretPreview()).contains("••••");

        // 3. Workflow Rules -> LEAD_CREATED creates task; OPPORTUNITY_WON sends notification & webhook
        workflowService.createRule(new CreateWorkflowRuleRequest(
                "Auto Follow-up Lead",
                WorkflowTriggerEvent.LEAD_CREATED,
                WorkflowActionType.CREATE_TASK,
                Map.of("titleTemplate", "Call new lead: {{title}}", "dueDays", 1, "priority", "HIGH")
        ));
        workflowService.createRule(new CreateWorkflowRuleRequest(
                "Notify Won Deal",
                WorkflowTriggerEvent.OPPORTUNITY_WON,
                WorkflowActionType.SEND_NOTIFICATION,
                Map.of("messageTemplate", "Chốt thành công: {{title}}")
        ));

        var lead = leadService.createLead(new CreateLeadRequest(
                "Lead Auto " + suffix,
                "AutoCorp",
                "auto-" + suffix + "@example.com",
                null,
                "WEB",
                userA
        ));
        var leadTasks = taskService.listTasks("LEAD", lead.id(), null);
        assertThat(leadTasks).hasSize(1);
        assertThat(leadTasks.getFirst().title()).isEqualTo("Call new lead: " + lead.fullName());

        PipelineStageResponse closedWon = opportunityService.listStages().stream()
                .filter(PipelineStageResponse::closedWon)
                .findFirst()
                .orElseThrow();
        opportunityService.changeStage(opp.id(), new ChangeStageRequest(closedWon.id(), null));

        assertThat(notificationService.listMyNotifications())
                .anyMatch(n -> "WORKFLOW_ALERT".equals(n.type()) && n.message().contains(opp.title()));
        assertThat(workflowService.listExecutions())
                .hasSize(2)
                .allMatch(e -> "SUCCESS".equals(e.status()));

        var deliveries = webhookService.listDeliveries();
        assertThat(deliveries).hasSize(1);
        assertThat(deliveries.getFirst().status()).isEqualTo("SUCCESS");
        assertThat(deliveries.getFirst().eventType()).isEqualTo("OPPORTUNITY_WON");

        // Verify HMAC-SHA256 signature on captured payload
        assertThat(webhookSender.getRecorded()).hasSize(1);
        var recorded = webhookSender.getRecorded().getFirst();
        assertThat(WebhookSignatureUtil.verify(signingSecret, recorded.payloadJson(), recorded.signature())).isTrue();

        // 4. Cross-Tenant RLS Isolation (Tenant B sees nothing from Tenant A)
        authenticate(tenantB, userB, "ORG_ADMIN");
        assertThat(customFieldService.listDefinitions(null)).isEmpty();
        assertThat(workflowService.listRules()).isEmpty();
        assertThat(workflowService.listExecutions()).isEmpty();
        assertThat(webhookService.listEndpoints()).isEmpty();
        assertThat(webhookService.listDeliveries()).isEmpty();
        assertThatThrownBy(() -> customFieldService.getValues(CustomFieldEntityType.OPPORTUNITY, opp.id()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
