package com.ttncrm.integration.application;

public interface WebhookHttpSenderPort {

    record DeliveryResult(boolean success, Integer httpStatus, String responseExcerpt) {}

    DeliveryResult send(String targetUrl, String eventType, String signature, String payloadJson);
}
