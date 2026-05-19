package com.ga.gatekeeper.imports.postman;

import com.ga.gatekeeper.exception.InvalidPostmanCollectionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class PostmanCollectionParserTest {

    private PostmanCollectionParser parser;
    private byte[] sampleCollection;

    @BeforeEach
    void setUp() throws IOException {
        parser = new PostmanCollectionParser();
        sampleCollection = readFixture("postman/sample-collection-v2.1.json");
    }

    @Test
    @DisplayName("Should parse v2.1 collection and flatten nested folders")
    void shouldParseAndFlattenNestedFolders() {
        List<ParsedPostmanRequest> requests = parser.parseAndFlatten(sampleCollection);

        assertThat(requests).hasSize(4);
        assertThat(requests)
                .extracting(ParsedPostmanRequest::name)
                .containsExactly("Get User", "Update User", "Health", "List Users");
    }

    @Test
    @DisplayName("Should preserve request method and URL from nested items")
    void shouldPreserveMethodAndUrl() {
        List<ParsedPostmanRequest> requests = parser.parseAndFlatten(sampleCollection);

        ParsedPostmanRequest getUser = requests.get(0);
        assertThat(getUser.method()).isEqualTo("GET");
        assertThat(getUser.url().getPath()).containsExactly("users", ":id");

        ParsedPostmanRequest health = requests.get(2);
        assertThat(health.method()).isEqualTo("GET");
        assertThat(health.url().getRaw()).isEqualTo("https://api.example.com/health?verbose=true");
    }

    @Test
    @DisplayName("Should expose collection metadata and variables")
    void shouldExposeCollectionMetadata() {
        PostmanCollection collection = parser.parse(sampleCollection);

        assertThat(collection.getInfo().getName()).isEqualTo("Sample API");
        assertThat(collection.getInfo().getSchema()).contains("v2.1.0");
        assertThat(collection.getVariable())
                .extracting(PostmanVariable::getKey, PostmanVariable::getValue)
                .containsExactly(tuple("baseUrl", "https://api.example.com"));
    }

    @Test
    @DisplayName("Should reject unsupported schema versions")
    void shouldRejectUnsupportedSchema() {
        byte[] invalidSchema = """
                {
                  "info": {
                    "name": "Legacy",
                    "schema": "https://schema.getpostman.com/json/collection/v1.0.0/collection.json"
                  },
                  "item": [
                    {
                      "name": "Ping",
                      "request": {
                        "method": "GET",
                        "url": "/ping"
                      }
                    }
                  ]
                }
                """.getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> parser.parse(invalidSchema))
                .isInstanceOf(InvalidPostmanCollectionException.class)
                .hasMessageContaining("Unsupported Postman collection schema");
    }

    @Test
    @DisplayName("Should reject collections without HTTP requests")
    void shouldRejectCollectionWithoutRequests() {
        byte[] emptyRequests = """
                {
                  "info": {
                    "name": "Empty",
                    "schema": "https://schema.getpostman.com/json/collection/v2.0.0/collection.json"
                  },
                  "item": [
                    {
                      "name": "Folder Only",
                      "item": []
                    }
                  ]
                }
                """.getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> parser.parse(emptyRequests))
                .isInstanceOf(InvalidPostmanCollectionException.class)
                .hasMessageContaining("at least one HTTP request");
    }

    @Test
    @DisplayName("Should reject malformed JSON")
    void shouldRejectMalformedJson() {
        assertThatThrownBy(() -> parser.parse("{ not-json".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(InvalidPostmanCollectionException.class)
                .hasMessageContaining("Invalid Postman collection JSON");
    }

    private static byte[] readFixture(String resourcePath) throws IOException {
        try (InputStream inputStream = PostmanCollectionParserTest.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (inputStream == null) {
                throw new IllegalStateException("Missing test resource: " + resourcePath);
            }
            return inputStream.readAllBytes();
        }
    }
}
