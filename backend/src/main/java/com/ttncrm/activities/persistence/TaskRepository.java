package com.ttncrm.activities.persistence;

import com.ttncrm.activities.domain.TaskEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<TaskEntity, UUID> {
    List<TaskEntity> findAllByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, UUID entityId);

    List<TaskEntity> findAllByOrderByDueAtAscCreatedAtDesc();

    Optional<TaskEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
