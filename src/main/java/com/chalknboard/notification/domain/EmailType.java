package com.chalknboard.notification.domain;

/** The transactional emails the platform sends. Selects the rendering template. */
public enum EmailType {
    INVITATION,
    REMINDER,
    RECOVERY,
    PASSWORD_RESET,
    FORCE_CLOSE
}
