package com.chalknboard.auth.infra;

import com.chalknboard.auth.domain.ports.JwtPort;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.TokenClaims;
import com.chalknboard.shared.domain.TokenVerifier;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.domain.VerifiedToken;

/**
 * Turns a bearer token into an {@link AuthPrincipal}. Only access tokens (admins) and exam tokens
 * (candidates) authenticate API calls; invite tokens are rejected even if correctly signed.
 */
class JwtTokenVerifier implements TokenVerifier {

    private final JwtPort jwtPort;

    JwtTokenVerifier(JwtPort jwtPort) {
        this.jwtPort = jwtPort;
    }

    @Override
    @SuppressWarnings("NullAway")
    public AuthPrincipal authenticate(String bearerToken) {
        VerifiedToken token = jwtPort.verify(bearerToken);
        if (jwtPort.isRevoked(token.jti())) {
            throw new BusinessRuleException("TOKEN_REVOKED", "Token has been revoked");
        }
        try {
            UserRole role = UserRole.valueOf(token.claimAsString(TokenClaims.ROLE));
            requireTokenTypeMatches(token.claimAsString(TokenClaims.TYPE), role);
            return new AuthPrincipal(
                    token.subjectAsUuid(),
                    role,
                    token.claimAsUuid(TokenClaims.TENANT),
                    token.jti(),
                    token.claimAsUuid(TokenClaims.EXAM),
                    token.claimAsUuid(TokenClaims.SESSION));
        } catch (IllegalArgumentException | NullPointerException malformed) {
            throw new BusinessRuleException("INVALID_TOKEN", "Token is invalid");
        }
    }

    private static void requireTokenTypeMatches(String type, UserRole role) {
        boolean adminAccess = TokenClaims.TYPE_ACCESS.equals(type) && role != UserRole.CANDIDATE;
        boolean candidateExam = TokenClaims.TYPE_EXAM.equals(type) && role == UserRole.CANDIDATE;
        if (!adminAccess && !candidateExam) {
            throw new BusinessRuleException("INVALID_TOKEN", "Token is not valid for API access");
        }
    }
}
