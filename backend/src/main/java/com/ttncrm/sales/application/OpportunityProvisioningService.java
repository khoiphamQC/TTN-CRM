package com.ttncrm.sales.application;

import com.ttncrm.sales.domain.OpportunityEntity;
import com.ttncrm.sales.domain.PipelineStageEntity;
import com.ttncrm.sales.persistence.OpportunityRepository;
import com.ttncrm.sales.persistence.PipelineStageRepository;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OpportunityProvisioningService {

    private final OpportunityRepository opportunityRepository;
    private final PipelineStageRepository stageRepository;

    public OpportunityProvisioningService(
            OpportunityRepository opportunityRepository,
            PipelineStageRepository stageRepository
    ) {
        this.opportunityRepository = opportunityRepository;
        this.stageRepository = stageRepository;
    }

    @Transactional
    public UUID createFromLeadConversion(
            UUID accountId,
            UUID primaryContactId,
            String title,
            BigDecimal estimatedValue,
            String currency,
            UUID ownerId
    ) {
        UUID tenantId = TenantContext.requireTenantId();
        PipelineStageEntity initialStage = stageRepository.findAllByOrderByPositionAsc().stream()
                .findFirst()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "PIPELINE_STAGES_MISSING",
                        "Default pipeline stages are not configured"
                ));

        OpportunityEntity saved = opportunityRepository.save(new OpportunityEntity(
                UUID.randomUUID(),
                tenantId,
                accountId,
                primaryContactId,
                initialStage.getId(),
                title.trim(),
                estimatedValue,
                currency,
                ownerId
        ));
        return saved.getId();
    }
}
