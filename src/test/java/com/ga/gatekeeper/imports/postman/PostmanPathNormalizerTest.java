package com.ga.gatekeeper.imports.postman;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PostmanPathNormalizerTest {

    @Test
    @DisplayName("Should convert Postman path params to curly-brace placeholders")
    void shouldConvertPathParams() {
        PostmanUrl url = new PostmanUrl();
        url.setPath(List.of("users", ":id"));

        assertThat(PostmanPathNormalizer.normalize(url)).contains("/users/{id}");
    }

    @Test
    @DisplayName("Should convert Postman variables to curly-brace placeholders")
    void shouldConvertVariables() {
        PostmanUrl url = new PostmanUrl();
        url.setPath(List.of("users", "{{userId}}"));

        assertThat(PostmanPathNormalizer.normalize(url)).contains("/users/{userId}");
    }

    @Test
    @DisplayName("Should strip query strings from raw URLs")
    void shouldStripQueryStrings() {
        assertThat(PostmanPathNormalizer.normalizeRawUrl("https://api.example.com/health?verbose=true"))
                .contains("/health");
    }

    @Test
    @DisplayName("Should remove host and variable prefixes from raw URLs")
    void shouldRemoveHostAndVariablePrefixes() {
        assertThat(PostmanPathNormalizer.normalizeRawUrl("{{baseUrl}}/users/1"))
                .contains("/users/1");

        assertThat(PostmanPathNormalizer.normalizeRawUrl("https://api.example.com/users/1"))
                .contains("/users/1");
    }

    @Test
    @DisplayName("Should prepend leading slash when path segments omit it")
    void shouldPrependLeadingSlash() {
        PostmanUrl url = new PostmanUrl();
        url.setPath(List.of("users"));

        assertThat(PostmanPathNormalizer.normalize(url)).contains("/users");
    }

    @Test
    @DisplayName("Should return empty for blank or unparseable URLs")
    void shouldReturnEmptyForInvalidUrls() {
        assertThat(PostmanPathNormalizer.normalizeRawUrl("")).isEmpty();
        assertThat(PostmanPathNormalizer.normalizeRawUrl("   ")).isEmpty();
        assertThat(PostmanPathNormalizer.normalizeRawUrl("https://api.example.com")).isEmpty();
        assertThat(PostmanPathNormalizer.normalize((PostmanUrl) null)).isEmpty();
    }

    @Test
    @DisplayName("Should return empty when path segments are blank")
    void shouldReturnEmptyForBlankPathSegments() {
        PostmanUrl url = new PostmanUrl();
        url.setPath(List.of("", "  "));

        assertThat(PostmanPathNormalizer.normalize(url)).isEmpty();
    }

    @Test
    @DisplayName("Should accept wildcard path patterns")
    void shouldAcceptWildcardPatterns() {
        PostmanUrl url = new PostmanUrl();
        url.setPath(List.of("v1", "**"));

        assertThat(PostmanPathNormalizer.normalize(url)).contains("/v1/**");
    }
}
