package com.ttncrm.tenancy.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class MemberQueryRepository {

    public record MemberRow(
            UUID membershipId,
            UUID userId,
            String fullName,
            String email,
            String role,
            String status,
            Instant createdAt
    ) {}

    @PersistenceContext
    private EntityManager entityManager;

    @SuppressWarnings("unchecked")
    public List<MemberRow> findAllMembersInCurrentTenant() {
        List<Object[]> rows = entityManager
                .createNativeQuery(
                        "SELECT tm.id, tm.user_id, u.full_name, u.email, tm.role, tm.status, tm.created_at " +
                        "FROM tenant_memberships tm " +
                        "JOIN users u ON u.id = tm.user_id " +
                        "ORDER BY tm.created_at ASC"
                )
                .getResultList();

        return rows.stream()
                .map(r -> new MemberRow(
                        (UUID) r[0],
                        (UUID) r[1],
                        (String) r[2],
                        (String) r[3],
                        (String) r[4],
                        (String) r[5],
                        r[6] instanceof Timestamp ts ? ts.toInstant() : (Instant) r[6]
                ))
                .toList();
    }

    public boolean existsActiveMemberByEmail(UUID tenantId, String email) {
        Number count = (Number) entityManager
                .createNativeQuery(
                        "SELECT COUNT(*) FROM tenant_memberships tm " +
                        "JOIN users u ON u.id = tm.user_id " +
                        "WHERE tm.tenant_id = :tenantId AND LOWER(u.email) = LOWER(:email) AND tm.status = 'ACTIVE'"
                )
                .setParameter("tenantId", tenantId)
                .setParameter("email", email)
                .getSingleResult();
        return count.longValue() > 0;
    }
}
