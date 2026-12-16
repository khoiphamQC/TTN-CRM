package com.ttncrm.tenancy.persistence;

import com.ttncrm.tenancy.domain.Role;
import com.ttncrm.tenancy.domain.TenantMembershipEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantMembershipRepository extends JpaRepository<TenantMembershipEntity, UUID> {
    long countByTenantIdAndRoleAndStatus(UUID tenantId, Role role, String status);
    Optional<TenantMembershipEntity> findByIdAndTenantId(UUID id, UUID tenantId);
    boolean existsByTenantIdAndUserIdAndStatus(UUID tenantId, UUID userId, String status);
}
