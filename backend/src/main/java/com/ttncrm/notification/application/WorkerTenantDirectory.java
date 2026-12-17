package com.ttncrm.notification.application;

import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class WorkerTenantDirectory {

    private final EntityManager entityManager;

    WorkerTenantDirectory(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @SuppressWarnings("unchecked")
    List<UUID> listActiveTenantIds() {
        List<Object[]> rows = entityManager
                .createNativeQuery("SELECT id, name FROM list_tenant_ids_for_worker()")
                .getResultList();
        return rows.stream()
                .map(r -> UUID.fromString(r[0].toString()))
                .toList();
    }
}
