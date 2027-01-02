package com.ttncrm.identity.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.web.AuthDtos.AuthResponse;
import com.ttncrm.identity.web.AuthDtos.TenantSummary;
import com.ttncrm.identity.web.AuthDtos.UserSummary;
import com.ttncrm.shared.config.SecurityConfig;
import com.ttncrm.shared.security.CookieProperties;
import com.ttncrm.shared.security.CsrfOriginFilter;
import com.ttncrm.shared.security.InMemoryRateLimiterAdapter;
import com.ttncrm.shared.security.JwtAuthenticationFilter;
import com.ttncrm.shared.security.JwtProperties;
import com.ttncrm.shared.security.JwtService;
import com.ttncrm.shared.security.RateLimitFilter;
import com.ttncrm.shared.security.RateLimitProperties;
import com.ttncrm.shared.security.SecurityHardeningProperties;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RateLimitFilter.class,
        CsrfOriginFilter.class,
        InMemoryRateLimiterAdapter.class,
        JwtService.class,
        AuthCookieWriter.class
})
@EnableConfigurationProperties({
        JwtProperties.class,
        CookieProperties.class,
        RateLimitProperties.class,
        SecurityHardeningProperties.class
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @Test
    void meReturnsUnauthorizedWhenNoCookieProvided() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void signupReturnsCreatedAndSetsHttpOnlyCookies() throws Exception {
        var userId = UUID.randomUUID();
        var tenantId = UUID.randomUUID();
        var response = new AuthResponse(
                new UserSummary(userId, "Nguyen Van A", "admin@alpha.com"),
                new TenantSummary(tenantId, "Alpha Software", "alpha-software"),
                "ORG_ADMIN"
        );
        when(authService.signup(any())).thenReturn(
                new AuthService.AuthSessionResult(response, "access-jwt-value", "refresh-token-value")
        );

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Nguyen Van A",
                                  "email": "admin@alpha.com",
                                  "password": "StrongPass123!",
                                  "organizationName": "Alpha Software"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ORG_ADMIN"))
                .andExpect(jsonPath("$.tenant.slug").value("alpha-software"))
                .andExpect(cookie().value("ttncrm_access_token", "access-jwt-value"))
                .andExpect(cookie().httpOnly("ttncrm_access_token", true))
                .andExpect(cookie().value("ttncrm_refresh_token", "refresh-token-value"))
                .andExpect(cookie().httpOnly("ttncrm_refresh_token", true));
    }
}
