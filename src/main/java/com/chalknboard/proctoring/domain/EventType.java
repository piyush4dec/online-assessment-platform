package com.chalknboard.proctoring.domain;

/** The proctoring and lifecycle events written to the immutable activity log. */
public enum EventType {
    EXAM_STARTED,
    ANSWER_SUBMITTED,
    AUTO_SUBMITTED,
    DISCONNECTED,
    RECONNECTED,
    EXAM_PAUSED_BY_ADMIN,
    EXAM_RESUMED_BY_ADMIN,
    EXAM_FORCE_CLOSED,
    FULLSCREEN_EXITED,
    TAB_SWITCH_DETECTED,
    DEVTOOLS_OPENED,
    RECOVERY_REQUESTED,
    RECOVERY_APPROVED
}
