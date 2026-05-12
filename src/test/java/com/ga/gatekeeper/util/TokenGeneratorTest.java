package com.ga.gatekeeper.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TokenGeneratorTest {

    @Test
    @DisplayName("Generated tokens are non-blank and distinct across calls")
    void generatedTokensAreNonBlankAndDistinct() {
        String first = TokenGenerator.generateToken();
        String second = TokenGenerator.generateToken();

        assertThat(first).isNotBlank();
        assertThat(second).isNotBlank();
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("hash is deterministic and different raw inputs produce different hashes")
    void hashIsDeterministicAndDistinctForDifferentInputs() {
        String rawToken = "sample-raw-token";

        assertThat(TokenGenerator.hash(rawToken)).isEqualTo(TokenGenerator.hash(rawToken));
        assertThat(TokenGenerator.hash("token-a")).isNotEqualTo(TokenGenerator.hash("token-b"));
    }

    @Test
    @DisplayName("hash output uses URL-safe Base64 without padding")
    void hashUsesUrlSafeBase64WithoutPadding() {
        String hash = TokenGenerator.hash("url-safe-encoding-check");

        assertThat(hash).doesNotContain("+", "/", "=");
    }
}
