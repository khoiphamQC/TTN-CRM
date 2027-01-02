package com.ttncrm.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiterPort rateLimiter;
    private final RateLimitProperties properties;

    public RateLimitFilter(RateLimiterPort rateLimiter, RateLimitProperties properties) {
        this.rateLimiter = rateLimiter;
        this.properties = properties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        if ("POST".equalsIgnoreCase(method) && (
                "/api/v1/auth/login".equals(path)
                        || "/api/v1/auth/signup".equals(path)
                        || "/api/v1/invitations/accept".equals(path))) {
            return false;
        }
        return !("GET".equalsIgnoreCase(method) && "/api/v1/invitations/preview".equals(path));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String clientIp = request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
        String key = request.getMethod() + ":" + request.getRequestURI() + ":" + clientIp;
        int maxRequests = properties.effectiveAuthMaxRequests();
        Duration window = Duration.ofSeconds(properties.effectiveAuthWindowSeconds());

        RateLimiterPort.RateLimitDecision decision = rateLimiter.tryAcquire(key, maxRequests, window);
        response.setHeader("X-RateLimit-Limit", String.valueOf(maxRequests));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(decision.remaining()));

        if (!decision.allowed()) {
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(decision.retryAfterSeconds()));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(
                    "{\"status\":429,\"code\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many requests. Please try again later.\"}"
            );
            return;
        }
        filterChain.doFilter(request, response);
    }
}
