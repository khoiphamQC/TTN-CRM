package com.ttncrm.integration.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.webhook")
public class WebhookProperties {

    private boolean httpEnabled = false;
    private boolean allowPrivateTargets = false;
    private int connectTimeoutMs = 3000;
    private int requestTimeoutMs = 5000;

    public boolean isHttpEnabled() { return httpEnabled; }
    public void setHttpEnabled(boolean httpEnabled) { this.httpEnabled = httpEnabled; }

    public boolean isAllowPrivateTargets() { return allowPrivateTargets; }
    public void setAllowPrivateTargets(boolean allowPrivateTargets) { this.allowPrivateTargets = allowPrivateTargets; }

    public int getConnectTimeoutMs() { return connectTimeoutMs; }
    public void setConnectTimeoutMs(int connectTimeoutMs) { this.connectTimeoutMs = connectTimeoutMs; }

    public int getRequestTimeoutMs() { return requestTimeoutMs; }
    public void setRequestTimeoutMs(int requestTimeoutMs) { this.requestTimeoutMs = requestTimeoutMs; }
}
