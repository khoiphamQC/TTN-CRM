package com.ttncrm.outsourcing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.outsourcing.domain.ProjectType;
import com.ttncrm.outsourcing.persistence.RequirementBriefRepository;
import com.ttncrm.outsourcing.web.OutsourcingDtos.UpsertRequirementBriefRequest;
import com.ttncrm.sales.application.OpportunityService;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class RequirementBriefServiceTest {

    @Mock private RequirementBriefRepository briefRepository;
    @Mock private OpportunityService opportunityService;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private RequirementBriefService briefService;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void rejectsBudgetMinGreaterThanBudgetMax() {
        var tenantId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var oppId = UUID.randomUUID();
        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, userId, "PRESALES"));

        assertThatThrownBy(() -> briefService.upsert(oppId, new UpsertRequirementBriefRequest(
                ProjectType.WEB,
                "E-commerce portal",
                "Scope",
                "Next.js + Spring Boot",
                "3 months",
                new BigDecimal("50000.00"),
                new BigDecimal("30000.00"),
                "USD",
                null
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(((ApiException) ex).getCode()).isEqualTo("INVALID_BUDGET_RANGE");
                });
    }
}
