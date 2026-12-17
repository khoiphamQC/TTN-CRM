package com.ttncrm.notification.application;

import com.ttncrm.notification.domain.EmailOutboxEntity;
import com.ttncrm.notification.domain.EmailOutboxStatus;
import com.ttncrm.notification.persistence.EmailOutboxRepository;
import com.ttncrm.shared.tenancy.TenantRlsService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class EmailOutboxRelayWorker {

    private static final Logger log = LoggerFactory.getLogger(EmailOutboxRelayWorker.class);

    private final WorkerTenantDirectory tenantDirectory;
    private final EmailOutboxRepository outboxRepository;
    private final EmailDispatchPort dispatchPort;
    private final EmailProperties emailProperties;
    private final TenantRlsService tenantRlsService;
    private final TransactionTemplate requiresNewTx;

    public EmailOutboxRelayWorker(
            WorkerTenantDirectory tenantDirectory,
            EmailOutboxRepository outboxRepository,
            EmailDispatchPort dispatchPort,
            EmailProperties emailProperties,
            TenantRlsService tenantRlsService,
            PlatformTransactionManager txManager
    ) {
        this.tenantDirectory = tenantDirectory;
        this.outboxRepository = outboxRepository;
        this.dispatchPort = dispatchPort;
        this.emailProperties = emailProperties;
        this.tenantRlsService = tenantRlsService;
        this.requiresNewTx = new TransactionTemplate(txManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Scheduled(fixedDelayString = "${app.email.relay-poll-ms:5000}")
    public void pollAndRelay() {
        if (!emailProperties.isSchedulerEnabled()) {
            return;
        }
        for (UUID tenantId : tenantDirectory.listActiveTenantIds()) {
            try {
                relayForTenant(tenantId);
            } catch (RuntimeException ex) {
                log.warn("Outbox relay failed for tenant {}: {}", tenantId, ex.getMessage());
            }
        }
    }

    public int relayForTenant(UUID tenantId) {
        List<UUID> outboxIds = requiresNewTx.execute(status -> {
            tenantRlsService.bindTenantToTransaction(tenantId);
            List<EmailOutboxEntity> pending = outboxRepository
                    .findTop20ByTenantIdAndStatusAndNextRetryAtLessThanEqualOrderByCreatedAtAsc(
                            tenantId, EmailOutboxStatus.PENDING, Instant.now());
            if (pending.isEmpty()) {
                return List.of();
            }
            if (dispatchPort.isAsyncQueue()) {
                pending.forEach(EmailOutboxEntity::markQueued);
                outboxRepository.saveAll(pending);
            }
            return pending.stream().map(EmailOutboxEntity::getId).toList();
        });

        if (outboxIds == null || outboxIds.isEmpty()) {
            return 0;
        }

        int dispatched = 0;
        for (UUID outboxId : outboxIds) {
            try {
                dispatchPort.dispatch(new EmailJobMessage(outboxId, tenantId));
                dispatched++;
            } catch (RuntimeException ex) {
                log.warn("Failed to dispatch outbox={} tenant={}: {}", outboxId, tenantId, ex.getMessage());
            }
        }
        return dispatched;
    }
}
