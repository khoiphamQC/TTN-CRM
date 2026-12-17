package com.ttncrm.outsourcing.persistence;

import com.ttncrm.outsourcing.domain.HandoverChecklistItemEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HandoverChecklistItemRepository extends JpaRepository<HandoverChecklistItemEntity, UUID> {
    List<HandoverChecklistItemEntity> findAllByHandoverIdOrderByPositionAsc(UUID handoverId);

    Optional<HandoverChecklistItemEntity> findByIdAndTenantIdAndHandoverId(UUID id, UUID tenantId, UUID handoverId);
}
