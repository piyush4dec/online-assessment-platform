package com.chalknboard.shared.domain;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.jspecify.annotations.Nullable;

/**
 * Scoped holder for the institution (tenant) of the current request. The binding is immutable
 * and lives exactly for the dynamic extent of {@link #runAs} — set at a driving-adapter entry
 * point (e.g. {@code TenantFilter}), visible to everything downstream on the same thread
 * (virtual threads included), gone when the scope exits. No manual clearing, nothing to leak
 * into the next request, and child threads never inherit it.
 *
 * <p>Logs ({@code MDC}) intentionally stay out of here: SLF4J's MDC is ThreadLocal-based and
 * managed alongside this binding by the filters.
 */
public final class TenantContext {

    private static final ScopedValue<UUID> CURRENT = ScopedValue.newInstance();

    /** Work run inside a tenant scope; may throw anything, checked included. */
    @FunctionalInterface
    public interface ScopedAction {
        void run() throws Exception;
    }

    private TenantContext() {
    }

    /**
     * Binds {@code institutionId} for the dynamic extent of {@code action}. Checked exceptions
     * propagate unwrapped (sneaky throw), so callers see exactly what the action threw.
     */
    public static void runAs(UUID institutionId, ScopedAction action) {
        callAs(institutionId, () -> {
            action.run();
            return null;
        });
    }

    /** Variant of {@link #runAs} for actions with a return value. */
    public static <T> T callAs(UUID institutionId, Callable<T> action) {
        Objects.requireNonNull(institutionId);
        Objects.requireNonNull(action);
        try {
            return ScopedValue.where(CURRENT, institutionId).call(action::call);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Exception e) {
            return sneakyThrow(e);
        }
    }

    public static @Nullable UUID get() {
        return CURRENT.isBound() ? CURRENT.get() : null;
    }

    public static UUID require() {
        if (!CURRENT.isBound()) {
            throw new IllegalStateException("TenantContext not set for this scope");
        }
        return CURRENT.get();
    }

    @SuppressWarnings("unchecked")
    private static <T, E extends Throwable> T sneakyThrow(Throwable t) throws E {
        throw (E) t;
    }
}
