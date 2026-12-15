package com.ttncrm.sales.application;

import com.ttncrm.sales.domain.PipelineStageEntity;
import com.ttncrm.sales.persistence.PipelineStageRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PipelineStageSeedService {

    private final PipelineStageRepository stageRepository;

    public PipelineStageSeedService(PipelineStageRepository stageRepository) {
        this.stageRepository = stageRepository;
    }

    @Transactional
    public void seedDefaultStages(UUID tenantId) {
        var defaults = List.of(
                new PipelineStageEntity(UUID.randomUUID(), tenantId, "New", "NEW", 1, 10, false, false),
                new PipelineStageEntity(UUID.randomUUID(), tenantId, "Discovery", "DISCOVERY", 2, 25, false, false),
                new PipelineStageEntity(UUID.randomUUID(), tenantId, "Proposal & Estimation", "PROPOSAL_ESTIMATION", 3, 50, false, false),
                new PipelineStageEntity(UUID.randomUUID(), tenantId, "Negotiation", "NEGOTIATION", 4, 75, false, false),
                new PipelineStageEntity(UUID.randomUUID(), tenantId, "Closed Won", "CLOSED_WON", 5, 100, true, false),
                new PipelineStageEntity(UUID.randomUUID(), tenantId, "Closed Lost", "CLOSED_LOST", 6, 0, false, true)
        );
        stageRepository.saveAll(defaults);
    }
}
