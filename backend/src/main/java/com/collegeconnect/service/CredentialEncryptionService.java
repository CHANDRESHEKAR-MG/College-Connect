package com.collegeconnect.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class CredentialEncryptionService {

    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private final String encodedKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public CredentialEncryptionService(
            @Value("${collegeconnect.onboarding.encryption-key:}") String encodedKey) {
        this.encodedKey = encodedKey;
    }

    public boolean isConfigured() {
        return !encodedKey.isBlank();
    }

    public String encrypt(String plaintext) {
        byte[] key = keyBytes();
        byte[] nonce = new byte[NONCE_LENGTH];
        secureRandom.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[nonce.length + ciphertext.length];
            System.arraycopy(nonce, 0, combined, 0, nonce.length);
            System.arraycopy(ciphertext, 0, combined, nonce.length, ciphertext.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not encrypt onboarding credentials", exception);
        }
    }

    public String decrypt(String encryptedPayload) {
        byte[] combined;
        try {
            combined = Base64.getDecoder().decode(encryptedPayload);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Onboarding credential payload is invalid", exception);
        }
        if (combined.length <= NONCE_LENGTH) {
            throw new IllegalStateException("Onboarding credential payload is incomplete");
        }

        byte[] nonce = new byte[NONCE_LENGTH];
        byte[] ciphertext = new byte[combined.length - NONCE_LENGTH];
        System.arraycopy(combined, 0, nonce, 0, NONCE_LENGTH);
        System.arraycopy(combined, NONCE_LENGTH, ciphertext, 0, ciphertext.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keyBytes(), "AES"), new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not decrypt onboarding credentials", exception);
        }
    }

    private byte[] keyBytes() {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "COLLEGECONNECT_CREDENTIAL_ENCRYPTION_KEY_BASE64 must be valid Base64", exception);
        }
        if (key.length != 32) {
            throw new IllegalStateException(
                    "COLLEGECONNECT_CREDENTIAL_ENCRYPTION_KEY_BASE64 must decode to exactly 32 bytes");
        }
        return key;
    }
}
