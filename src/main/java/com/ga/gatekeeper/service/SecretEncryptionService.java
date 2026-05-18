package com.ga.gatekeeper.service;

import com.ga.gatekeeper.config.EncryptionProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Service
public class SecretEncryptionService {

    private static final int AES_128_KEY_BYTES = 16;
    private static final int AES_192_KEY_BYTES = 24;
    private static final int AES_256_KEY_BYTES = 32;
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_LENGTH = 128;
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private final SecretKey secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public SecretEncryptionService(EncryptionProperties encryptionProperties) {
        String secret = encryptionProperties.getSecret();
        validateSecret(secret);
        this.secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "AES");
    }

    /**
     * Unit tests only — builds property objects without Spring context.
     */
    public static SecretEncryptionService forTests(String secret) {
        EncryptionProperties properties = new EncryptionProperties();
        properties.setSecret(secret);
        return new SecretEncryptionService(properties);
    }

    public String encrypt(String plaintext) {
        if (plaintext == null) {
            return null;
        }

        try {
            byte[] iv = new byte[GCM_IV_LENGTH];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LENGTH, iv));

            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + ciphertext.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ciphertext, 0, combined, iv.length, ciphertext.length);

            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to encrypt secret", ex);
        }
    }

    public String decrypt(String encrypted) {
        if (encrypted == null) {
            return null;
        }

        try {
            byte[] combined = Base64.getDecoder().decode(encrypted);
            if (combined.length <= GCM_IV_LENGTH) {
                throw new IllegalArgumentException("Invalid encrypted secret payload");
            }

            byte[] iv = Arrays.copyOfRange(combined, 0, GCM_IV_LENGTH);
            byte[] ciphertext = Arrays.copyOfRange(combined, GCM_IV_LENGTH, combined.length);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LENGTH, iv));

            byte[] plaintext = cipher.doFinal(ciphertext);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to decrypt secret", ex);
        }
    }

    private static void validateSecret(String secret) {
        if (secret == null) {
            throw new IllegalArgumentException(
                    "app.encryption.secret must be 16, 24, or 32 bytes for AES"
            );
        }

        int secretBytes = secret.getBytes(StandardCharsets.UTF_8).length;
        if (secretBytes != AES_128_KEY_BYTES
                && secretBytes != AES_192_KEY_BYTES
                && secretBytes != AES_256_KEY_BYTES) {
            throw new IllegalArgumentException(
                    "app.encryption.secret must be 16, 24, or 32 bytes for AES"
            );
        }
    }
}
