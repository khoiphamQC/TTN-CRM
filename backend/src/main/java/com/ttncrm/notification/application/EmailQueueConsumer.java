package com.ttncrm.notification.application;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.email", name = "rabbitmq-enabled", havingValue = "true")
public class EmailQueueConsumer {

    private final EmailDeliveryService deliveryService;

    public EmailQueueConsumer(EmailDeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @RabbitListener(queues = RabbitEmailConfig.EMAIL_QUEUE)
    public void onMessage(EmailJobMessage message) {
        if (message == null || message.outboxId() == null || message.tenantId() == null) {
            return;
        }
        deliveryService.deliver(message.outboxId(), message.tenantId());
    }
}
