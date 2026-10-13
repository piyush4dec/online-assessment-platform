package com.chalknboard.shared.domain;

/**
 * Framework-free port for business-event counters. Lives in the domain so application services can
 * record funnel events without depending on Micrometer; the implementation
 * ({@code MicrometerMetricsRecorder}, shared infra) bridges to the registry.
 *
 * <p>All methods are default no-ops so unit tests can pass {@code new MetricsRecorder() {}}.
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
