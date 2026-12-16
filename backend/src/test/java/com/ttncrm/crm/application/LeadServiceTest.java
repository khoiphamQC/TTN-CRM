package com.ttncrm.crm.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.ttncrm.crm.domain.LeadEntity;
import com.ttncrm.crm.domain.LeadStatus;
import com.ttncrm.crm.persistence.AccountRepository;
import com.ttncrm.crm.persistence.ContactRepository;
import com.ttncrm.crm.persistence.LeadRepository;
import com.ttncrm.crm.web.CrmDtos.ConvertLeadRequest;
import com.ttncrm.crm.web.CrmDtos.UpdateLeadRequest;
import com.ttncrm.sales.application.OpportunityProvisioningService;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import java.math.BigDecimal;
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
class LeadServiceTest {

    @Mock private LeadRepository leadRepository;
    @Mock private AccountRepository accountRepository;
    @Mock private ContactRepository contactRepository;
    @Mock private OpportunityProvisioningService opportunityProvisioningService;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private LeadService leadService;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void salesRepCannotAccessAnotherRepsLead() {
        var tenantId = UUID.randomUUID();
        var rep1 = UUID.randomUUID();
        var rep2 = UUID.randomUUID();
        var leadId = UUID.randomUUID();

        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, rep1, "SALES_REP"));
        var rep2Lead = new LeadEntity(leadId, tenantId, "John Doe", "Acme", null, null, "Web", rep2, rep2);
        when(leadRepository.findByIdAndTenantId(leadId, tenantId)).thenReturn(Optional.of(rep2Lead));

        assertThatThrownBy(() -> leadService.getLead(leadId))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void convertedLeadIsReadOnlyAndCannotBeReconverted() {
        var tenantId = UUID.randomUUID();
        var rep1 = UUID.randomUUID();
        var leadId = UUID.randomUUID();

        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, rep1, "SALES_REP"));
        var lead = new LeadEntity(leadId, tenantId, "John Doe", "Acme", null, null, "Web", rep1, rep1);
        lead.markConverted(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        when(leadRepository.findByIdAndTenantId(leadId, tenantId)).thenReturn(Optional.of(lead));

        assertThatThrownBy(() -> leadService.updateLead(leadId, new UpdateLeadRequest("New Name", null, null, null, null, null, null)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("LEAD_READ_ONLY"));

        assertThatThrownBy(() -> leadService.convertLead(leadId, new ConvertLeadRequest(
                null, "Acme", "John Doe", null, null, null, "Portal", BigDecimal.TEN, "USD"
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }
}
