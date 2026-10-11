package com.chalknboard.shared.domain;

/**
 * Role vocabulary. Lives in the shared kernel because the security filters and the RoleGuard
 * need it without depending on the auth context. MVP2 roles are stubs (no endpoints yet).
 */
public enum UserRole {
    INSTITUTION_ADMIN,
    CANDIDATE,
    INVIGILATOR,
    SUPER_ADMIN
}
