package com.ttncrm.identity.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class LoginMembershipLookupRepository {

    public record ActiveMembership(UUID tenantId, String tenantName, String tenantSlug, String role) {}

    @PersistenceContext
    private EntityManager entityManager;

    @SuppressWarnings("unchecked")
    public List<ActiveMembership> findAllMemberships(UUID userId) {
        List<Object[]> rows = entityManager
                .createNativeQuery("SELECT tenant_id, tenant_name, tenant_slug, role FROM resolve_user_login_memberships(:userId)")
                .setParameter("userId", userId)
                .getResultList();

        return rows.stream()
                .map(row -> new ActiveMembership((UUID) row[0], (String) row[1], (String) row[2], (String) row[3]))
                .toList();
    }

    public Optional<ActiveMembership> findPrimaryMembership(UUID userId) {
        return findAllMemberships(userId).stream().findFirst();
    }

    public Optional<ActiveMembership> findMembershipInTenant(UUID userId, UUID tenantId) {
        return findAllMemberships(userId).stream()
                .filter(m -> m.tenantId().equals(tenantId))
                .findFirst();
    }
}
