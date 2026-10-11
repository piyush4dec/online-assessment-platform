package com.chalknboard.shared.domain;

import java.util.UUID;

/** ThreadLocal holder for the institution (tenant) of the current request. */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(UUID institutionId) {
        CURRENT.set(institutionId);
    }

    public static UUID get() {
        return CURRENT.get();
    }

    public static UUID require() {
        UUID id = CURRENT.get();
        if (id == null) {
            throw new IllegalStateException("TenantContext not set on this thread");
        }
        return id;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
