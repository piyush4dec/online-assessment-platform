package com.chalknboard.session.domain;

/** Why a session was submitted. */
public enum SubmitReason {
    CANDIDATE,
    TIMER_EXPIRED,
    FORCE_CLOSE,
    AUTO_SUBMIT
}
