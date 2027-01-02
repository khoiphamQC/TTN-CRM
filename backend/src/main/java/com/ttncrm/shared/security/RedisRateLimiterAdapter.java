package com.ttncrm.shared.security;

import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.rate-limit.redis-enabled", havingValue = "true")
public class RedisRateLimiterAdapter implements RateLimiterPort {

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiterAdapter.class);
    private static final String KEY_PREFIX = "ttncrm:rl:";

    private static final DefaultRedisScript<List> FIXED_WINDOW_SCRIPT;

    static {
        FIXED_WINDOW_SCRIPT = new DefaultRedisScript<>();
        FIXED_WINDOW_SCRIPT.setResultType(List.class);
        FIXED_WINDOW_SCRIPT.setScriptText("""
                local current = redis.call('INCR', KEYS[1])
                if current == 1 then
                    redis.call('PEXPIRE', KEYS[1], ARGV[1])
                end
                local ttl = redis.call('PTTL', KEYS[1])
                if ttl < 0 then
                    redis.call('PEXPIRE', KEYS[1], ARGV[1])
                    ttl = tonumber(ARGV[1])
                end
                return {current, ttl}
                """);
    }

    private final StringRedisTemplate redisTemplate;
    private final InMemoryRateLimiterAdapter fallback = new InMemoryRateLimiterAdapter();

    public RedisRateLimiterAdapter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    @SuppressWarnings("unchecked")
    public RateLimitDecision tryAcquire(String key, int maxRequests, Duration window) {
        long windowMillis = Math.max(window.toMillis(), 1000L);
        try {
            List<Number> result = redisTemplate.execute(
                    FIXED_WINDOW_SCRIPT,
                    List.of(KEY_PREFIX + key),
                    String.valueOf(windowMillis)
            );
            if (result == null || result.size() < 2) {
                return fallback.tryAcquire(key, maxRequests, window);
            }
            long current = result.get(0).longValue();
            long ttlMillis = result.get(1).longValue();
            long retryAfterSeconds = Math.max(1L, (long) Math.ceil(ttlMillis / 1000.0));
            if (current <= maxRequests) {
                return new RateLimitDecision(true, Math.max(0L, maxRequests - current), 0L);
            }
            return new RateLimitDecision(false, 0L, retryAfterSeconds);
        } catch (RuntimeException ex) {
            log.warn("Redis rate limiter unavailable, falling back to in-memory limiter: {}", ex.getMessage());
            return fallback.tryAcquire(key, maxRequests, window);
        }
    }
}
