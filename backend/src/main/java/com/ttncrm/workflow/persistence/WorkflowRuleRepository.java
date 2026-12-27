package com.ttncrm.workflow.persistence;

import com.ttncrm.workflow.domain.WorkflowRuleEntity;
import com.ttncrm.workflow.domain.WorkflowTriggerEvent;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowRuleRepository extends JpaRepository<WorkflowRuleEntity, UUID> {
    List<WorkflowRuleEntity> findAllByOrderByCreatedAtDesc();

    List<WorkflowRuleEntity> findAllByTriggerEventAndActiveTrueOrderByCreatedAtAsc(
            WorkflowTriggerEvent triggerEvent
    );

    Optional<WorkflowRuleEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
