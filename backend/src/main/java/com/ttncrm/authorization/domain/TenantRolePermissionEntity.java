package com.ttncrm.authorization.domain;

import com.ttncrm.tenancy.domain.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tenant_role_permissions")
public class TenantRolePermissionEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Role role;

    @Column(name = "permission_key", nullable = false, length = 64)
    private String permissionKey;

    @Column(nullable = false)
    private boolean allowed;

    @Column(name = "updated_by", nullable = false)
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TenantRolePermissionEntity() {}

    public TenantRolePermissionEntity(
            UUID id,
            UUID tenantId,
            Role role,
            String permissionKey,
            boolean allowed,
            UUID updatedBy
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.tenantId = tenantId;
        this.role = role;
        this.permissionKey = permissionKey;
        this.allowed = allowed;
        this.updatedBy = updatedBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateAllowed(boolean allowed, UUID updatedBy) {
        this.allowed = allowed;
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public Role getRole() {
        return role;
    }

    public String getPermissionKey() {
        return permissionKey;
    }

    public boolean isAllowed() {
        return allowed;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
