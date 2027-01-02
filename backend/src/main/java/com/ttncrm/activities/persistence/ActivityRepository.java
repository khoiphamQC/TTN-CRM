package com.ttncrm.activities.persistence;

import com.ttncrm.activities.domain.ActivityEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityRepository extends JpaRepository<ActivityEntity, UUID> {
    List<ActivityEntity> findAllByEntityTypeAndEntityIdOrderByOccurredAtDesc(String entityType, UUID entityId);

    Optional<ActivityEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
