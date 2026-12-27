package com.ttncrm.integration.application;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.webhook.http-enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryWebhookSenderAdapter implements WebhookHttpSenderPort {

    private static final Logger log = LoggerFactory.getLogger(InMemoryWebhookSenderAdapter.class);

    public record RecordedDelivery(String targetUrl, String eventType, String signature, String payloadJson) {}

    private final List<RecordedDelivery> recorded = new CopyOnWriteArrayList<>();

    @Override
    public DeliveryResult send(String targetUrl, String eventType, String signature, String payloadJson) {
        recorded.add(new RecordedDelivery(targetUrl, eventType, signature, payloadJson));
        log.info("[InMemoryWebhookSender] event={} url={}", eventType, targetUrl);
        return new DeliveryResult(true, 200, "InMemory OK");
    }

    public List<RecordedDelivery> getRecorded() {
        return List.copyOf(recorded);
    }

    public void clear() {
        recorded.clear();
    }
}
