package com.ttncrm.tenancy.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class InvitationLookupRepository {

    public record ResolvedInvitation(
            UUID id,
            UUID tenantId,
            String tenantName,
            String tenantSlug,
            String email,
            String role,
            Instant expiresAt,
            Instant acceptedAt
    ) {}

    @PersistenceContext
    private EntityManager entityManager;

    @SuppressWarnings("unchecked")
    public Optional<ResolvedInvitation> findByTokenHash(String tokenHash) {
        List<Object[]> rows = entityManager
                .createNativeQuery(
                        "SELECT id, tenant_id, tenant_name, tenant_slug, email, role, expires_at, accepted_at " +
                        "FROM resolve_invitation_by_token_hash(:tokenHash)"
                )
                .setParameter("tokenHash", tokenHash)
                .getResultList();

        if (rows.isEmpty()) {
            return Optional.empty();
        }
        Object[] row = rows.getFirst();
        return Optional.of(new ResolvedInvitation(
                (UUID) row[0],
                (UUID) row[1],
                (String) row[2],
                (String) row[3],
                (String) row[4],
                (String) row[5],
                toInstant(row[6]),
                toInstant(row[7])
        ));
    }

    private static Instant toInstant(Object val) {
        if (val == null) {
            return null;
        }
        if (val instanceof Instant inst) {
            return inst;
        }
        if (val instanceof Timestamp ts) {
            return ts.toInstant();
        }
        return Instant.parse(val.toString());
    }
}
