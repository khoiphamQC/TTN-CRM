package com.ttncrm.authorization.application;

import com.ttncrm.authorization.domain.PermissionKey;
import com.ttncrm.authorization.domain.TenantRolePermissionEntity;
import com.ttncrm.authorization.persistence.TenantRolePermissionRepository;
import com.ttncrm.authorization.web.RbacDtos.MyPermissionsResponse;
import com.ttncrm.authorization.web.RbacDtos.PermissionMetaResponse;
import com.ttncrm.authorization.web.RbacDtos.RbacMatrixResponse;
import com.ttncrm.authorization.web.RbacDtos.RolePermissionCell;
import com.ttncrm.authorization.web.RbacDtos.UpdateRbacMatrixRequest;
import com.ttncrm.authorization.web.RbacDtos.UpdateRolePermissionEntry;
import com.ttncrm.shared.audit.AuditLogService;
import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantContext;
import com.ttncrm.shared.tenancy.TenantContext.TenantPrincipal;
import com.ttncrm.tenancy.domain.Role;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RbacService {

    private final TenantRolePermissionRepository repository;
    private final AuditLogService auditLogService;

    public RbacService(
            TenantRolePermissionRepository repository,
            AuditLogService auditLogService
    ) {
        this.repository = repository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'SALES_MANAGER')")
    public RbacMatrixResponse getMatrix() {
        UUID tenantId = TenantContext.requireTenantId();
        return buildMatrixResponse(tenantId);
    }

    @Transactional(readOnly = true)
    public MyPermissionsResponse getMyPermissions() {
        TenantPrincipal principal = requirePrincipal();
        Role role = Role.valueOf(principal.role());
        if (role == Role.ORG_ADMIN) {
            List<String> all = Arrays.stream(PermissionKey.values()).map(Enum::name).toList();
            return new MyPermissionsResponse(role, all);
        }

        Map<String, Boolean> overrides = new HashMap<>();
        for (TenantRolePermissionEntity row : repository.findByTenantIdAndRole(principal.tenantId(), role)) {
            overrides.put(row.getPermissionKey(), row.isAllowed());
        }

        List<String> allowed = Arrays.stream(PermissionKey.values())
                .filter(key -> overrides.getOrDefault(key.name(), key.isDefaultAllowed(role)))
                .map(Enum::name)
                .toList();
        return new MyPermissionsResponse(role, allowed);
    }

    @Transactional(readOnly = true)
    public boolean hasPermission(PermissionKey key) {
        TenantPrincipal principal = requirePrincipal();
        Role role = Role.valueOf(principal.role());
        if (role == Role.ORG_ADMIN) {
            return true;
        }
        return repository.findByTenantIdAndRoleAndPermissionKey(principal.tenantId(), role, key.name())
                .map(TenantRolePermissionEntity::isAllowed)
                .orElseGet(() -> key.isDefaultAllowed(role));
    }

    @Transactional(readOnly = true)
    public void requirePermission(PermissionKey key) {
        if (!hasPermission(key)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "PERMISSION_DENIED",
                    "Bạn không có quyền thực hiện thao tác này (" + key.name() + ")"
            );
        }
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public RbacMatrixResponse updateMatrix(UpdateRbacMatrixRequest request) {
        TenantPrincipal principal = requirePrincipal();
        UUID tenantId = principal.tenantId();
        UUID actorId = principal.userId();

        for (UpdateRolePermissionEntry entry : request.entries()) {
            PermissionKey key = PermissionKey.fromCode(entry.permissionKey());
            if (key == null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_PERMISSION_KEY",
                        "Permission không hợp lệ: " + entry.permissionKey()
                );
            }
            if (entry.role() == Role.ORG_ADMIN && !entry.allowed()) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "ORG_ADMIN_LOCKED",
                        "Không thể gỡ quyền của vai trò ORG_ADMIN để tránh tự khóa quyền quản trị"
                );
            }
        }

        Map<String, TenantRolePermissionEntity> existingMap = new HashMap<>();
        for (TenantRolePermissionEntity row : repository.findByTenantId(tenantId)) {
            existingMap.put(cellKey(row.getRole(), row.getPermissionKey()), row);
        }

        int updatedCount = 0;
        for (UpdateRolePermissionEntry entry : request.entries()) {
            PermissionKey key = PermissionKey.fromCode(entry.permissionKey());
            if (key == null || entry.role() == Role.ORG_ADMIN) {
                continue;
            }
            String mapKey = cellKey(entry.role(), key.name());
            TenantRolePermissionEntity entity = existingMap.get(mapKey);
            if (entity == null) {
                entity = new TenantRolePermissionEntity(
                        UUID.randomUUID(),
                        tenantId,
                        entry.role(),
                        key.name(),
                        entry.allowed(),
                        actorId
                );
                existingMap.put(mapKey, entity);
            } else {
                entity.updateAllowed(entry.allowed(), actorId);
            }
            repository.save(entity);
            updatedCount++;
        }
        repository.flush();

        auditLogService.record(
                "RBAC_MATRIX_UPDATED",
                "RBAC_MATRIX",
                tenantId,
                Map.of("updatedEntries", updatedCount)
        );

        return buildMatrixResponse(tenantId);
    }

    @Transactional
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public RbacMatrixResponse resetMatrix() {
        TenantPrincipal principal = requirePrincipal();
        UUID tenantId = principal.tenantId();
        repository.deleteByTenantId(tenantId);
        repository.flush();

        auditLogService.record(
                "RBAC_MATRIX_RESET",
                "RBAC_MATRIX",
                tenantId,
                Map.of("resetToDefaults", true)
        );

        return buildMatrixResponse(tenantId);
    }

    private RbacMatrixResponse buildMatrixResponse(UUID tenantId) {
        Map<String, Boolean> overrides = new HashMap<>();
        for (TenantRolePermissionEntity row : repository.findByTenantId(tenantId)) {
            overrides.put(cellKey(row.getRole(), row.getPermissionKey()), row.isAllowed());
        }

        List<Role> roles = List.of(Role.values());
        List<PermissionMetaResponse> permissions = Arrays.stream(PermissionKey.values())
                .map(k -> new PermissionMetaResponse(k.name(), k.category(), k.description()))
                .toList();

        List<RolePermissionCell> matrix = new ArrayList<>(roles.size() * permissions.size());
        for (PermissionKey key : PermissionKey.values()) {
            for (Role role : roles) {
                boolean locked = role == Role.ORG_ADMIN;
                boolean allowed = locked || overrides.getOrDefault(cellKey(role, key.name()), key.isDefaultAllowed(role));
                matrix.add(new RolePermissionCell(role, key.name(), allowed, locked));
            }
        }
        return new RbacMatrixResponse(roles, permissions, matrix);
    }

    private static String cellKey(Role role, String permissionKey) {
        return role.name() + "::" + permissionKey;
    }

    private static TenantPrincipal requirePrincipal() {
        return TenantContext.get()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
    }
}
