package com.ttncrm.notification.application;

import com.ttncrm.notification.domain.NotificationEntity;
import com.ttncrm.notification.persistence.NotificationRepository;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    public record NotificationResponse(
            UUID id,
            String type,
            String title,
            String message,
            String referenceType,
            UUID referenceId,
            boolean read,
            Instant createdAt
    ) {}

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void notify(
            UUID recipientId,
            String type,
            String title,
            String message,
            String referenceType,
            UUID referenceId
    ) {
        UUID tenantId = TenantContext.requireTenantId();
        notificationRepository.save(new NotificationEntity(
                UUID.randomUUID(),
                tenantId,
                recipientId,
                type,
                title,
                message,
                referenceType,
                referenceId
        ));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listMyNotifications() {
        var principal = TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
        return notificationRepository.findAllByRecipientIdOrderByCreatedAtDesc(principal.userId()).stream()
                .map(n -> new NotificationResponse(
                        n.getId(),
                        n.getType(),
                        n.getTitle(),
                        n.getMessage(),
                        n.getReferenceType(),
                        n.getReferenceId(),
                        n.isRead(),
                        n.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public void markRead(UUID notificationId) {
        var principal = TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
        NotificationEntity entity = notificationRepository
                .findByIdAndTenantIdAndRecipientId(notificationId, principal.tenantId(), principal.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND", "Notification not found"));
        entity.markRead();
    }
}
