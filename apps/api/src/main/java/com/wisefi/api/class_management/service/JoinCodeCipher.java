package com.wisefi.api.class_management.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public final class JoinCodeCipher {
    private static final int KEY_VERSION = 1;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final byte[] LOOKUP_KEY_CONTEXT = "wisefi:class-join-lookup-key:v1".getBytes(StandardCharsets.UTF_8);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec key;
    private final SecretKeySpec lookupKey;

    public JoinCodeCipher(@Value("${wisefi.classroom.join-code-encryption-key:}") String encodedKey) {
        if (encodedKey == null || encodedKey.isBlank()) {
            throw new IllegalStateException("WISEFI_CLASSROOM_INVITE_ENCRYPTION_KEY must be configured");
        }
        try {
            byte[] keyBytes = Base64.getDecoder().decode(encodedKey.trim());
            if (keyBytes.length != 32) {
                throw new IllegalStateException("Class join-code encryption key must decode to 32 bytes");
            }
            this.key = new SecretKeySpec(keyBytes, "AES");
            Mac keyDerivation = Mac.getInstance("HmacSHA256");
            keyDerivation.init(new SecretKeySpec(keyBytes, "HmacSHA256"));
            this.lookupKey = new SecretKeySpec(keyDerivation.doFinal(LOOKUP_KEY_CONTEXT), "HmacSHA256");
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("Could not initialize class join-code cryptography", failure);
        } catch (IllegalArgumentException invalidKey) {
            throw new IllegalStateException("Class join-code encryption key must be valid Base64", invalidKey);
        }
    }

    public String lookupHash(String joinCode) {
        try {
            Mac lookupMac = Mac.getInstance("HmacSHA256");
            lookupMac.init(lookupKey);
            return HexFormat.of().formatHex(lookupMac.doFinal(joinCode.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("Could not hash class join code", failure);
        }
    }

    public EncryptedJoinCode encrypt(String joinCode, String lookupHash) {
        byte[] nonce = new byte[NONCE_BYTES];
        RANDOM.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(associatedData(lookupHash));
            byte[] ciphertext = cipher.doFinal(joinCode.getBytes(StandardCharsets.UTF_8));
            return new EncryptedJoinCode(
                    Base64.getEncoder().encodeToString(ciphertext),
                    Base64.getEncoder().encodeToString(nonce),
                    KEY_VERSION);
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("Could not encrypt class join code", failure);
        }
    }

    public String decrypt(String ciphertext, String nonce, int keyVersion, String lookupHash) {
        if (keyVersion != KEY_VERSION) {
            throw new IllegalStateException("Unsupported class join-code encryption key version: " + keyVersion);
        }
        try {
            byte[] nonceBytes = Base64.getDecoder().decode(nonce);
            if (nonceBytes.length != NONCE_BYTES) {
                throw new IllegalStateException("Invalid class join-code nonce length");
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonceBytes));
            cipher.updateAAD(associatedData(lookupHash));
            byte[] plaintext = cipher.doFinal(Base64.getDecoder().decode(ciphertext));
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException failure) {
            throw new IllegalStateException("Could not decrypt class join code", failure);
        }
    }

    private static byte[] associatedData(String lookupHash) {
        return ("wisefi:class-join-code:v" + KEY_VERSION + ":" + lookupHash).getBytes(StandardCharsets.UTF_8);
    }

    public record EncryptedJoinCode(String ciphertext, String nonce, int keyVersion) {}
}
