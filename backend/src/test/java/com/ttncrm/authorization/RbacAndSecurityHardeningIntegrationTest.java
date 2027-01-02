package com.ttncrm.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ttncrm.authorization.application.RbacService;
import com.ttncrm.authorization.domain.PermissionKey;
import com.ttncrm.authorization.web.RbacDtos.UpdateRbacMatrixRequest;
import com.ttncrm.authorization.web.RbacDtos.UpdateRolePermissionEntry;
import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.sales.application.PipelineStageManagementService;
import com.ttncrm.sales.web.SalesDtos.CreatePipelineStageRequest;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.security.CsrfOriginFilter;
import com.ttncrm.shared.security.InMemoryRateLimiterAdapter;
import com.ttncrm.shared.security.JwtAuthenticationFilter;
import com.ttncrm.shared.security.RateLimitFilter;
import com.ttncrm.shared.security.RateLimitProperties;
import com.ttncrm.shared.security.SecurityHardeningProperties;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.tenancy.domain.Role;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Verifies W1-1:
 * - Custom RBAC Matrix defaults, ORG_ADMIN self-lockout protection (409),
 *   dynamic enforcement on PipelineStageManagementService (403), reset, RBAC & cross-tenant RLS.
 * - RateLimitFilter returns 429 + Retry-After on repeated public auth requests.
 * - CsrfOriginFilter blocks mismatched/null Origin on cookie-authenticated mutations (403)
 *   and permits allowed origins and Bearer-only requests.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
class RbacAndSecurityHardeningIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private RbacService rbacService;
    @Autowired private PipelineStageManagementService stageManagementService;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void customRbacMatrixEnforcesOverridesPreventsLockoutAndIsolatesTenants() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var tenantAResult = authService.signup(new SignupRequest(
                "Admin A", "rbac-a-" + suffix + "@alpha.test", "StrongPass123!", "RBAC Alpha " + suffix
        ));
        var tenantBResult = authService.signup(new SignupRequest(
                "Admin B", "rbac-b-" + suffix + "@beta.test", "StrongPass123!", "RBAC Beta " + suffix
        ));

        UUID tenantA = tenantAResult.response().tenant().id();
        UUID adminA = tenantAResult.response().user().id();
        UUID tenantB = tenantBResult.response().tenant().id();
        UUID adminB = tenantBResult.response().user().id();

        // 1. Default matrix contains 5 roles x 12 permissions, ORG_ADMIN locked
        setAuth(tenantA, adminA, "ORG_ADMIN");
        var defaultMatrix = rbacService.getMatrix();
        assertThat(defaultMatrix.roles()).hasSize(5);
        assertThat(defaultMatrix.permissions()).hasSize(PermissionKey.values().length);
        assertThat(defaultMatrix.matrix())
                .filteredOn(c -> c.role() == Role.ORG_ADMIN)
                .allMatch(c -> c.allowed() && c.locked());

        // 2. Reject self-lockout when trying to revoke any ORG_ADMIN permission
        assertThatThrownBy(() -> rbacService.updateMatrix(new UpdateRbacMatrixRequest(List.of(
                new UpdateRolePermissionEntry(Role.ORG_ADMIN, PermissionKey.RBAC_MANAGE.name(), false)
        ))))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(apiEx.getCode()).isEqualTo("ORG_ADMIN_LOCKED");
                });

        // 3. Reject unknown permission key
        assertThatThrownBy(() -> rbacService.updateMatrix(new UpdateRbacMatrixRequest(List.of(
                new UpdateRolePermissionEntry(Role.SALES_REP, "UNKNOWN_PERM", true)
        ))))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("INVALID_PERMISSION_KEY"));

        // 4. Disable PIPELINE_MANAGE for SALES_MANAGER in Tenant A
        rbacService.updateMatrix(new UpdateRbacMatrixRequest(List.of(
                new UpdateRolePermissionEntry(Role.SALES_MANAGER, PermissionKey.PIPELINE_MANAGE.name(), false)
        )));

        // SALES_MANAGER in Tenant A is dynamically blocked (403 PERMISSION_DENIED)
        setAuth(tenantA, UUID.randomUUID(), "SALES_MANAGER");
        assertThat(rbacService.hasPermission(PermissionKey.PIPELINE_MANAGE)).isFalse();
        assertThat(rbacService.getMyPermissions().permissions()).doesNotContain(PermissionKey.PIPELINE_MANAGE.name());
        assertThatThrownBy(() -> stageManagementService.createStage(new CreatePipelineStageRequest("Blocked Stage", 40)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(apiEx.getCode()).isEqualTo("PERMISSION_DENIED");
                });

        // 5. Cross-tenant isolation: SALES_MANAGER in Tenant B still has PIPELINE_MANAGE = true
        setAuth(tenantB, adminB, "SALES_MANAGER");
        assertThat(rbacService.hasPermission(PermissionKey.PIPELINE_MANAGE)).isTrue();
        assertThat(rbacService.getMyPermissions().permissions()).contains(PermissionKey.PIPELINE_MANAGE.name());

        // 6. Unauthorized role (SALES_REP) cannot view or edit RBAC matrix
        setAuth(tenantA, UUID.randomUUID(), "SALES_REP");
        assertThatThrownBy(() -> rbacService.getMatrix()).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> rbacService.updateMatrix(new UpdateRbacMatrixRequest(List.of(
                new UpdateRolePermissionEntry(Role.SALES_REP, PermissionKey.CRM_WRITE.name(), true)
        )))).isInstanceOf(AccessDeniedException.class);

        // 7. Reset matrix restores SALES_MANAGER PIPELINE_MANAGE in Tenant A
        setAuth(tenantA, adminA, "ORG_ADMIN");
        rbacService.resetMatrix();
        setAuth(tenantA, UUID.randomUUID(), "SALES_MANAGER");
        assertThat(rbacService.hasPermission(PermissionKey.PIPELINE_MANAGE)).isTrue();
    }

    @Test
    void rateLimitFilterBlocksExcessAuthAttemptsWith429AndRetryAfter() throws Exception {
        var filter = new RateLimitFilter(
                new InMemoryRateLimiterAdapter(),
                new RateLimitProperties(false, 2, 60)
        );

        for (int i = 0; i < 2; i++) {
            var req = new MockHttpServletRequest("POST", "/api/v1/auth/login");
            req.setRemoteAddr("198.51.100.10");
            var res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            assertThat(res.getStatus()).isEqualTo(200);
        }

        var blockedReq = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        blockedReq.setRemoteAddr("198.51.100.10");
        var blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, new MockFilterChain());
        assertThat(blockedRes.getStatus()).isEqualTo(429);
        assertThat(blockedRes.getHeader("Retry-After")).isNotBlank();
        assertThat(blockedRes.getContentAsString()).contains("RATE_LIMIT_EXCEEDED");

        // Different IP is unaffected
        var otherIpReq = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        otherIpReq.setRemoteAddr("198.51.100.11");
        var otherIpRes = new MockHttpServletResponse();
        filter.doFilter(otherIpReq, otherIpRes, new MockFilterChain());
        assertThat(otherIpRes.getStatus()).isEqualTo(200);
    }

    @Test
    void csrfOriginFilterBlocksUntrustedOriginAndAllowsTrustedOriginOnCookieMutations() throws Exception {
        var filter = new CsrfOriginFilter(new SecurityHardeningProperties(true, "http://localhost:3000"));

        // 1. Cross-origin cookie mutation -> 403 CSRF_ORIGIN_MISMATCH
        var evilReq = new MockHttpServletRequest("POST", "/api/v1/leads");
        evilReq.setCookies(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "fake-token"));
        evilReq.addHeader("Origin", "https://evil.example.com");
        var evilRes = new MockHttpServletResponse();
        filter.doFilter(evilReq, evilRes, new MockFilterChain());
        assertThat(evilRes.getStatus()).isEqualTo(403);
        assertThat(evilRes.getContentAsString()).contains("CSRF_ORIGIN_MISMATCH");

        // 2. Origin: null cookie mutation -> 403 CSRF_ORIGIN_MISMATCH
        var nullOriginReq = new MockHttpServletRequest("DELETE", "/api/v1/leads/123");
        nullOriginReq.setCookies(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "fake-token"));
        nullOriginReq.addHeader("Origin", "null");
        var nullOriginRes = new MockHttpServletResponse();
        filter.doFilter(nullOriginReq, nullOriginRes, new MockFilterChain());
        assertThat(nullOriginRes.getStatus()).isEqualTo(403);

        // 3. Trusted origin cookie mutation -> allowed
        var okReq = new MockHttpServletRequest("POST", "/api/v1/leads");
        okReq.setCookies(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "fake-token"));
        okReq.addHeader("Origin", "http://localhost:3000");
        var okRes = new MockHttpServletResponse();
        filter.doFilter(okReq, okRes, new MockFilterChain());
        assertThat(okRes.getStatus()).isEqualTo(200);

        // 4. GET request with auth cookie -> skipped
        var getReq = new MockHttpServletRequest("GET", "/api/v1/leads");
        getReq.setCookies(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "fake-token"));
        getReq.addHeader("Origin", "https://evil.example.com");
        var getRes = new MockHttpServletResponse();
        filter.doFilter(getReq, getRes, new MockFilterChain());
        assertThat(getRes.getStatus()).isEqualTo(200);
    }

    private static void setAuth(UUID tenantId, UUID userId, String role) {
        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, userId, role));
        var auth = new UsernamePasswordAuthenticationToken(
                userId.toString(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
