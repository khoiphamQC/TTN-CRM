package com.ttncrm.notification.application;

import com.ttncrm.notification.domain.EmailEventType;
import com.ttncrm.shared.tenancy.TenantRlsService;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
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
public class DueReminderWorker {

    private static final Logger log = LoggerFactory.getLogger(DueReminderWorker.class);

    private final EntityManager entityManager;
    private final WorkerTenantDirectory tenantDirectory;
    private final EmailOutboxService outboxService;
    private final EmailProperties emailProperties;
    private final TenantRlsService tenantRlsService;
    private final TransactionTemplate requiresNewTx;

    public DueReminderWorker(
            EntityManager entityManager,
            WorkerTenantDirectory tenantDirectory,
            EmailOutboxService outboxService,
            EmailProperties emailProperties,
            TenantRlsService tenantRlsService,
            PlatformTransactionManager txManager
    ) {
        this.entityManager = entityManager;
        this.tenantDirectory = tenantDirectory;
        this.outboxService = outboxService;
        this.emailProperties = emailProperties;
        this.tenantRlsService = tenantRlsService;
        this.requiresNewTx = new TransactionTemplate(txManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Scheduled(fixedDelayString = "${app.email.reminder-poll-ms:300000}")
    public void pollDueItems() {
        if (!emailProperties.isSchedulerEnabled()) {
            return;
        }
        for (UUID tenantId : tenantDirectory.listActiveTenantIds()) {
            try {
                scanTenant(tenantId);
            } catch (RuntimeException ex) {
                log.warn("Due reminder scan failed for tenant {}: {}", tenantId, ex.getMessage());
            }
        }
    }

    public int scanTenant(UUID tenantId) {
        Integer queuedCount = requiresNewTx.execute(status -> {
            tenantRlsService.bindTenantToTransaction(tenantId);
            Instant cutoff = Instant.now().plus(24, ChronoUnit.HOURS);
            LocalDate todayUtc = LocalDate.now(ZoneOffset.UTC);
            LocalDate milestoneCutoff = todayUtc.plusDays(1);
            int count = 0;

            count += enqueueDueTasks(tenantId, cutoff, todayUtc);
            count += enqueueDueMilestones(tenantId, todayUtc, milestoneCutoff);
            return count;
        });
        return queuedCount != null ? queuedCount : 0;
    }

    @SuppressWarnings("unchecked")
    private int enqueueDueTasks(UUID tenantId, Instant cutoff, LocalDate todayUtc) {
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT t.id, t.title, TO_CHAR(t.due_at AT TIME ZONE 'UTC', 'YYYY-MM-DD HH24:MI'), u.email
                FROM tasks t
                JOIN users u ON u.id = t.assignee_id
                WHERE t.tenant_id = :tenantId
                  AND t.status <> 'DONE'
                  AND t.due_at IS NOT NULL
                  AND t.due_at <= :cutoff
                """)
                .setParameter("tenantId", tenantId)
                .setParameter("cutoff", cutoff)
                .getResultList();

        int count = 0;
        for (Object[] row : rows) {
            UUID taskId = UUID.fromString(row[0].toString());
            String title = row[1].toString();
            String dueUtc = row[2].toString();
            String email = row[3].toString();
            String dedupKey = "TASK_DUE:" + taskId + ":" + todayUtc;

            String subject = "[TTNCRM] Nhắc hạn Task: " + title;
            String html = "<div style=\"font-family:sans-serif;line-height:1.6;color:#0f172a\">"
                    + "<h3>Nhắc việc sắp đến hạn / quá hạn</h3>"
                    + "<p>Task <strong>" + EmailOutboxService.escapeHtml(title) + "</strong> có hạn hoàn thành vào "
                    + "<strong>" + EmailOutboxService.escapeHtml(dueUtc) + " UTC</strong>.</p>"
                    + "</div>";

            outboxService.enqueue(tenantId, EmailEventType.TASK_DUE_REMINDER, dedupKey, email, subject, html);
            count++;
        }
        return count;
    }

    @SuppressWarnings("unchecked")
    private int enqueueDueMilestones(UUID tenantId, LocalDate todayUtc, LocalDate milestoneCutoff) {
        List<String> financeEmails = entityManager.createNativeQuery("""
                SELECT DISTINCT u.email
                FROM tenant_memberships m
                JOIN users u ON u.id = m.user_id
                WHERE m.tenant_id = :tenantId
                  AND m.status = 'ACTIVE'
                  AND m.role IN ('ORG_ADMIN', 'SALES_MANAGER')
                """)
                .setParameter("tenantId", tenantId)
                .getResultList();

        if (financeEmails.isEmpty()) {
            return 0;
        }

        List<Object[]> milestones = entityManager.createNativeQuery("""
                SELECT cm.id, cm.title, c.contract_number, c.title, cm.amount, c.currency, CAST(cm.due_date AS VARCHAR)
                FROM contract_milestones cm
                JOIN contracts c ON c.id = cm.contract_id
                WHERE cm.tenant_id = :tenantId
                  AND cm.status <> 'PAID'
                  AND cm.due_date IS NOT NULL
                  AND cm.due_date <= :cutoffDate
                """)
                .setParameter("tenantId", tenantId)
                .setParameter("cutoffDate", milestoneCutoff)
                .getResultList();

        int count = 0;
        for (Object[] row : milestones) {
            UUID milestoneId = UUID.fromString(row[0].toString());
            String milestoneTitle = row[1].toString();
            String contractNumber = row[2].toString();
            String contractTitle = row[3].toString();
            String amount = row[4].toString();
            String currency = row[5].toString();
            String dueDate = row[6].toString();

            for (String email : financeEmails) {
                String dedupKey = "MILESTONE_DUE:" + milestoneId + ":" + email + ":" + todayUtc;
                String subject = "[TTNCRM] Nhắc thanh toán Milestone: " + contractNumber + " - " + milestoneTitle;
                String html = "<div style=\"font-family:sans-serif;line-height:1.6;color:#0f172a\">"
                        + "<h3>Nhắc hạn thanh toán Contract Milestone</h3>"
                        + "<p>Hợp đồng <strong>" + EmailOutboxService.escapeHtml(contractNumber) + " · "
                        + EmailOutboxService.escapeHtml(contractTitle) + "</strong> có đợt thanh toán "
                        + "<strong>" + EmailOutboxService.escapeHtml(milestoneTitle) + "</strong> "
                        + "(" + EmailOutboxService.escapeHtml(amount) + " " + EmailOutboxService.escapeHtml(currency) + ") "
                        + "đến hạn ngày <strong>" + EmailOutboxService.escapeHtml(dueDate) + "</strong>.</p>"
                        + "</div>";

                outboxService.enqueue(tenantId, EmailEventType.MILESTONE_DUE_REMINDER, dedupKey, email, subject, html);
                count++;
            }
        }
        return count;
    }
}
