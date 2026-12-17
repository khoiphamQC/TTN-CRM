package com.ttncrm.notification.persistence;

import com.ttncrm.notification.domain.EmailOutboxEntity;
import com.ttncrm.notification.domain.EmailOutboxStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailOutboxRepository extends JpaRepository<EmailOutboxEntity, UUID> {

    List<EmailOutboxEntity> findTop50ByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    Optional<EmailOutboxEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    boolean existsByTenantIdAndDedupKey(UUID tenantId, String dedupKey);

    List<EmailOutboxEntity> findTop20ByTenantIdAndStatusAndNextRetryAtLessThanEqualOrderByCreatedAtAsc(
            UUID tenantId,
            EmailOutboxStatus status,
            Instant now
    );
}
