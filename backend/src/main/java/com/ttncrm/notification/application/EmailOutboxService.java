package com.ttncrm.notification.application;

import com.ttncrm.notification.domain.EmailEventType;
import com.ttncrm.notification.domain.EmailOutboxEntity;
import com.ttncrm.notification.domain.EmailOutboxStatus;
import com.ttncrm.notification.persistence.EmailOutboxRepository;
import com.ttncrm.shared.tenancy.TenantContext;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailOutboxService {

    public record EmailOutboxResponse(
            UUID id,
            EmailEventType eventType,
            String recipientEmail,
            String subject,
            EmailOutboxStatus status,
            int attempts,
            String lastError,
            Instant sentAt,
            Instant createdAt
    ) {
    }

    private final EmailOutboxRepository outboxRepository;
    private final EmailProperties emailProperties;
    private final EntityManager entityManager;

    public EmailOutboxService(
            EmailOutboxRepository outboxRepository,
            EmailProperties emailProperties,
            EntityManager entityManager
    ) {
        this.outboxRepository = outboxRepository;
        this.emailProperties = emailProperties;
        this.entityManager = entityManager;
    }

    @Transactional
    public void enqueue(
            UUID tenantId,
            EmailEventType eventType,
            String dedupKey,
            String recipientEmail,
            String subject,
            String bodyHtml
    ) {
        if (recipientEmail == null || recipientEmail.isBlank()) {
            return;
        }
        if (outboxRepository.existsByTenantIdAndDedupKey(tenantId, dedupKey)) {
            return;
        }
        outboxRepository.save(new EmailOutboxEntity(
                UUID.randomUUID(),
                tenantId,
                eventType,
                dedupKey,
                recipientEmail.trim(),
                subject,
                bodyHtml,
                Instant.now()
        ));
    }

    @Transactional
    public void enqueueInvitation(UUID tenantId, UUID invitationId, String email, String role, String rawToken) {
        String baseUrl = emailProperties.getFrontendBaseUrl().replaceAll("/+$", "");
        String inviteUrl = baseUrl + "/invite?token=" + rawToken;
        String subject = "[TTNCRM] Lời mời tham gia Organization (vai trò " + role + ")";
        String html = "<div style=\"font-family:sans-serif;line-height:1.6;color:#0f172a\">"
                + "<h2>Bạn nhận được lời mời tham gia TTNCRM</h2>"
                + "<p>Bạn được mời tham gia không gian làm việc với vai trò <strong>" + escapeHtml(role) + "</strong>.</p>"
                + "<p><a href=\"" + escapeHtml(inviteUrl) + "\" "
                + "style=\"display:inline-block;padding:10px 18px;background:#2563eb;color:#ffffff;text-decoration:none;border-radius:8px\">"
                + "Chấp nhận lời mời</a></p>"
                + "<p style=\"color:#64748b;font-size:13px\">Liên kết có hiệu lực trong 7 ngày: " + escapeHtml(inviteUrl) + "</p>"
                + "</div>";

        enqueue(tenantId, EmailEventType.INVITATION_CREATED, "INVITE:" + invitationId, email, subject, html);
    }

    @Transactional
    public void enqueueQuotationApprovedForUser(
            UUID tenantId,
            UUID quotationId,
            UUID recipientUserId,
            String quotationTitle,
            int versionNumber,
            BigDecimal totalAmount,
            String currency
    ) {
        if (recipientUserId == null) {
            return;
        }
        @SuppressWarnings("unchecked")
        List<String> emails = entityManager
                .createNativeQuery("SELECT email FROM users WHERE id = :userId")
                .setParameter("userId", recipientUserId)
                .getResultList();
        if (emails.isEmpty()) {
            return;
        }
        enqueueQuotationApproved(
                tenantId, quotationId, emails.getFirst(), quotationTitle, versionNumber, totalAmount, currency
        );
    }

    @Transactional
    public void enqueueQuotationApproved(
            UUID tenantId,
            UUID quotationId,
            String recipientEmail,
            String quotationTitle,
            int versionNumber,
            BigDecimal totalAmount,
            String currency
    ) {
        String subject = "[TTNCRM] Báo giá v" + versionNumber + " đã được phê duyệt";
        String html = "<div style=\"font-family:sans-serif;line-height:1.6;color:#0f172a\">"
                + "<h2>Báo giá đã được duyệt (APPROVED)</h2>"
                + "<p>Báo giá <strong>v" + versionNumber + " · " + escapeHtml(quotationTitle) + "</strong> "
                + "với tổng giá trị <strong>" + escapeHtml(totalAmount.toPlainString()) + " " + escapeHtml(currency)
                + "</strong> đã được phê duyệt.</p>"
                + "<p>Bạn có thể gửi báo giá cho khách hàng hoặc tiến hành tạo Contract khi deal đạt Closed Won.</p>"
                + "</div>";

        enqueue(tenantId, EmailEventType.QUOTATION_APPROVED, "QUOTATION_APPROVED:" + quotationId, recipientEmail, subject, html);
    }

    @Transactional
    public void enqueueOutboundEmail(
            UUID tenantId,
            UUID activityId,
            String recipientEmail,
            String subject,
            String bodyText,
            String senderName
    ) {
        String safeBody = escapeHtml(bodyText).replace("\r\n", "<br/>").replace("\n", "<br/>");
        String html = "<div style=\"font-family:sans-serif;line-height:1.6;color:#0f172a\">"
                + "<p>" + safeBody + "</p>"
                + "<hr style=\"border:none;border-top:1px solid #e2e8f0;margin:20px 0\"/>"
                + "<p style=\"color:#64748b;font-size:12px\">Gửi từ TTNCRM bởi <strong>"
                + escapeHtml(senderName) + "</strong></p>"
                + "</div>";

        enqueue(
                tenantId,
                EmailEventType.CRM_OUTBOUND_EMAIL,
                "OUTBOUND:" + activityId,
                recipientEmail,
                subject,
                html
        );
    }

    @Transactional
    public void enqueueMeetingInvite(
            UUID tenantId,
            UUID activityId,
            String attendeeEmail,
            String subject,
            String description,
            Instant startAt,
            Instant endAt,
            String icsDownloadPath
    ) {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);
        String baseUrl = emailProperties.getFrontendBaseUrl().replaceAll("/+$", "");
        String icsUrl = baseUrl + icsDownloadPath;
        String safeDesc = description != null && !description.isBlank()
                ? "<p>" + escapeHtml(description).replace("\r\n", "<br/>").replace("\n", "<br/>") + "</p>"
                : "";
        String html = "<div style=\"font-family:sans-serif;line-height:1.6;color:#0f172a\">"
                + "<h2>Lời mời họp: " + escapeHtml(subject) + "</h2>"
                + "<p><strong>Thời gian:</strong> " + escapeHtml(fmt.format(startAt))
                + " – " + escapeHtml(fmt.format(endAt)) + "</p>"
                + safeDesc
                + "<p>Tải file lịch chuẩn iCalendar (.ics) để thêm vào Google Calendar / Outlook / Apple Calendar: "
                + "<a href=\"" + escapeHtml(icsUrl) + "\">" + escapeHtml(icsUrl) + "</a></p>"
                + "</div>";

        enqueue(
                tenantId,
                EmailEventType.MEETING_INVITE,
                "MEETING:" + activityId + ":" + attendeeEmail.trim().toLowerCase(Locale.ROOT),
                attendeeEmail,
                "[Lịch họp] " + subject,
                html
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public List<EmailOutboxResponse> listForCurrentTenant() {
        UUID tenantId = TenantContext.requireTenantId();
        return outboxRepository.findTop50ByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(e -> new EmailOutboxResponse(
                        e.getId(),
                        e.getEventType(),
                        e.getRecipientEmail(),
                        e.getSubject(),
                        e.getStatus(),
                        e.getAttempts(),
                        e.getLastError(),
                        e.getSentAt(),
                        e.getCreatedAt()
                ))
                .toList();
    }

    public static String escapeHtml(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
