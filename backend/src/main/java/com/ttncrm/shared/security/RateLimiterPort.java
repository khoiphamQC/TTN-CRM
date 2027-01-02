package com.ttncrm.shared.security;

import java.time.Duration;

public interface RateLimiterPort {

    record RateLimitDecision(boolean allowed, long remaining, long retryAfterSeconds) {}

    RateLimitDecision tryAcquire(String key, int maxRequests, Duration window);
}
