package com.ga.gatekeeper.gateway;

import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.JwtUtils;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "app.encryption.secret=abcdefghijklmnopqrstuvwxyz123456")
class GatewayProxyIntegrationTest {

    private static final String ORG_SLUG = "gateway-proxy-org";
    private static final String SERVICE_SLUG = "payments-api";
    private static final String INTERNAL_AUTH_HEADER = "X-Internal-Token";
    private static final String INTERNAL_SECRET = "upstream-secret-token";

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    private Cookie ownerCookie;
    private UUID organizationId;
    private UUID serviceId;
    private UUID consumerId;
    private String apiKey;

    @BeforeEach
    void setUp() throws Exception {
        wireMock.resetAll();
        ownerCookie = loginUser("gateway-proxy-owner@example.com");
        organizationId = createOrganization(ownerCookie, "Gateway Proxy Org", ORG_SLUG);
        consumerId = createApiConsumer(ownerCookie, organizationId, "Gateway Consumer", "INTERNAL");
        serviceId = createApiService(
                ownerCookie,
                organizationId,
                "Payments API",
                SERVICE_SLUG,
                wireMock.baseUrl(),
                INTERNAL_AUTH_HEADER,
                INTERNAL_SECRET
        );
        createRouteRule(ownerCookie, organizationId, serviceId, "GET", "/v1/transactions/**", "transactions.read");
        apiKey = createApiKey(ownerCookie, organizationId, serviceId, "Gateway Key", "transactions.read");
    }

    @Test
    @DisplayName("Should forward authenticated gateway requests to upstream with internal auth header")
    void shouldForwardRequestToUpstreamWithInternalAuthHeader() throws Exception {
        wireMock.stubFor(get(urlEqualTo("/v1/transactions/123"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":\"ok\"}")));

        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/123", ORG_SLUG, SERVICE_SLUG)
                        .header("X-Api-Key", apiKey))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"ok\"}"));

        wireMock.verify(getRequestedFor(urlEqualTo("/v1/transactions/123"))
                .withHeader(INTERNAL_AUTH_HEADER, equalTo(INTERNAL_SECRET))
                .withoutHeader("X-Api-Key"));
    }

    @Test
    @DisplayName("Should reject gateway requests without an API key")
    void shouldRejectMissingApiKey() throws Exception {
        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/123", ORG_SLUG, SERVICE_SLUG))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("invalid_api_key"));
    }

    @Test
    @DisplayName("Should reject gateway requests with an invalid API key")
    void shouldRejectInvalidApiKey() throws Exception {
        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/123", ORG_SLUG, SERVICE_SLUG)
                        .header("X-Api-Key", "gk_live_invalid_key_value"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("invalid_api_key"));
    }

    @Test
    @DisplayName("Should reject gateway requests when API key lacks required scope")
    void shouldRejectInsufficientScope() throws Exception {
        String readOnlyKey = createApiKey(ownerCookie, organizationId, serviceId, "Read Only Key", "health.read");

        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/123", ORG_SLUG, SERVICE_SLUG)
                        .header("X-Api-Key", readOnlyKey))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("insufficient_scope"));
    }

    @Test
    @DisplayName("Should return not found when no route rule matches the upstream path")
    void shouldReturnNotFoundForUnregisteredRoute() throws Exception {
        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/customers/999", ORG_SLUG, SERVICE_SLUG)
                        .header("X-Api-Key", apiKey))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("route_not_found"));
    }

    @Test
    @DisplayName("Should reject gateway requests when API consumer is suspended")
    void shouldRejectSuspendedConsumer() throws Exception {
        mockMvc.perform(patch("/api/organizations/{organizationId}/consumers/{consumerId}/status",
                        organizationId, consumerId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "SUSPENDED"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/123", ORG_SLUG, SERVICE_SLUG)
                        .header("X-Api-Key", apiKey))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("invalid_api_key"));
    }

    @Test
    @DisplayName("Should return 429 when rate limit is exceeded")
    void shouldReturn429WhenRateLimitExceeded() throws Exception {
        CreatedApiKey limitedKey = createApiKeyWithId(
                ownerCookie,
                organizationId,
                serviceId,
                "Rate Limited Key",
                "transactions.read"
        );
        createRateLimitPolicy(ownerCookie, organizationId, serviceId, limitedKey.id(), 2, "MINUTES", 1);

        wireMock.stubFor(get(urlEqualTo("/v1/transactions/rate-limited"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":\"ok\"}")));

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/rate-limited", ORG_SLUG, SERVICE_SLUG)
                            .header("X-Api-Key", limitedKey.key()))
                    .andExpect(status().isOk())
                    .andExpect(content().json("{\"status\":\"ok\"}"));
        }

        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/rate-limited", ORG_SLUG, SERVICE_SLUG)
                        .header("X-Api-Key", limitedKey.key()))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("rate_limit_exceeded"))
                .andExpect(header().exists("Retry-After"));

        wireMock.verify(2, getRequestedFor(urlEqualTo("/v1/transactions/rate-limited")));
    }

    @Test
    @DisplayName("Should allow gateway access without JWT authentication")
    void shouldAllowGatewayAccessWithoutJwt() throws Exception {
        wireMock.stubFor(get(urlEqualTo("/v1/transactions/456"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withBody("{\"id\":456}")));

        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/456", ORG_SLUG, SERVICE_SLUG)
                        .header("X-Api-Key", apiKey))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"id\":456}"));
    }

    private Cookie loginUser(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Gateway Test User"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(JwtUtils.ACCESS_TOKEN_COOKIE_NAME))
                .andReturn();

        return loginResult.getResponse().getCookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);
    }

    private UUID createOrganization(Cookie authCookie, String name, String slug) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/organizations")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "slug": "%s"
                                }
                                """.formatted(name, slug)))
                .andExpect(status().isCreated())
                .andReturn();

        return extractIdFromResponse(result.getResponse().getContentAsString());
    }

    private UUID createApiService(
            Cookie authCookie,
            UUID organizationId,
            String name,
            String slug,
            String baseUrl,
            String internalAuthHeaderName,
            String internalSecret
    ) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/organizations/{organizationId}/services", organizationId)
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "slug": "%s",
                                  "base_url": "%s",
                                  "internal_auth_header_name": "%s",
                                  "internal_secret": "%s"
                                }
                                """.formatted(name, slug, baseUrl, internalAuthHeaderName, internalSecret)))
                .andExpect(status().isCreated())
                .andReturn();

        return extractIdFromResponse(result.getResponse().getContentAsString());
    }

    private UUID createApiConsumer(Cookie authCookie, UUID organizationId, String name, String type) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/organizations/{organizationId}/consumers", organizationId)
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "type": "%s"
                                }
                                """.formatted(name, type)))
                .andExpect(status().isCreated())
                .andReturn();

        return extractIdFromResponse(result.getResponse().getContentAsString());
    }

    private void createRouteRule(
            Cookie authCookie,
            UUID organizationId,
            UUID serviceId,
            String method,
            String pathPattern,
            String requiredScope
    ) throws Exception {
        mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules",
                        organizationId,
                        serviceId)
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "method": "%s",
                                  "path_pattern": "%s",
                                  "required_scope": "%s"
                                }
                                """.formatted(method, pathPattern, requiredScope)))
                .andExpect(status().isCreated());
    }

    private String createApiKey(
            Cookie authCookie,
            UUID organizationId,
            UUID serviceId,
            String name,
            String scope
    ) throws Exception {
        return createApiKeyWithId(authCookie, organizationId, serviceId, name, scope).key();
    }

    private CreatedApiKey createApiKeyWithId(
            Cookie authCookie,
            UUID organizationId,
            UUID serviceId,
            String name,
            String scope
    ) throws Exception {
        MvcResult result = mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys",
                        organizationId,
                        serviceId)
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "consumer_id": "%s",
                                  "name": "%s",
                                  "scopes": ["%s"]
                                }
                                """.formatted(consumerId, name, scope)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key").value(notNullValue()))
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        return new CreatedApiKey(extractIdFromResponse(responseBody), extractKeyFromResponse(responseBody));
    }

    private void createRateLimitPolicy(
            Cookie authCookie,
            UUID organizationId,
            UUID serviceId,
            UUID apiKeyId,
            int requestLimit,
            String windowUnit,
            int windowSize
    ) throws Exception {
        mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "request_limit": %d,
                                  "window_unit": "%s",
                                  "window_size": %d
                                }
                                """.formatted(requestLimit, windowUnit, windowSize)))
                .andExpect(status().isCreated());
    }

    private record CreatedApiKey(UUID id, String key) {
    }

    private static UUID extractIdFromResponse(String responseBody) {
        String idField = "\"id\":\"";
        int start = responseBody.indexOf(idField) + idField.length();
        int end = responseBody.indexOf('"', start);
        return UUID.fromString(responseBody.substring(start, end));
    }

    private static String extractKeyFromResponse(String responseBody) {
        String keyField = "\"key\":\"";
        int start = responseBody.indexOf(keyField) + keyField.length();
        int end = responseBody.indexOf('"', start);
        return responseBody.substring(start, end);
    }
}
