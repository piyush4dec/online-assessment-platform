package com.chalknboard.session.domain;

/** Session's view of an exam's lifecycle state (mirrors the exam context without importing it). */
public enum ExamRunState {
    DRAFT,
    PUBLISHED,
    SCHEDULED,
    LIVE,
    PAUSED,
    COMPLETED,
    ARCHIVED
}
