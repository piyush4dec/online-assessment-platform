package com.chalknboard.shared.domain;

/**
 * Outbound port used by the JWT filter. Implemented by the auth context (signature check,
 * expiry, revocation list). Throws BusinessRuleException with TOKEN_EXPIRED, TOKEN_REVOKED
 * or INVALID_TOKEN on failure.
 */
public interface TokenVerifier {

    AuthPrincipal authenticate(String bearerToken);
}
