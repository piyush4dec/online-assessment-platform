package com.chalknboard.shared.infra;

/**
 * Marks the current execution as background work (schedulers, job handlers) so the routing
 * DataSource borrows from the background pool. Scoped binding: set at a background entry point
 * for exactly the extent of the work — never inherited by other threads, never leaking into
 * the next scheduled tick.
 */
public final class BackgroundRoute {

    private static final ScopedValue<Boolean> BACKGROUND = ScopedValue.newInstance();

    private BackgroundRoute() {
    }

    public static void run(Runnable work) {
        ScopedValue.where(BACKGROUND, Boolean.TRUE).run(work);
    }

    public static boolean isBackground() {
        return BACKGROUND.isBound() && Boolean.TRUE.equals(BACKGROUND.get());
    }
}
