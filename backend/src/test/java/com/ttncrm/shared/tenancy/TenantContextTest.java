package com.ttncrm.shared.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TenantContextTest {

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void setsAndClearsTenantPrincipal() {
        var tenantId = UUID.randomUUID();
        var userId = UUID.randomUUID();

        TenantContext.set(new TenantContext.TenantPrincipal(tenantId, userId, "ORG_ADMIN"));

        assertThat(TenantContext.requireTenantId()).isEqualTo(tenantId);
        assertThat(TenantContext.get()).isPresent();

        TenantContext.clear();
        assertThat(TenantContext.get()).isEmpty();
    }

    @Test
    void throwsWhenTenantContextMissing() {
        assertThatThrownBy(TenantContext::requireTenantId)
                .isInstanceOf(IllegalStateException.class);
    }
}
