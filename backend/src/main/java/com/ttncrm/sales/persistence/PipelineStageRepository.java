package com.ttncrm.sales.persistence;

import com.ttncrm.sales.domain.PipelineStageEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PipelineStageRepository extends JpaRepository<PipelineStageEntity, UUID> {
    List<PipelineStageEntity> findAllByOrderByPositionAsc();

    Optional<PipelineStageEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
}
