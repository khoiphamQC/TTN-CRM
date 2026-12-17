package com.ttncrm.outsourcing.persistence;

import com.ttncrm.outsourcing.domain.RequirementBriefEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RequirementBriefRepository extends JpaRepository<RequirementBriefEntity, UUID> {
    Optional<RequirementBriefEntity> findByOpportunityIdAndTenantId(UUID opportunityId, UUID tenantId);

    Optional<RequirementBriefEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
