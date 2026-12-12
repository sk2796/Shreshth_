package com.shreshth.erp.tenant;

import org.slf4j.MDC;

import java.util.Optional;
import java.util.UUID;

/**
 * Holds the authenticated tenant UUID for the current request/execution thread.
 * Populated exclusively from verified JWT claims (or explicit system/seed scopes).
 */
public final class TenantContext {

    public static final String MDC_TENANT_KEY = "tenantId";
    private static final ThreadLocal<UUID> CURRENT_TENANT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setTenantId(UUID tenantId) {
        if (tenantId == null) {
            clear();
            return;
        }
        CURRENT_TENANT.set(tenantId);
        MDC.put(MDC_TENANT_KEY, tenantId.toString());
    }

    public static Optional<UUID> getCurrentTenantId() {
        return Optional.ofNullable(CURRENT_TENANT.get());
    }

    public static UUID getRequiredTenantId() {
        UUID id = CURRENT_TENANT.get();
        if (id == null) {
            throw new IllegalStateException("TenantContext has not been initialized for this request");
        }
        return id;
    }

    public static void clear() {
        CURRENT_TENANT.remove();
        MDC.remove(MDC_TENANT_KEY);
    }
}
