package com.chalknboard.auth.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.auth.domain.JwtPort;
import com.chalknboard.auth.domain.RefreshTokenPayload;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.TokenClaims;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.domain.VerifiedToken;
import com.chalknboard.shared.infra.jwt.RsaJwt;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class AuthInfraTest {

    private static RsaJwt rsaJwt;

    @BeforeAll
    static void keys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        rsaJwt = new RsaJwt(pair.getPrivate(), pair.getPublic(), "chalknboard", Clock.systemUTC());
    }

    @Nested
    class JwtAdapterTests {

        @SuppressWarnings("unchecked")
        private final ValueOperations<String, String> values = mock(ValueOperations.class);
        private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
        private final JwtAdapter adapter = new JwtAdapter(rsaJwt, redis, Duration.ofMinutes(15), Duration.ofHours(3));

        @Test
        void adminTokenCarriesRoleTenantAndAccessType() {
            UUID user = UUID.randomUUID();
            UUID tenant = UUID.randomUUID();

            VerifiedToken verified = rsaJwt.verify(adapter.issueAdminToken(user, tenant, UserRole.INSTITUTION_ADMIN));

            assertThat(verified.subject()).isEqualTo(user.toString());
            assertThat(verified.claimAsString(TokenClaims.ROLE)).isEqualTo("INSTITUTION_ADMIN");
            assertThat(verified.claimAsString(TokenClaims.TENANT)).isEqualTo(tenant.toString());
            assertThat(verified.claimAsString(TokenClaims.TYPE)).isEqualTo(TokenClaims.TYPE_ACCESS);
        }

        @Test
        void revokeWritesRevocationKeyWithTtl() {
            when(redis.opsForValue()).thenReturn(values);

            adapter.revoke("jti-9", Duration.ofMinutes(15));

            verify(values).set("rjwt:jti-9", "revoked", Duration.ofMinutes(15));
        }

        @Test
        void isRevokedReflectsRedisKeyPresence() {
            when(redis.hasKey("rjwt:jti-1")).thenReturn(true);
            when(redis.hasKey("rjwt:jti-2")).thenReturn(false);

            assertThat(adapter.isRevoked("jti-1")).isTrue();
            assertThat(adapter.isRevoked("jti-2")).isFalse();
        }

        @Test
        void isRevokedTreatsNullAsNotRevoked() {
            when(redis.hasKey(anyString())).thenReturn(null);

            assertThat(adapter.isRevoked("jti-x")).isFalse();
        }

        @Test
        void verifyDelegatesToRsaJwt() {
            String token = rsaJwt.issue("u", Map.of(), Duration.ofMinutes(1));

            assertThat(adapter.verify(token).subject()).isEqualTo("u");
        }

        @Test
        void candidateTokenCarriesExamSessionAndCandidateRole() {
            UUID candidate = UUID.randomUUID();
            UUID exam = UUID.randomUUID();
            UUID session = UUID.randomUUID();
            UUID tenant = UUID.randomUUID();

            VerifiedToken verified = rsaJwt.verify(
                    adapter.generateCandidateToken(candidate, exam, session, tenant));

            assertThat(verified.subject()).isEqualTo(candidate.toString());
            assertThat(verified.claimAsString(TokenClaims.ROLE)).isEqualTo("CANDIDATE");
            assertThat(verified.claimAsString(TokenClaims.TYPE)).isEqualTo(TokenClaims.TYPE_EXAM);
            assertThat(verified.claimAsString(TokenClaims.TENANT)).isEqualTo(tenant.toString());
            assertThat(verified.claimAsString(TokenClaims.EXAM)).isEqualTo(exam.toString());
            assertThat(verified.claimAsString(TokenClaims.SESSION)).isEqualTo(session.toString());
        }
    }

    @Nested
    class JwtTokenVerifierTests {

        private final JwtPort jwtPort = mock(JwtPort.class);
        private final JwtTokenVerifier verifier = new JwtTokenVerifier(jwtPort);
        private final UUID user = UUID.randomUUID();
        private final UUID tenant = UUID.randomUUID();

        @Test
        void adminAccessTokenBecomesAdminPrincipal() {
            when(jwtPort.verify("admin")).thenReturn(token("jti-a", user.toString(), Map.of(
                    TokenClaims.ROLE, "INSTITUTION_ADMIN",
                    TokenClaims.TENANT, tenant.toString(),
                    TokenClaims.TYPE, TokenClaims.TYPE_ACCESS)));

            AuthPrincipal principal = verifier.authenticate("admin");

            assertThat(principal.subjectId()).isEqualTo(user);
            assertThat(principal.role()).isEqualTo(UserRole.INSTITUTION_ADMIN);
            assertThat(principal.institutionId()).isEqualTo(tenant);
            assertThat(principal.jti()).isEqualTo("jti-a");
            assertThat(principal.examId()).isNull();
        }

        @Test
        void candidateExamTokenCarriesExamAndSession() {
            UUID exam = UUID.randomUUID();
            UUID session = UUID.randomUUID();
            when(jwtPort.verify("exam")).thenReturn(token("jti-c", user.toString(), Map.of(
                    TokenClaims.ROLE, "CANDIDATE",
                    TokenClaims.TENANT, tenant.toString(),
                    TokenClaims.EXAM, exam.toString(),
                    TokenClaims.SESSION, session.toString(),
                    TokenClaims.TYPE, TokenClaims.TYPE_EXAM)));

            AuthPrincipal principal = verifier.authenticate("exam");

            assertThat(principal.isCandidate()).isTrue();
            assertThat(principal.examId()).isEqualTo(exam);
            assertThat(principal.sessionId()).isEqualTo(session);
        }

        @Test
        void revokedTokenIsRejected() {
            when(jwtPort.verify("revoked")).thenReturn(token("jti-r", user.toString(), Map.of(
                    TokenClaims.ROLE, "INSTITUTION_ADMIN",
                    TokenClaims.TYPE, TokenClaims.TYPE_ACCESS)));
            when(jwtPort.isRevoked("jti-r")).thenReturn(true);

            assertCode(() -> verifier.authenticate("revoked"), "TOKEN_REVOKED");
        }

        @Test
        void inviteTokenCannotAuthenticateApiCalls() {
            when(jwtPort.verify("invite")).thenReturn(token("jti-i", user.toString(), Map.of(
                    TokenClaims.ROLE, "CANDIDATE",
                    TokenClaims.TYPE, TokenClaims.TYPE_INVITE)));

            assertCode(() -> verifier.authenticate("invite"), "INVALID_TOKEN");
        }

        @Test
        void candidateRoleInsideAccessTokenIsRejected() {
            when(jwtPort.verify("mismatch")).thenReturn(token("jti-m", user.toString(), Map.of(
                    TokenClaims.ROLE, "CANDIDATE",
                    TokenClaims.TYPE, TokenClaims.TYPE_ACCESS)));

            assertCode(() -> verifier.authenticate("mismatch"), "INVALID_TOKEN");
        }

        @Test
        void unknownRoleIsRejected() {
            when(jwtPort.verify("weird")).thenReturn(token("jti-w", user.toString(), Map.of(
                    TokenClaims.ROLE, "GOD_MODE",
                    TokenClaims.TYPE, TokenClaims.TYPE_ACCESS)));

            assertCode(() -> verifier.authenticate("weird"), "INVALID_TOKEN");
        }

        @Test
        void nonUuidSubjectIsRejected() {
            when(jwtPort.verify("bad-sub")).thenReturn(token("jti-b", "not-a-uuid", Map.of(
                    TokenClaims.ROLE, "INSTITUTION_ADMIN",
                    TokenClaims.TYPE, TokenClaims.TYPE_ACCESS)));

            assertCode(() -> verifier.authenticate("bad-sub"), "INVALID_TOKEN");
        }

        @Test
        void verificationFailureIsPropagated() {
            when(jwtPort.verify("expired")).thenThrow(new BusinessRuleException("TOKEN_EXPIRED"));

            assertCode(() -> verifier.authenticate("expired"), "TOKEN_EXPIRED");
        }

        private static VerifiedToken token(String jti, String subject, Map<String, Object> claims) {
            return new VerifiedToken(subject, jti, new HashMap<>(claims));
        }

        private static void assertCode(Runnable action, String code) {
            assertThatThrownBy(action::run)
                    .isInstanceOf(BusinessRuleException.class)
                    .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo(code));
        }
    }

    @Nested
    class RedisTokenStoreTests {

        @SuppressWarnings("unchecked")
        private final HashOperations<String, Object, Object> hash = mock(HashOperations.class);
        private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
        private final RedisTokenStore store = new RedisTokenStore(redis, Duration.ofDays(7));

        @Test
        void storeWritesHashAndSetsSevenDayTtl() {
            when(redis.opsForHash()).thenReturn((HashOperations) hash);
            UUID user = UUID.randomUUID();
            UUID tenant = UUID.randomUUID();

            store.storeRefresh("tok-1", new RefreshTokenPayload(user, UserRole.INSTITUTION_ADMIN, tenant));

            verify(hash).putAll(org.mockito.ArgumentMatchers.eq("refresh:tok-1"), any(Map.class));
            verify(redis).expire("refresh:tok-1", Duration.ofDays(7));
        }

        @Test
        void findReturnsPayloadFromHash() {
            when(redis.opsForHash()).thenReturn((HashOperations) hash);
            UUID user = UUID.randomUUID();
            UUID tenant = UUID.randomUUID();
            Map<Object, Object> stored = Map.of(
                    "userId", user.toString(),
                    "role", "INSTITUTION_ADMIN",
                    "institutionId", tenant.toString());
            when(hash.entries("refresh:tok-2")).thenReturn(stored);

            Optional<RefreshTokenPayload> found = store.findRefresh("tok-2");

            assertThat(found).contains(new RefreshTokenPayload(user, UserRole.INSTITUTION_ADMIN, tenant));
        }

        @Test
        void findReturnsEmptyForMissingKey() {
            when(redis.opsForHash()).thenReturn((HashOperations) hash);
            when(hash.entries(anyString())).thenReturn(Map.of());

            assertThat(store.findRefresh("nope")).isEmpty();
        }

        @Test
        void deleteRemovesKey() {
            store.deleteRefresh("tok-3");

            verify(redis).delete("refresh:tok-3");
        }
    }
}
