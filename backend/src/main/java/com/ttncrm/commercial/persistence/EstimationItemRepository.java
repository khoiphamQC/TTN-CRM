package com.ttncrm.commercial.persistence;

import com.ttncrm.commercial.domain.EstimationItemEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EstimationItemRepository extends JpaRepository<EstimationItemEntity, UUID> {
    List<EstimationItemEntity> findAllByEstimationIdOrderByPositionAsc(UUID estimationId);
}
