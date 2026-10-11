package com.chalknboard.shared.infra.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RsaJwtTest {

    private static KeyPair keys;
    private static KeyPair otherKeys;

    @BeforeAll
    static void generateKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
        otherKeys = generator.generateKeyPair();
    }

    private static RsaJwt service(KeyPair pair, String issuer) {
        return new RsaJwt(pair.getPrivate(), pair.getPublic(), issuer, Clock.systemUTC());
    }

    @Test
    void roundTripPreservesSubjectJtiAndClaims() {
        RsaJwt jwt = service(keys, "chalknboard");
        String token = jwt.issue("user-1", Map.of("role", "INSTITUTION_ADMIN", "tid", "t-1"), Duration.ofMinutes(5));

        var verified = jwt.verify(token);

        assertThat(verified.subject()).isEqualTo("user-1");
        assertThat(verified.jti()).isNotBlank();
        assertThat(verified.claimAsString("role")).isEqualTo("INSTITUTION_ADMIN");
        assertThat(verified.claimAsString("tid")).isEqualTo("t-1");
    }

    @Test
    void everyIssuedTokenGetsAFreshJti() {
        RsaJwt jwt = service(keys, "chalknboard");

        String a = jwt.verify(jwt.issue("u", Map.of(), Duration.ofMinutes(1))).jti();
        String b = jwt.verify(jwt.issue("u", Map.of(), Duration.ofMinutes(1))).jti();

        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void expiredTokenIsReportedAsTokenExpired() {
        RsaJwt jwt = service(keys, "chalknboard");
        String token = jwt.issue("u", Map.of(), Duration.ofSeconds(-120));

        assertThatThrownBy(() -> jwt.verify(token))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("TOKEN_EXPIRED"));
    }

    @Test
    void tokenSignedWithAnotherKeyIsInvalid() {
        String forged = service(otherKeys, "chalknboard").issue("u", Map.of(), Duration.ofMinutes(5));

        assertInvalid(service(keys, "chalknboard"), forged);
    }

    @Test
    void tamperedPayloadIsInvalid() {
        RsaJwt jwt = service(keys, "chalknboard");
        String token = jwt.issue("u", Map.of("role", "CANDIDATE"), Duration.ofMinutes(5));
        String[] parts = token.split("\\.");
        String tamperedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"u\",\"iss\":\"chalknboard\",\"role\":\"INSTITUTION_ADMIN\",\"exp\":9999999999}"
                        .getBytes());

        assertInvalid(jwt, parts[0] + "." + tamperedPayload + "." + parts[2]);
    }

    @Test
    void tokenFromAnotherIssuerIsInvalid() {
        String token = service(keys, "someone-else").issue("u", Map.of(), Duration.ofMinutes(5));

        assertInvalid(service(keys, "chalknboard"), token);
    }

    @Test
    void garbageInputIsInvalid() {
        assertInvalid(service(keys, "chalknboard"), "not.a.jwt");
        assertInvalid(service(keys, "chalknboard"), "");
    }

    @Test
    void constructorRejectsNullKeys() {
        PrivateKey nothing = null;
        assertThatThrownBy(() -> new RsaJwt(nothing, keys.getPublic(), "x", Clock.systemUTC()))
                .isInstanceOf(NullPointerException.class);
    }

    private static void assertInvalid(RsaJwt jwt, String token) {
        assertThatThrownBy(() -> jwt.verify(token))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("INVALID_TOKEN"));
    }
}
