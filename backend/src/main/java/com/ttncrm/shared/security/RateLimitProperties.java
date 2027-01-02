package com.ttncrm.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        boolean redisEnabled,
        int authMaxRequests,
        long authWindowSeconds
) {
    public int effectiveAuthMaxRequests() {
        return authMaxRequests > 0 ? authMaxRequests : 30;
    }

    public long effectiveAuthWindowSeconds() {
        return authWindowSeconds > 0 ? authWindowSeconds : 60L;
    }
}
