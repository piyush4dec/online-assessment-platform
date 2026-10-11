package com.chalknboard.session.domain;

/**
 * Lifecycle of a candidate's attempt at an exam. {@code NOT_STARTED} exists because the database
 * column defaults to it, but the aggregate is only ever created in {@code IN_PROGRESS}.
 */
public enum SessionStatus {
    NOT_STARTED,
    IN_PROGRESS,
    DISCONNECTED,
    COMPLETED,
    LOCKED
}
