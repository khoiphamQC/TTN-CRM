package com.ttncrm.sales.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.ttncrm.crm.application.AccountService;
import com.ttncrm.notification.application.NotificationService;
import com.ttncrm.sales.domain.OpportunityEntity;
import com.ttncrm.sales.domain.PipelineStageEntity;
import com.ttncrm.sales.persistence.OpportunityRepository;
import com.ttncrm.sales.persistence.PipelineStageRepository;
import com.ttncrm.sales.web.SalesDtos.ChangeStageRequest;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.application.MemberService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class OpportunityServiceTest {

    @Mock private OpportunityRepository opportunityRepository;
    @Mock private PipelineStageRepository stageRepository;
    @Mock private AccountService accountService;
    @Mock private MemberService memberService;
    @Mock private NotificationService notificationService;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private OpportunityService opportunityService;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void closedLostRequiresLostReason() {
        var tenantId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var oppId = UUID.randomUUID();
        var negStageId = UUID.randomUUID();
        var lostStageId = UUID.randomUUID();

        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, userId, "SALES_REP"));
        var negStage = new PipelineStageEntity(negStageId, tenantId, "Negotiation", "NEGOTIATION", 4, 75, false, false);
        var lostStage = new PipelineStageEntity(lostStageId, tenantId, "Closed Lost", "CLOSED_LOST", 6, 0, false, true);
        var opp = new OpportunityEntity(oppId, tenantId, UUID.randomUUID(), null, negStageId, "Portal", BigDecimal.TEN, "USD", userId);

        when(opportunityRepository.findByIdAndTenantIdAndDeletedAtIsNull(oppId, tenantId)).thenReturn(Optional.of(opp));
        when(stageRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(negStage, lostStage));

        assertThatThrownBy(() -> opportunityService.changeStage(oppId, new ChangeStageRequest(lostStageId, "   ")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(((ApiException) ex).getCode()).isEqualTo("LOST_REASON_REQUIRED");
                });
    }

    @Test
    void salesRepCannotReopenClosedOpportunityWhileManagerCan() {
        var tenantId = UUID.randomUUID();
        var repId = UUID.randomUUID();
        var managerId = UUID.randomUUID();
        var oppId = UUID.randomUUID();
        var negStageId = UUID.randomUUID();
        var lostStageId = UUID.randomUUID();

        var negStage = new PipelineStageEntity(negStageId, tenantId, "Negotiation", "NEGOTIATION", 4, 75, false, false);
        var lostStage = new PipelineStageEntity(lostStageId, tenantId, "Closed Lost", "CLOSED_LOST", 6, 0, false, true);
        var opp = new OpportunityEntity(oppId, tenantId, UUID.randomUUID(), null, lostStageId, "Portal", BigDecimal.TEN, "USD", repId);

        when(opportunityRepository.findByIdAndTenantIdAndDeletedAtIsNull(oppId, tenantId)).thenReturn(Optional.of(opp));
        when(stageRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(negStage, lostStage));

        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, repId, "SALES_REP"));
        assertThatThrownBy(() -> opportunityService.changeStage(oppId, new ChangeStageRequest(negStageId, null)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(((ApiException) ex).getCode()).isEqualTo("REOPEN_FORBIDDEN");
                });

        when(accountService.getAccountNamesMap()).thenReturn(Map.of());
        when(memberService.listMembers()).thenReturn(List.of());
        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, managerId, "SALES_MANAGER"));
        var reopened = opportunityService.changeStage(oppId, new ChangeStageRequest(negStageId, null));
        assertThat(reopened.stageCode()).isEqualTo("NEGOTIATION");
        assertThat(reopened.closedAt()).isNull();
    }
}
