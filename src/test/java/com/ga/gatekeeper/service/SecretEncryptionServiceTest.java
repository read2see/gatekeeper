package com.ga.gatekeeper.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecretEncryptionServiceTest {

    private static final String SECRET = "abcdefghijklmnopqrstuvwxyz123456";

    private SecretEncryptionService secretEncryptionService;

    @BeforeEach
    void setUp() {
        secretEncryptionService = SecretEncryptionService.forTests(SECRET);
    }

    @Test
    @DisplayName("Should round-trip encrypt and decrypt plaintext")
    void shouldRoundTripPlaintext() {
        String plaintext = "upstream-api-secret-value";

        String encrypted = secretEncryptionService.encrypt(plaintext);
        String decrypted = secretEncryptionService.decrypt(encrypted);

        assertThat(decrypted).isEqualTo(plaintext);
    }

    @Test
    @DisplayName("Should produce different ciphertext for same plaintext due to random IV")
    void shouldUseNonDeterministicIv() {
        String plaintext = "upstream-api-secret-value";

        String first = secretEncryptionService.encrypt(plaintext);
        String second = secretEncryptionService.encrypt(plaintext);

        assertThat(first).isNotEqualTo(second);
        assertThat(secretEncryptionService.decrypt(first)).isEqualTo(plaintext);
        assertThat(secretEncryptionService.decrypt(second)).isEqualTo(plaintext);
    }

    @Test
    @DisplayName("Should return null for null plaintext and ciphertext")
    void shouldReturnNullForNullInput() {
        assertThat(secretEncryptionService.encrypt(null)).isNull();
        assertThat(secretEncryptionService.decrypt(null)).isNull();
    }

    @Test
    @DisplayName("Should reject encryption secret with invalid AES key length")
    void shouldRejectInvalidSecretLength() {
        assertThatThrownBy(() -> SecretEncryptionService.forTests("too-short"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("16, 24, or 32 bytes");
    }

    @Test
    @DisplayName("Should reject encrypted payload too short to contain IV")
    void shouldRejectInvalidPayload() {
        assertThatThrownBy(() -> secretEncryptionService.decrypt("dGVzdA=="))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid encrypted secret payload");
    }

    @Test
    @DisplayName("Should reject tampered ciphertext")
    void shouldRejectTamperedCiphertext() {
        String encrypted = secretEncryptionService.encrypt("upstream-api-secret-value");
        byte[] combined = Base64.getDecoder().decode(encrypted);
        combined[combined.length - 1] ^= 0x01;
        String tampered = Base64.getEncoder().encodeToString(combined);

        assertThatThrownBy(() -> secretEncryptionService.decrypt(tampered))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to decrypt secret");
    }
}
