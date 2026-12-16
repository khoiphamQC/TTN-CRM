package com.ttncrm.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.JwtException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(
            new JwtProperties("test-only-jwt-secret-key-at-least-32-bytes-long", 900, 604800)
    );

    @Test
    void issuesAndParsesValidAccessToken() {
        var userId = UUID.randomUUID();
        var tenantId = UUID.randomUUID();

        String token = jwtService.issueAccessToken(userId, tenantId, "ORG_ADMIN");
        var principal = jwtService.parseAccessToken(token);

        assertThat(principal.userId()).isEqualTo(userId);
        assertThat(principal.tenantId()).isEqualTo(tenantId);
        assertThat(principal.role()).isEqualTo("ORG_ADMIN");
    }

    @Test
    void rejectsTamperedToken() {
        String token = jwtService.issueAccessToken(UUID.randomUUID(), UUID.randomUUID(), "SALES_REP");
        String tampered = token.substring(0, token.length() - 4) + "XXXX";

        assertThatThrownBy(() -> jwtService.parseAccessToken(tampered))
                .isInstanceOf(JwtException.class);
    }
}
