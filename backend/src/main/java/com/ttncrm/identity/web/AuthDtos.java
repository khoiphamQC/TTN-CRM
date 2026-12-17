package com.ttncrm.identity.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {}

    public record SignupRequest(
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(min = 2, max = 150) String organizationName
    ) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record UserSummary(UUID id, String fullName, String email) {}

    public record TenantSummary(UUID id, String name, String slug) {}

    public record AuthResponse(UserSummary user, TenantSummary tenant, String role) {}

    public record OrganizationMembershipResponse(
            UUID tenantId,
            String tenantName,
            String tenantSlug,
            String role,
            boolean current
    ) {}

    public record SwitchTenantRequest(@NotNull UUID tenantId) {}
}
