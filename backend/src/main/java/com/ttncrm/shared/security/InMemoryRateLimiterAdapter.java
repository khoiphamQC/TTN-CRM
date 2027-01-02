package com.ttncrm.shared.security;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.rate-limit.redis-enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryRateLimiterAdapter implements RateLimiterPort {

    private static final int CLEANUP_THRESHOLD = 4096;

    private record WindowBucket(long windowEndMillis, AtomicInteger count) {}

    private final ConcurrentHashMap<String, WindowBucket> buckets = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryRateLimiterAdapter() {
        this(Clock.systemUTC());
    }

    InMemoryRateLimiterAdapter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public RateLimitDecision tryAcquire(String key, int maxRequests, Duration window) {
        long now = clock.millis();
        long windowMillis = Math.max(window.toMillis(), 1000L);

        if (buckets.size() > CLEANUP_THRESHOLD) {
            buckets.entrySet().removeIf(entry -> entry.getValue().windowEndMillis() <= now);
        }

        WindowBucket bucket = buckets.compute(key, (ignored, existing) -> {
            if (existing == null || existing.windowEndMillis() <= now) {
                return new WindowBucket(now + windowMillis, new AtomicInteger(0));
            }
            return existing;
        });

        int current = bucket.count().incrementAndGet();
        long retryAfterSeconds = Math.max(1L, (long) Math.ceil((bucket.windowEndMillis() - now) / 1000.0));
        if (current <= maxRequests) {
            return new RateLimitDecision(true, Math.max(0L, maxRequests - current), 0L);
        }
        return new RateLimitDecision(false, 0L, retryAfterSeconds);
    }
}
