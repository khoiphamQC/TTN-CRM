package com.ttncrm.shared.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ttncrm.shared.config.SecurityConfig;
import com.ttncrm.shared.security.CsrfOriginFilter;
import com.ttncrm.shared.security.InMemoryRateLimiterAdapter;
import com.ttncrm.shared.security.JwtAuthenticationFilter;
import com.ttncrm.shared.security.JwtService;
import com.ttncrm.shared.security.RateLimitFilter;
import com.ttncrm.shared.security.RateLimitProperties;
import com.ttncrm.shared.security.SecurityHardeningProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HealthController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        RateLimitFilter.class,
        CsrfOriginFilter.class,
        InMemoryRateLimiterAdapter.class
})
@EnableConfigurationProperties({RateLimitProperties.class, SecurityHardeningProperties.class})
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void healthEndpointIsPublicAndReturnsUp() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("ttncrm-backend"));
    }
}
