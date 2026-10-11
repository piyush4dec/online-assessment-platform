package com.chalknboard.shared.domain;

/** JWT claim names and token types. The single source of truth shared by issuers and verifiers. */
public final class TokenClaims {

    public static final String ROLE = "role";
    public static final String TENANT = "tid";
    public static final String EXAM = "eid";
    public static final String SESSION = "sid";
    public static final String TYPE = "typ";

    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_EXAM = "exam";
    public static final String TYPE_INVITE = "invite";

    private TokenClaims() {
    }
}
