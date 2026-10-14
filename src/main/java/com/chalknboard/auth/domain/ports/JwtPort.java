package com.chalknboard.auth.domain.ports;

import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.domain.VerifiedToken;
import java.time.Duration;
import java.util.UUID;

/** Outbound port: issue admin access tokens, verify any platform token, and revoke by jti. */
public interface JwtPort {

    String issueAdminToken(UUID userId, UUID institutionId, UserRole role);

    /** Exam-scoped token for a candidate: subject = candidateId, claims carry exam and session ids. */
    String generateCandidateToken(UUID candidateId, UUID examId, UUID sessionId, UUID institutionId);

    /** Signature, issuer and expiry check. Throws BusinessRuleException on failure. */
    VerifiedToken verify(String token);

    void revoke(String jti, Duration ttl);

    boolean isRevoked(String jti);
}
