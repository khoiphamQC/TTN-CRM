package com.ttncrm.integration.persistence;

import com.ttncrm.integration.domain.WebhookEndpointEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpointEntity, UUID> {
    List<WebhookEndpointEntity> findAllByOrderByCreatedAtDesc();

    List<WebhookEndpointEntity> findAllByActiveTrueOrderByCreatedAtAsc();

    Optional<WebhookEndpointEntity> findByIdAndTenantId(UUID id, UUID tenantId);
}
