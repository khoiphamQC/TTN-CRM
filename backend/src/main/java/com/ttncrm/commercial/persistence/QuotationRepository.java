package com.ttncrm.commercial.persistence;

import com.ttncrm.commercial.domain.QuotationEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuotationRepository extends JpaRepository<QuotationEntity, UUID> {
    List<QuotationEntity> findAllByOpportunityIdOrderByVersionNumberDesc(UUID opportunityId);

    Optional<QuotationEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
