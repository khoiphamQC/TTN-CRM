package com.ttncrm.crm.persistence;

import com.ttncrm.crm.domain.LeadEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadRepository extends JpaRepository<LeadEntity, UUID> {
    List<LeadEntity> findAllByOrderByCreatedAtDesc();
    List<LeadEntity> findAllByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
    Optional<LeadEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
