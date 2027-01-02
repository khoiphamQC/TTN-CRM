package com.ttncrm.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Defense-in-depth CSRF check for cookie-authenticated mutating API requests.
 * Blocks cross-origin POST/PUT/PATCH/DELETE requests carrying auth cookies when Origin/Referer
 * does not match the configured allow-list or request origin.
 */
@Component
public class CsrfOriginFilter extends OncePerRequestFilter {

    private static final Set<String> MUTATING_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final SecurityHardeningProperties properties;

    public CsrfOriginFilter(SecurityHardeningProperties properties) {
        this.properties = properties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!properties.csrfOriginCheckEnabled()) {
            return true;
        }
        String method = request.getMethod();
        if (method == null || !MUTATING_METHODS.contains(method.toUpperCase())) {
            return true;
        }
        return !hasAuthCookie(request);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String candidateOrigin = resolveOrigin(request);
        if (candidateOrigin != null && !isAllowedOrigin(candidateOrigin, request)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(
                    "{\"status\":403,\"code\":\"CSRF_ORIGIN_MISMATCH\",\"message\":\"Request origin is not allowed\"}"
            );
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static boolean hasAuthCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return false;
        }
        for (Cookie cookie : cookies) {
            String name = cookie.getName();
            if ((JwtAuthenticationFilter.ACCESS_COOKIE_NAME.equals(name)
                    || JwtAuthenticationFilter.REFRESH_COOKIE_NAME.equals(name))
                    && cookie.getValue() != null
                    && !cookie.getValue().isBlank()) {
                return true;
            }
        }
        return false;
    }

    private static String resolveOrigin(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin != null && !origin.isBlank()) {
            return origin.trim();
        }
        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            return referer.trim();
        }
        return null;
    }

    private boolean isAllowedOrigin(String rawHeader, HttpServletRequest request) {
        if ("null".equalsIgnoreCase(rawHeader)) {
            return false;
        }
        String normalized = extractOrigin(rawHeader);
        if (normalized == null) {
            return false;
        }
        if (properties.parsedAllowedOrigins().contains(normalized)) {
            return true;
        }
        String selfOrigin = buildSelfOrigin(request);
        return normalized.equals(selfOrigin);
    }

    private static String extractOrigin(String rawValue) {
        try {
            URI uri = URI.create(rawValue);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) {
                return null;
            }
            int port = uri.getPort();
            boolean defaultPort = (port == -1)
                    || ("http".equalsIgnoreCase(scheme) && port == 80)
                    || ("https".equalsIgnoreCase(scheme) && port == 443);
            String origin = scheme + "://" + host + (defaultPort ? "" : ":" + port);
            return SecurityHardeningProperties.stripTrailingSlash(origin);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String buildSelfOrigin(HttpServletRequest request) {
        String scheme = request.getScheme();
        String host = request.getServerName();
        int port = request.getServerPort();
        if (scheme == null || host == null) {
            return "";
        }
        boolean defaultPort = ("http".equalsIgnoreCase(scheme) && port == 80)
                || ("https".equalsIgnoreCase(scheme) && port == 443);
        return SecurityHardeningProperties.stripTrailingSlash(
                scheme + "://" + host + (defaultPort ? "" : ":" + port)
        );
    }
}
