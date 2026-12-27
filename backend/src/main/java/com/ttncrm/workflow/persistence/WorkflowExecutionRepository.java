package com.ttncrm.workflow.persistence;

import com.ttncrm.workflow.domain.WorkflowExecutionEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowExecutionRepository extends JpaRepository<WorkflowExecutionEntity, UUID> {
    List<WorkflowExecutionEntity> findTop50ByOrderByExecutedAtDesc();
}
