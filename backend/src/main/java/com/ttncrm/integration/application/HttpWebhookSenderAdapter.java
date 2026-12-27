package com.ttncrm.integration.application;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.webhook.http-enabled", havingValue = "true")
public class HttpWebhookSenderAdapter implements WebhookHttpSenderPort {

    private static final int MAX_EXCERPT_LENGTH = 500;

    private final WebhookProperties properties;
    private final WebhookUrlValidator urlValidator;
    private final HttpClient httpClient;

    public HttpWebhookSenderAdapter(WebhookProperties properties, WebhookUrlValidator urlValidator) {
        this.properties = properties;
        this.urlValidator = urlValidator;
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofMillis(properties.getConnectTimeoutMs()))
                .build();
    }

    @Override
    public DeliveryResult send(String targetUrl, String eventType, String signature, String payloadJson) {
        try {
            String safeUrl = urlValidator.validateAndNormalize(targetUrl);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(safeUrl))
                    .timeout(Duration.ofMillis(properties.getRequestTimeoutMs()))
                    .header("Content-Type", "application/json")
                    .header("X-TTNCRM-Event", eventType)
                    .header("X-TTNCRM-Signature", signature)
                    .POST(HttpRequest.BodyPublishers.ofString(payloadJson))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            boolean ok = status >= 200 && status < 300;
            String body = response.body() != null ? response.body() : "";
            String excerpt = body.length() > MAX_EXCERPT_LENGTH ? body.substring(0, MAX_EXCERPT_LENGTH) : body;
            return new DeliveryResult(ok, status, excerpt);
        } catch (Exception ex) {
            String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            if (msg.length() > MAX_EXCERPT_LENGTH) {
                msg = msg.substring(0, MAX_EXCERPT_LENGTH);
            }
            return new DeliveryResult(false, null, msg);
        }
    }
}
