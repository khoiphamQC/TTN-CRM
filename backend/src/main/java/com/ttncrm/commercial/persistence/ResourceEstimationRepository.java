package com.ttncrm.commercial.persistence;

import com.ttncrm.commercial.domain.ResourceEstimationEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResourceEstimationRepository extends JpaRepository<ResourceEstimationEntity, UUID> {
    List<ResourceEstimationEntity> findAllByOpportunityIdOrderByCreatedAtDesc(UUID opportunityId);

    Optional<ResourceEstimationEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
