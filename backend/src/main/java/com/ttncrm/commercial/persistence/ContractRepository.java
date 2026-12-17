package com.ttncrm.commercial.persistence;

import com.ttncrm.commercial.domain.ContractEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContractRepository extends JpaRepository<ContractEntity, UUID> {
    List<ContractEntity> findAllByOrderByCreatedAtDesc();

    Optional<ContractEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<ContractEntity> findByOpportunityIdAndTenantId(UUID opportunityId, UUID tenantId);

    Optional<ContractEntity> findByTenantIdAndContractNumberIgnoreCase(UUID tenantId, String contractNumber);
}
