package com.ttncrm.workflow.persistence;

import com.ttncrm.workflow.domain.CustomFieldDefinitionEntity;
import com.ttncrm.workflow.domain.CustomFieldEntityType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomFieldDefinitionRepository extends JpaRepository<CustomFieldDefinitionEntity, UUID> {
    List<CustomFieldDefinitionEntity> findAllByEntityTypeOrderByDisplayOrderAscCreatedAtAsc(
            CustomFieldEntityType entityType
    );

    List<CustomFieldDefinitionEntity> findAllByOrderByEntityTypeAscDisplayOrderAscCreatedAtAsc();

    Optional<CustomFieldDefinitionEntity> findByTenantIdAndEntityTypeAndFieldKey(
            UUID tenantId,
            CustomFieldEntityType entityType,
            String fieldKey
    );

    Optional<CustomFieldDefinitionEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
