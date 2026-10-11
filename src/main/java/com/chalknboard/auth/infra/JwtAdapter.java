package com.chalknboard.auth.infra;

import com.chalknboard.auth.domain.JwtPort;
import com.chalknboard.shared.domain.TokenClaims;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.domain.VerifiedToken;
import com.chalknboard.shared.infra.jwt.RsaJwt;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Admin access tokens via {@link RsaJwt}; revocation list at {@code rjwt:{jti}} in Redis. */
class JwtAdapter implements JwtPort {

    private static final String REVOKED_PREFIX = "rjwt:";

    private final RsaJwt rsaJwt;
    private final StringRedisTemplate redis;
    private final Duration accessTtl;
    private final Duration candidateTtl;

    JwtAdapter(RsaJwt rsaJwt, StringRedisTemplate redis, Duration accessTtl, Duration candidateTtl) {
        this.rsaJwt = rsaJwt;
        this.redis = redis;
        this.accessTtl = accessTtl;
        this.candidateTtl = candidateTtl;
    }

    @Override
    public String issueAdminToken(UUID userId, UUID institutionId, UserRole role) {
        return rsaJwt.issue(userId.toString(), Map.of(
                TokenClaims.ROLE, role.name(),
                TokenClaims.TENANT, institutionId.toString(),
                TokenClaims.TYPE, TokenClaims.TYPE_ACCESS), accessTtl);
    }

    @Override
    public String generateCandidateToken(UUID candidateId, UUID examId, UUID sessionId, UUID institutionId) {
        return rsaJwt.issue(candidateId.toString(), Map.of(
                TokenClaims.ROLE, UserRole.CANDIDATE.name(),
                TokenClaims.TENANT, institutionId.toString(),
                TokenClaims.EXAM, examId.toString(),
                TokenClaims.SESSION, sessionId.toString(),
                TokenClaims.TYPE, TokenClaims.TYPE_EXAM), candidateTtl);
    }

    @Override
    public VerifiedToken verify(String token) {
        return rsaJwt.verify(token);
    }

    @Override
    public void revoke(String jti, Duration ttl) {
        redis.opsForValue().set(REVOKED_PREFIX + jti, "revoked", ttl);
    }

    @Override
    public boolean isRevoked(String jti) {
        return Boolean.TRUE.equals(redis.hasKey(REVOKED_PREFIX + jti));
    }
}
