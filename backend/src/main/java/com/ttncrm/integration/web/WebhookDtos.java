package com.ttncrm.integration.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class WebhookDtos {

    private WebhookDtos() {}

    public record CreateWebhookEndpointRequest(
            @NotBlank @Size(max = 128) String name,
            @NotBlank @Size(max = 512) String targetUrl,
            @NotEmpty List<@NotBlank String> subscribedEvents
    ) {}

    public record ToggleWebhookRequest(
            boolean active
    ) {}

    public record WebhookEndpointResponse(
            UUID id,
            String name,
            String targetUrl,
            String secretPreview,
            List<String> subscribedEvents,
            boolean active,
            Instant createdAt
    ) {}

    public record CreatedWebhookEndpointResponse(
            WebhookEndpointResponse endpoint,
            String signingSecret
    ) {}

    public record WebhookDeliveryResponse(
            UUID id,
            UUID endpointId,
            String eventType,
            String signature,
            Integer httpStatus,
            String status,
            String responseExcerpt,
            Instant deliveredAt
    ) {}
}
