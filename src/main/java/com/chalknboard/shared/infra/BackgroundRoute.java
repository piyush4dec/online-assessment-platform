package com.chalknboard.shared.infra;

/**
 * Marks the current thread as background work (schedulers, job handlers) so the routing
 * DataSource borrows from the background pool instead of the request pools. Set only at
 * background entry points ({@code ExamSchedulerAdapter}, {@code JobStreamDispatcher}); request
 * threads never set it and default to the write/read pools.
 */
public final class BackgroundRoute {

    private static final ThreadLocal<Boolean> BACKGROUND = new ThreadLocal<>();

    private BackgroundRoute() {
    }

    public static void run(Runnable work) {
        BACKGROUND.set(Boolean.TRUE);
        try {
            work.run();
        } finally {
            BACKGROUND.remove();
        }
    }

    public static boolean isBackground() {
        return Boolean.TRUE.equals(BACKGROUND.get());
    }
}
