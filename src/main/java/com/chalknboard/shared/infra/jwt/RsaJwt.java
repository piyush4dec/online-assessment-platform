package com.chalknboard.shared.infra.jwt;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.VerifiedToken;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * RS256 signing and verification for every token type in the platform (HLD §9.1). The private key
 * signs, the public key verifies; each issue call stamps iss, iat, exp and a fresh jti.
 */
public class RsaJwt {

    private final PrivateKey signingKey;
    private final PublicKey verificationKey;
    private final String issuer;
    private final Clock clock;

    public RsaJwt(PrivateKey signingKey, PublicKey verificationKey, String issuer, Clock clock) {
        this.signingKey = Objects.requireNonNull(signingKey);
        this.verificationKey = Objects.requireNonNull(verificationKey);
        this.issuer = Objects.requireNonNull(issuer);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Issues a token with the given subject and claims. Returns the compact serialisation. */
    public String issue(String subject, Map<String, Object> claims, Duration ttl) {
        return issueWithJti(subject, claims, ttl, UUID.randomUUID().toString());
    }

    String issueWithJti(String subject, Map<String, Object> claims, Duration ttl, String jti) {
        Instant now = clock.instant();
        return Jwts.builder()
                .issuer(issuer)
                .subject(subject)
                .id(jti)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .claims(claims)
                .signWith(signingKey, Jwts.SIG.RS256)
                .compact();
    }

    /**
     * Verifies signature, issuer and expiry. Throws BusinessRuleException with TOKEN_EXPIRED when the
     * token has expired, or INVALID_TOKEN for any other problem.
     */
    public VerifiedToken verify(String token) {
        try {
            var payload = Jwts.parser()
                    .verifyWith(verificationKey)
                    .requireIssuer(issuer)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Map<String, Object> claims = new HashMap<>(payload);
            return new VerifiedToken(payload.getSubject(), payload.getId(), claims);
        } catch (ExpiredJwtException ex) {
            throw new BusinessRuleException("TOKEN_EXPIRED", "Token has expired");
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BusinessRuleException("INVALID_TOKEN", "Token is invalid");
        }
    }
}
