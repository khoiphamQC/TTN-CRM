package com.ttncrm.integration.web;

import com.ttncrm.integration.application.WebhookService;
import com.ttncrm.integration.web.WebhookDtos.CreateWebhookEndpointRequest;
import com.ttncrm.integration.web.WebhookDtos.CreatedWebhookEndpointResponse;
import com.ttncrm.integration.web.WebhookDtos.ToggleWebhookRequest;
import com.ttncrm.integration.web.WebhookDtos.WebhookDeliveryResponse;
import com.ttncrm.integration.web.WebhookDtos.WebhookEndpointResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {

    private final WebhookService webhookService;

    public WebhookController(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @GetMapping("/endpoints")
    public List<WebhookEndpointResponse> listEndpoints() {
        return webhookService.listEndpoints();
    }

    @PostMapping("/endpoints")
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedWebhookEndpointResponse createEndpoint(@Valid @RequestBody CreateWebhookEndpointRequest request) {
        return webhookService.createEndpoint(request);
    }

    @PatchMapping("/endpoints/{endpointId}")
    public WebhookEndpointResponse toggleEndpoint(
            @PathVariable UUID endpointId,
            @Valid @RequestBody ToggleWebhookRequest request
    ) {
        return webhookService.toggleEndpoint(endpointId, request.active());
    }

    @DeleteMapping("/endpoints/{endpointId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEndpoint(@PathVariable UUID endpointId) {
        webhookService.deleteEndpoint(endpointId);
    }

    @PostMapping("/endpoints/{endpointId}/test")
    public WebhookDeliveryResponse sendTestPing(@PathVariable UUID endpointId) {
        return webhookService.sendTestPing(endpointId);
    }

    @GetMapping("/deliveries")
    public List<WebhookDeliveryResponse> listDeliveries() {
        return webhookService.listDeliveries();
    }
}
