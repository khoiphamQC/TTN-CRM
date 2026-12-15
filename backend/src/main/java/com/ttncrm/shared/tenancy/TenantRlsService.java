package com.ttncrm.shared.tenancy;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Binds the current tenant ID into the active PostgreSQL transaction via SET LOCAL
 * (set_config with is_local = true) so Row-Level Security enforces tenant isolation
 * without leaking state across HikariCP connections.
 */
@Service
public class TenantRlsService {

    @PersistenceContext
    private EntityManager entityManager;

    public void bindTenantToTransaction(UUID tenantId) {
        entityManager
                .createNativeQuery("SELECT set_config('app.current_tenant_id', :tenantId, true)")
                .setParameter("tenantId", tenantId.toString())
                .getSingleResult();
    }
}
