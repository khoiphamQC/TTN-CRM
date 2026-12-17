package com.ttncrm.notification.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.email", name = "rabbitmq-enabled", havingValue = "false", matchIfMissing = true)
public class DirectEmailDispatcher implements EmailDispatchPort {

    private final EmailDeliveryService deliveryService;

    public DirectEmailDispatcher(EmailDeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @Override
    public boolean isAsyncQueue() {
        return false;
    }

    @Override
    public void dispatch(EmailJobMessage message) {
        deliveryService.deliver(message.outboxId(), message.tenantId());
    }
}
