package com.ttncrm.shared.security;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public record SecurityHardeningProperties(
        boolean csrfOriginCheckEnabled,
        String allowedOrigins
) {
    public Set<String> parsedAllowedOrigins() {
        if (allowedOrigins == null || allowedOrigins.isBlank()) {
            return Set.of("http://localhost:3000", "http://127.0.0.1:3000");
        }
        return Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(SecurityHardeningProperties::stripTrailingSlash)
                .collect(Collectors.toUnmodifiableSet());
    }

    public static String stripTrailingSlash(String value) {
        String result = value.trim().toLowerCase();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
