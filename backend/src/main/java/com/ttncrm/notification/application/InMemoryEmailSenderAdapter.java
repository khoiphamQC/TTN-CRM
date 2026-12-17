package com.ttncrm.notification.application;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.email", name = "smtp-enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryEmailSenderAdapter implements EmailSenderPort {

    private static final Logger log = LoggerFactory.getLogger(InMemoryEmailSenderAdapter.class);

    public record SentEmail(String to, String subject, String htmlBody, Instant sentAt) {
    }

    private final List<SentEmail> sentEmails = new CopyOnWriteArrayList<>();

    @Override
    public void sendHtml(String to, String subject, String htmlBody) {
        log.info("[InMemoryEmailSender] To={}, Subject={}", to, subject);
        sentEmails.add(new SentEmail(to, subject, htmlBody, Instant.now()));
    }

    public List<SentEmail> getSentEmails() {
        return List.copyOf(sentEmails);
    }

    public void clear() {
        sentEmails.clear();
    }
}
