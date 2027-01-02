package com.ttncrm.authorization.persistence;

import com.ttncrm.authorization.domain.TenantRolePermissionEntity;
import com.ttncrm.tenancy.domain.Role;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantRolePermissionRepository extends JpaRepository<TenantRolePermissionEntity, UUID> {

    List<TenantRolePermissionEntity> findByTenantId(UUID tenantId);

    List<TenantRolePermissionEntity> findByTenantIdAndRole(UUID tenantId, Role role);

    Optional<TenantRolePermissionEntity> findByTenantIdAndRoleAndPermissionKey(
            UUID tenantId,
            Role role,
            String permissionKey
    );

    void deleteByTenantId(UUID tenantId);
}
