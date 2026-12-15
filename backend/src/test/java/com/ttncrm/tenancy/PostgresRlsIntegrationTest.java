package com.ttncrm.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import com.ttncrm.identity.application.AuthService;
import com.ttncrm.identity.web.AuthDtos.LoginRequest;
import com.ttncrm.identity.web.AuthDtos.SignupRequest;
import com.ttncrm.sales.persistence.PipelineStageRepository;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantRlsService;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Verifies real PostgreSQL Row-Level Security (TC001, TC005, TC007, TC008)
 * with HikariCP maximumPoolSize=1 to prove zero cross-tenant connection leak.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TTNCRM_IT_ENABLED", matches = "true")
@TestPropertySource(properties = {
        "spring.datasource.hikari.maximum-pool-size=1",
        "spring.datasource.hikari.minimum-idle=1"
})
class PostgresRlsIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private PipelineStageRepository stageRepository;
    @Autowired private TenantRlsService tenantRlsService;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanupContext() {
        TenantContext.clear();
    }

    @Test
    void enforcesFailClosedRlsAndPreventsCrossTenantAndPoolLeak() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var tenantAResult = authService.signup(new SignupRequest(
                "Admin A", "admin-a-" + suffix + "@alpha.test", "StrongPass123!", "Alpha " + suffix
        ));
        var tenantBResult = authService.signup(new SignupRequest(
                "Admin B", "admin-b-" + suffix + "@beta.test", "StrongPass123!", "Beta " + suffix
        ));

        UUID tenantAId = tenantAResult.response().tenant().id();
        UUID tenantBId = tenantBResult.response().tenant().id();

        // TC007: Fail-closed when app.current_tenant_id is NOT set
        Integer failClosedCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pipeline_stages", Integer.class
        );
        assertThat(failClosedCount).isZero();

        // TC001 + TC005: Tenant A sees only its own 6 stages
        TenantContext.set(new TenantContext.TenantPrincipal(tenantAId, tenantAResult.response().user().id(), "ORG_ADMIN"));
        var stagesForA = transactionTemplate.execute(status -> {
            tenantRlsService.bindTenantToTransaction(tenantAId);
            return stageRepository.findAllByOrderByPositionAsc();
        });
        assertThat(stagesForA).hasSize(6);
        assertThat(stagesForA).allMatch(s -> s.getTenantId().equals(tenantAId));
        TenantContext.clear();

        // TC008: Immediately reuse the single pooled connection for Tenant B -> zero leak from Tenant A
        TenantContext.set(new TenantContext.TenantPrincipal(tenantBId, tenantBResult.response().user().id(), "ORG_ADMIN"));
        var stagesForB = transactionTemplate.execute(status -> {
            tenantRlsService.bindTenantToTransaction(tenantBId);
            return stageRepository.findAllByOrderByPositionAsc();
        });
        assertThat(stagesForB).hasSize(6);
        assertThat(stagesForB).allMatch(s -> s.getTenantId().equals(tenantBId));
        TenantContext.clear();

        // TC002 / Login lookup via SECURITY DEFINER function
        var loginA = authService.login(new LoginRequest("admin-a-" + suffix + "@alpha.test", "StrongPass123!"));
        assertThat(loginA.response().tenant().id()).isEqualTo(tenantAId);
    }
}
