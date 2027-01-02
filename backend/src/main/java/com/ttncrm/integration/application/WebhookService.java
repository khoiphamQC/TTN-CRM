package com.ttncrm.integration.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ttncrm.integration.application.WebhookHttpSenderPort.DeliveryResult;
import com.ttncrm.integration.domain.WebhookDeliveryEntity;
import com.ttncrm.integration.domain.WebhookEndpointEntity;
import com.ttncrm.integration.persistence.WebhookDeliveryRepository;
import com.ttncrm.integration.persistence.WebhookEndpointRepository;
import com.ttncrm.integration.web.WebhookDtos.CreateWebhookEndpointRequest;
import com.ttncrm.integration.web.WebhookDtos.CreatedWebhookEndpointResponse;
import com.ttncrm.integration.web.WebhookDtos.WebhookDeliveryResponse;
import com.ttncrm.integration.web.WebhookDtos.WebhookEndpointResponse;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WebhookService {

    private static final Set<String> ALLOWED_EVENTS = Set.of(
            "LEAD_CREATED",
            "OPPORTUNITY_WON",
            "OPPORTUNITY_LOST",
            "WEBHOOK_TEST"
    );

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final WebhookEndpointRepository endpointRepository;
    private final WebhookDeliveryRepository deliveryRepository;
    private final WebhookUrlValidator urlValidator;
    private final WebhookHttpSenderPort senderPort;
    private final ObjectMapper objectMapper;
    private final AuditLogService auditLogService;

    public WebhookService(
            WebhookEndpointRepository endpointRepository,
            WebhookDeliveryRepository deliveryRepository,
            WebhookUrlValidator urlValidator,
            WebhookHttpSenderPort senderPort,
            ObjectMapper objectMapper,
            AuditLogService auditLogService
    ) {
        this.endpointRepository = endpointRepository;
        this.deliveryRepository = deliveryRepository;
        this.urlValidator = urlValidator;
        this.senderPort = senderPort;
        this.objectMapper = objectMapper;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public List<WebhookEndpointResponse> listEndpoints() {
        requirePrincipal();
        return endpointRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(WebhookService::toEndpointResponse)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public CreatedWebhookEndpointResponse createEndpoint(CreateWebhookEndpointRequest request) {
        TenantPrincipal principal = requirePrincipal();
        String safeUrl = urlValidator.validateAndNormalize(request.targetUrl());
        List<String> normalizedEvents = normalizeEvents(request.subscribedEvents());
        String signingSecret = generateSecret();

        WebhookEndpointEntity saved = endpointRepository.save(new WebhookEndpointEntity(
                UUID.randomUUID(),
                principal.tenantId(),
                request.name().trim(),
                safeUrl,
                signingSecret,
                normalizedEvents,
                principal.userId()
        ));

        auditLogService.record(
                "WEBHOOK_CREATED",
                "WEBHOOK_ENDPOINT",
                saved.getId(),
                Map.of("name", saved.getName(), "targetUrl", saved.getTargetUrl())
        );

        return new CreatedWebhookEndpointResponse(toEndpointResponse(saved), signingSecret);
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public WebhookEndpointResponse toggleEndpoint(UUID endpointId, boolean active) {
        TenantPrincipal principal = requirePrincipal();
        WebhookEndpointEntity entity = endpointRepository.findByIdAndTenantId(endpointId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "WEBHOOK_NOT_FOUND", "Webhook endpoint not found"));
        entity.setActive(active);
        return toEndpointResponse(entity);
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public void deleteEndpoint(UUID endpointId) {
        TenantPrincipal principal = requirePrincipal();
        WebhookEndpointEntity entity = endpointRepository.findByIdAndTenantId(endpointId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "WEBHOOK_NOT_FOUND", "Webhook endpoint not found"));
        endpointRepository.delete(entity);
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public WebhookDeliveryResponse sendTestPing(UUID endpointId) {
        TenantPrincipal principal = requirePrincipal();
        WebhookEndpointEntity endpoint = endpointRepository.findByIdAndTenantId(endpointId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "WEBHOOK_NOT_FOUND", "Webhook endpoint not found"));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event", "WEBHOOK_TEST");
        payload.put("endpointId", endpoint.getId().toString());
        payload.put("tenantId", principal.tenantId().toString());
        payload.put("timestamp", Instant.now().toString());

        WebhookDeliveryEntity delivery = deliver(endpoint, "WEBHOOK_TEST", payload);
        return toDeliveryResponse(delivery);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public List<WebhookDeliveryResponse> listDeliveries() {
        requirePrincipal();
        return deliveryRepository.findTop50ByOrderByDeliveredAtDesc().stream()
                .map(WebhookService::toDeliveryResponse)
                .toList();
    }

    @Transactional
    public WebhookDeliveryResponse dispatchToEndpoint(UUID endpointId, String eventType, Map<String, Object> payload) {
        TenantPrincipal principal = requirePrincipal();
        WebhookEndpointEntity endpoint = endpointRepository.findByIdAndTenantId(endpointId, principal.tenantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "WEBHOOK_NOT_FOUND", "Webhook endpoint not found"));
        if (!endpoint.isActive()) {
            throw new ApiException(HttpStatus.CONFLICT, "WEBHOOK_INACTIVE", "Webhook endpoint is inactive");
        }
        return toDeliveryResponse(deliver(endpoint, eventType, payload));
    }

    @Transactional
    public void dispatchForSubscribedEndpoints(
            String eventType,
            Map<String, Object> payload,
            Set<UUID> alreadyDispatchedEndpointIds
    ) {
        requirePrincipal();
        List<WebhookEndpointEntity> activeEndpoints = endpointRepository.findAllByActiveTrueOrderByCreatedAtAsc();
        for (WebhookEndpointEntity endpoint : activeEndpoints) {
            if (alreadyDispatchedEndpointIds.contains(endpoint.getId())) {
                continue;
            }
            if (endpoint.getSubscribedEvents() != null && endpoint.getSubscribedEvents().contains(eventType)) {
                deliver(endpoint, eventType, payload);
            }
        }
    }

    private WebhookDeliveryEntity deliver(
            WebhookEndpointEntity endpoint,
            String eventType,
            Map<String, Object> payload
    ) {
        Map<String, Object> safePayload = new LinkedHashMap<>();
        safePayload.put("event", eventType);
        safePayload.put("occurredAt", Instant.now().toString());
        safePayload.put("data", payload != null ? payload : Map.of());

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(safePayload);
        } catch (JsonProcessingException ex) {
            payloadJson = "{}";
        }

        String signature = WebhookSignatureUtil.sign(endpoint.getSigningSecret(), payloadJson);
        DeliveryResult result;
        try {
            result = senderPort.send(endpoint.getTargetUrl(), eventType, signature, payloadJson);
        } catch (Exception ex) {
            result = new DeliveryResult(false, null, ex.getMessage());
        }

        String status = result.success() ? "SUCCESS" : "FAILED";
        return deliveryRepository.save(new WebhookDeliveryEntity(
                UUID.randomUUID(),
                endpoint.getTenantId(),
                endpoint.getId(),
                eventType,
                safePayload,
                signature,
                result.httpStatus(),
                status,
                result.responseExcerpt()
        ));
    }

    private static List<String> normalizeEvents(List<String> events) {
        Set<String> unique = new LinkedHashSet<>();
        for (String event : events) {
            String normalized = event.trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_EVENTS.contains(normalized)) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_WEBHOOK_EVENT",
                        "Unsupported webhook event: " + event
                );
            }
            unique.add(normalized);
        }
        return new ArrayList<>(unique);
    }

    private static String generateSecret() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return "whsec_" + HexFormat.of().formatHex(bytes);
    }

    private static WebhookEndpointResponse toEndpointResponse(WebhookEndpointEntity e) {
        String secret = e.getSigningSecret();
        String preview = secret != null && secret.length() > 10
                ? secret.substring(0, 6) + "••••" + secret.substring(secret.length() - 4)
                : "••••";
        return new WebhookEndpointResponse(
                e.getId(),
                e.getName(),
                e.getTargetUrl(),
                preview,
                e.getSubscribedEvents(),
                e.isActive(),
                e.getCreatedAt()
        );
    }

    private static WebhookDeliveryResponse toDeliveryResponse(WebhookDeliveryEntity d) {
        return new WebhookDeliveryResponse(
                d.getId(),
                d.getEndpointId(),
                d.getEventType(),
                d.getSignature(),
                d.getHttpStatus(),
                d.getStatus(),
                d.getResponseExcerpt(),
                d.getDeliveredAt()
        );
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }
}
