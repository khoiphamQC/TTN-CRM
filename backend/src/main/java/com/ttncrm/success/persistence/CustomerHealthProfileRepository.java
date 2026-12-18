package com.ttncrm.success.persistence;

import com.ttncrm.success.domain.CustomerHealthProfileEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerHealthProfileRepository extends JpaRepository<CustomerHealthProfileEntity, UUID> {
    List<CustomerHealthProfileEntity> findAllByOrderByUpdatedAtDesc();

    Optional<CustomerHealthProfileEntity> findByTenantIdAndContractId(UUID tenantId, UUID contractId);
}
