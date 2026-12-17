package com.ttncrm.sales.persistence;

import com.ttncrm.sales.domain.OpportunityEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OpportunityRepository extends JpaRepository<OpportunityEntity, UUID> {
    List<OpportunityEntity> findAllByDeletedAtIsNullOrderByCreatedAtDesc();

    Optional<OpportunityEntity> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    boolean existsByTenantIdAndStageId(UUID tenantId, UUID stageId);
}
