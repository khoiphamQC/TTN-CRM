package com.ttncrm.integration.application;

import com.ttncrm.shared.exception.ApiException;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class WebhookUrlValidator {

    private final WebhookProperties properties;

    public WebhookUrlValidator(WebhookProperties properties) {
        this.properties = properties;
    }

    public String validateAndNormalize(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw invalidUrl("Webhook URL must not be blank");
        }
        URI uri;
        try {
            uri = new URI(rawUrl.trim());
        } catch (URISyntaxException ex) {
            throw invalidUrl("Invalid webhook URL syntax");
        }

        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw invalidUrl("Webhook URL must use http or https scheme");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw invalidUrl("Webhook URL must include a valid host");
        }
        if (uri.getUserInfo() != null) {
            throw invalidUrl("Webhook URL must not contain embedded credentials");
        }

        if (!properties.isAllowPrivateTargets()) {
            String lowerHost = host.toLowerCase(Locale.ROOT);
            if ("localhost".equals(lowerHost)
                    || lowerHost.endsWith(".local")
                    || lowerHost.endsWith(".internal")
                    || lowerHost.equals("metadata.google.internal")) {
                throw invalidUrl("Webhook URL cannot target internal or localhost addresses");
            }
            if (isIpLiteral(lowerHost)) {
                assertPublicAddress(resolveOrReject(lowerHost));
            } else {
                try {
                    for (InetAddress address : InetAddress.getAllByName(lowerHost)) {
                        assertPublicAddress(address);
                    }
                } catch (UnknownHostException ex) {
                    if (properties.isHttpEnabled()) {
                        throw invalidUrl("Webhook host cannot be resolved: " + host);
                    }
                }
            }
        }
        return uri.toString();
    }

    private InetAddress resolveOrReject(String ipLiteral) {
        try {
            return InetAddress.getByName(ipLiteral);
        } catch (UnknownHostException ex) {
            throw invalidUrl("Invalid webhook IP address");
        }
    }

    private void assertPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            throw invalidUrl("Webhook URL cannot target private, loopback, or link-local IP ranges");
        }
        byte[] bytes = address.getAddress();
        if (bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            // RFC 6598 Carrier-Grade NAT (100.64.0.0/10)
            if (b0 == 100 && (b1 & 0xC0) == 64) {
                throw invalidUrl("Webhook URL cannot target private CGNAT IP range (100.64.0.0/10)");
            }
        }
    }

    private static boolean isIpLiteral(String host) {
        return host.matches("^\\d{1,3}(\\.\\d{1,3}){3}$") || host.contains(":");
    }

    private static ApiException invalidUrl(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEBHOOK_URL", message);
    }
}
