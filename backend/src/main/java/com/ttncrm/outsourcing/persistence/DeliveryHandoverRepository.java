package com.ttncrm.outsourcing.persistence;

import com.ttncrm.outsourcing.domain.DeliveryHandoverEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryHandoverRepository extends JpaRepository<DeliveryHandoverEntity, UUID> {
    List<DeliveryHandoverEntity> findAllByOrderByCreatedAtDesc();

    List<DeliveryHandoverEntity> findAllByDeliveryManagerIdOrderByCreatedAtDesc(UUID deliveryManagerId);

    Optional<DeliveryHandoverEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<DeliveryHandoverEntity> findByOpportunityIdAndTenantId(UUID opportunityId, UUID tenantId);
}
