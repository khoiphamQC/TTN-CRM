package com.ttncrm.notification.application;

import com.ttncrm.notification.domain.EmailOutboxEntity;
import com.ttncrm.notification.domain.EmailOutboxStatus;
import com.ttncrm.notification.persistence.EmailOutboxRepository;
import com.ttncrm.shared.tenancy.TenantRlsService;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class EmailDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryService.class);
    private static final int MAX_ATTEMPTS = 5;

    private final EmailOutboxRepository outboxRepository;
    private final EmailSenderPort emailSender;
    private final TenantRlsService tenantRlsService;
    private final TransactionTemplate requiresNewTx;

    public EmailDeliveryService(
            EmailOutboxRepository outboxRepository,
            EmailSenderPort emailSender,
            TenantRlsService tenantRlsService,
            PlatformTransactionManager txManager
    ) {
        this.outboxRepository = outboxRepository;
        this.emailSender = emailSender;
        this.tenantRlsService = tenantRlsService;
        this.requiresNewTx = new TransactionTemplate(txManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void deliver(UUID outboxId, UUID tenantId) {
        requiresNewTx.executeWithoutResult(status -> {
            tenantRlsService.bindTenantToTransaction(tenantId);
            EmailOutboxEntity entity = outboxRepository.findByIdAndTenantId(outboxId, tenantId)
                    .orElse(null);
            if (entity == null || entity.getStatus() == EmailOutboxStatus.SENT) {
                return;
            }

            try {
                emailSender.sendHtml(entity.getRecipientEmail(), entity.getSubject(), entity.getBodyHtml());
                entity.markSent(Instant.now());
            } catch (RuntimeException ex) {
                long backoffSeconds = 30L * (1L << Math.min(entity.getAttempts(), 5));
                entity.recordFailure(ex.getMessage(), Instant.now().plusSeconds(backoffSeconds), MAX_ATTEMPTS);
                log.warn("Email delivery failed for outbox={} tenant={} attempt={}: {}",
                        outboxId, tenantId, entity.getAttempts(), ex.getMessage());
            }
            outboxRepository.save(entity);
        });
    }
}
