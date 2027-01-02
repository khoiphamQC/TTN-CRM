package com.ttncrm.authorization.web;

import com.ttncrm.tenancy.domain.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public final class RbacDtos {

    private RbacDtos() {}

    public record PermissionMetaResponse(
            String key,
            String category,
            String description
    ) {}

    public record RolePermissionCell(
            Role role,
            String permissionKey,
            boolean allowed,
            boolean locked
    ) {}

    public record RbacMatrixResponse(
            List<Role> roles,
            List<PermissionMetaResponse> permissions,
            List<RolePermissionCell> matrix
    ) {}

    public record MyPermissionsResponse(
            Role role,
            List<String> permissions
    ) {}

    public record UpdateRolePermissionEntry(
            @NotNull Role role,
            @NotBlank String permissionKey,
            boolean allowed
    ) {}

    public record UpdateRbacMatrixRequest(
            @NotEmpty @Valid List<UpdateRolePermissionEntry> entries
    ) {}
}
