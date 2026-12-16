package com.ttncrm.notification.persistence;

import com.ttncrm.notification.domain.NotificationEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {
    List<NotificationEntity> findAllByRecipientIdOrderByCreatedAtDesc(UUID recipientId);

    Optional<NotificationEntity> findByIdAndTenantIdAndRecipientId(UUID id, UUID tenantId, UUID recipientId);
}
