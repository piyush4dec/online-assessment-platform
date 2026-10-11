package com.chalknboard.shared.infra.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RsaKeysTest {

    private static KeyPair pair;

    @BeforeAll
    static void generate() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        pair = generator.generateKeyPair();
    }

    @Test
    void parsesBase64DerPrivateKey() {
        String b64 = Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded());

        assertThat(RsaKeys.parsePrivateKey(b64).getEncoded()).isEqualTo(pair.getPrivate().getEncoded());
    }

    @Test
    void parsesPemArmouredPrivateKeyWithLineBreaks() {
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(pair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----";

        assertThat(RsaKeys.parsePrivateKey(pem).getEncoded()).isEqualTo(pair.getPrivate().getEncoded());
    }

    @Test
    void parsesBase64DerPublicKey() {
        String b64 = Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());

        assertThat(RsaKeys.parsePublicKey(b64).getEncoded()).isEqualTo(pair.getPublic().getEncoded());
    }

    @Test
    void missingKeyFailsFast() {
        assertThatThrownBy(() -> RsaKeys.parsePrivateKey(" "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not configured");
        assertThatThrownBy(() -> RsaKeys.parsePublicKey(null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void malformedKeyFailsFast() {
        String notAKey = Base64.getEncoder().encodeToString("definitely not der".getBytes());

        assertThatThrownBy(() -> RsaKeys.parsePrivateKey(notAKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PKCS#8");
        assertThatThrownBy(() -> RsaKeys.parsePublicKey(notAKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("X.509");
    }
}
