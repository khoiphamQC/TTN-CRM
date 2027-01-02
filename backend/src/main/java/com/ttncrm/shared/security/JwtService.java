package com.ttncrm.shared.security;

import com.ttncrm.shared.tenancy.TenantContext;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long accessTtlSeconds;

    public JwtService(JwtProperties properties) {
        this(properties, false, false);
    }

    @Autowired
    public JwtService(JwtProperties properties, CookieProperties cookieProperties, Environment environment) {
        this(
                properties,
                cookieProperties.secure(),
                Arrays.stream(environment.getActiveProfiles())
                        .anyMatch(p -> "prod".equalsIgnoreCase(p) || "production".equalsIgnoreCase(p))
        );
    }

    private JwtService(JwtProperties properties, boolean secureCookie, boolean prodProfile) {
        String secret = properties.secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("TTNCRM_JWT_SECRET must be at least 32 bytes long");
        }
        String lower = secret.toLowerCase(Locale.ROOT);
        if ((prodProfile || secureCookie)
                && (lower.contains("dev-only") || lower.contains("change-in-production"))) {
            throw new IllegalStateException(
                    "Refusing to start with default dev JWT secret when production profile or secure cookies are enabled"
            );
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtlSeconds = properties.accessTtlSeconds();
    }

    public String issueAccessToken(UUID userId, UUID tenantId, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId.toString())
                .claim("tid", tenantId.toString())
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(accessTtlSeconds)))
                .signWith(signingKey)
                .compact();
    }

    public TenantContext.TenantPrincipal parseAccessToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        UUID userId = UUID.fromString(claims.getSubject());
        UUID tenantId = UUID.fromString(claims.get("tid", String.class));
        String role = claims.get("role", String.class);
        return new TenantContext.TenantPrincipal(tenantId, userId, role);
    }
}
