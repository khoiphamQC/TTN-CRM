package com.ttncrm.shared.tenancy;

import java.util.Optional;
import java.util.UUID;

/**
 * Holds the authenticated tenant and actor context for the current execution thread.
 * Must always be cleared in a finally block at the end of request or async task execution.
 */
public final class TenantContext {

    public record TenantPrincipal(UUID tenantId, UUID userId, String role) {}

    private static final ThreadLocal<TenantPrincipal> CURRENT = new ThreadLocal<>();

    private TenantContext() {}

    public static void set(TenantPrincipal principal) {
        CURRENT.set(principal);
    }

    public static Optional<TenantPrincipal> get() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static UUID requireTenantId() {
        return get()
                .map(TenantPrincipal::tenantId)
                .orElseThrow(() -> new IllegalStateException("Tenant context is not set"));
    }

    public static void clear() {
        CURRENT.remove();
    }
}
