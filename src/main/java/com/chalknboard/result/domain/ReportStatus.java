package com.chalknboard.result.domain;

/** Lifecycle of an async report export. */
public enum ReportStatus {
    PENDING,
    RUNNING,
    READY,
    FAILED
}
