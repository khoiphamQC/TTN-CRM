package com.ttncrm.tenancy.application;

import com.ttncrm.shared.exception.ApiException;
import com.ttncrm.shared.tenancy.TenantRlsService;
import com.ttncrm.tenancy.domain.Role;
import com.ttncrm.tenancy.domain.TenantEntity;
import com.ttncrm.tenancy.domain.TenantMembershipEntity;
import com.ttncrm.tenancy.persistence.TenantMembershipRepository;
import com.ttncrm.tenancy.persistence.TenantRepository;
import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantProvisioningService {

    public record TenantInfo(UUID id, String name, String slug) {}

    private final TenantRepository tenantRepository;
    private final TenantMembershipRepository membershipRepository;
    private final TenantRlsService tenantRlsService;

    public TenantProvisioningService(
            TenantRepository tenantRepository,
            TenantMembershipRepository membershipRepository,
            TenantRlsService tenantRlsService
    ) {
        this.tenantRepository = tenantRepository;
        this.membershipRepository = membershipRepository;
        this.tenantRlsService = tenantRlsService;
    }

    @Transactional
    public TenantInfo createOrganizationWithOwner(String organizationName, UUID ownerUserId) {
        UUID tenantId = UUID.randomUUID();
        String slug = generateUniqueSlug(organizationName);

        TenantEntity tenant = tenantRepository.save(new TenantEntity(tenantId, organizationName.trim(), slug));

        // Bind new tenant into PostgreSQL RLS before writing tenant-scoped tables
        tenantRlsService.bindTenantToTransaction(tenant.getId());

        membershipRepository.save(new TenantMembershipEntity(
                UUID.randomUUID(),
                tenant.getId(),
                ownerUserId,
                Role.ORG_ADMIN
        ));

        return new TenantInfo(tenant.getId(), tenant.getName(), tenant.getSlug());
    }

    @Transactional
    public void addMemberToTenant(UUID tenantId, UUID userId, Role role) {
        if (membershipRepository.existsByTenantIdAndUserIdAndStatus(tenantId, userId, "ACTIVE")) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_MEMBER", "User is already a member of this organization");
        }
        membershipRepository.save(new TenantMembershipEntity(
                UUID.randomUUID(),
                tenantId,
                userId,
                role
        ));
    }

    @Transactional(readOnly = true)
    public TenantInfo requireActiveTenant(UUID tenantId) {
        TenantEntity tenant = tenantRepository.findById(tenantId)
                .filter(t -> "ACTIVE".equals(t.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "TENANT_INACTIVE", "Organization is not active"));
        return new TenantInfo(tenant.getId(), tenant.getName(), tenant.getSlug());
    }

    private String generateUniqueSlug(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        String base = normalized.isBlank() ? "org" : normalized;
        if (base.length() > 48) {
            base = base.substring(0, 48);
        }
        String candidate = base;
        int suffix = 1;
        while (tenantRepository.existsBySlug(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }
}
