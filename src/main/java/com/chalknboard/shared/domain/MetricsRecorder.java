package com.chalknboard.shared.domain;

/**
 * Framework-free counting engine for business events. Application services stay free of metrics
 * calls — a single AspectJ aspect ({@code BusinessMetricsAspect}, shared infra) observes their
 * public methods and records here; the Micrometer bridge ({@code MicrometerMetricsRecorder})
 * exposes the counters to Prometheus.
 *
 * <p>All methods are default no-ops so tests can pass lightweight fakes.
 * Cardinality rule: no tenant/exam/candidate ids as tags — aggregate only, drill down via logs.
 */
public interface MetricsRecorder {

    default void examCreated() {
    }

    default void examPublished() {
    }

    default void examPaused() {
    }

    default void examResumed() {
    }

    default void examForceClosed() {
    }

    default void examArchived() {
    }

    default void sessionStarted() {
    }

    default void sessionCompleted() {
    }

    default void sessionReconnected() {
    }

    default void answerSubmitted() {
    }

    default void recoveryApproved() {
    }

    default void resultsComputed(int sessions) {
    }

    default void invitationsSent(int count) {
    }

    default void loginFailed() {
    }

    default void passwordResetRequested() {
    }

    default void rateLimitRejected() {
    }

    default void emailSendFailed() {
    }

    default void jobEnqueueFailed() {
    }
}
