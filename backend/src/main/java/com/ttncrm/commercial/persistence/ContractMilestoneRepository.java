package com.ttncrm.commercial.persistence;

import com.ttncrm.commercial.domain.ContractMilestoneEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContractMilestoneRepository extends JpaRepository<ContractMilestoneEntity, UUID> {
    List<ContractMilestoneEntity> findAllByContractIdOrderByPositionAsc(UUID contractId);

    Optional<ContractMilestoneEntity> findByIdAndTenantIdAndContractId(UUID id, UUID tenantId, UUID contractId);
}
