package com.ttncrm.notification.application;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.email", name = "rabbitmq-enabled", havingValue = "true")
public class RabbitEmailDispatcher implements EmailDispatchPort {

    private final RabbitTemplate rabbitTemplate;

    public RabbitEmailDispatcher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public boolean isAsyncQueue() {
        return true;
    }

    @Override
    public void dispatch(EmailJobMessage message) {
        rabbitTemplate.convertAndSend(
                RabbitEmailConfig.EMAIL_EXCHANGE,
                RabbitEmailConfig.EMAIL_ROUTING_KEY,
                message
        );
    }
}
