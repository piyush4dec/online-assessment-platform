package com.chalknboard.shared.infra.jwt;

import java.security.KeyFactory;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Parses RSA keys supplied as base64 DER (PKCS#8 private, X.509 public). PEM armour and whitespace
 * are tolerated so keys can be pasted straight from a secrets manager.
 */
public final class RsaKeys {

    private RsaKeys() {
    }

    public static PrivateKey parsePrivateKey(String pem) {
        try {
            byte[] der = decode(pem);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (InvalidKeySpecException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Invalid RSA private key (expected base64 PKCS#8)", ex);
        }
    }

    public static PublicKey parsePublicKey(String pem) {
        try {
            byte[] der = decode(pem);
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (InvalidKeySpecException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Invalid RSA public key (expected base64 X.509)", ex);
        }
    }

    private static byte[] decode(String pem) {
        if (pem == null || pem.isBlank()) {
            throw new IllegalStateException("RSA key is not configured");
        }
        String body = pem.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
        try {
            return Base64.getDecoder().decode(body);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("RSA key is not valid base64", ex);
        }
    }
}
