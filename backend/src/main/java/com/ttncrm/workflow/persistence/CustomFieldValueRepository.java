package com.ttncrm.workflow.persistence;

import com.ttncrm.workflow.domain.CustomFieldEntityType;
import com.ttncrm.workflow.domain.CustomFieldValueEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomFieldValueRepository extends JpaRepository<CustomFieldValueEntity, UUID> {
    Optional<CustomFieldValueEntity> findByTenantIdAndEntityTypeAndEntityId(
            UUID tenantId,
            CustomFieldEntityType entityType,
            UUID entityId
    );
}
