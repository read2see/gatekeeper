package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = "app.encryption.secret=abcdefghijklmnopqrstuvwxyz123456")
class UsageLogControllerIntegrationTest {

    private static final String SERVICE_SLUG = "usage-log-service";
    private static final String INTERNAL_AUTH_HEADER = "X-Internal-Token";
    private static final String INTERNAL_SECRET = "upstream-secret-token";

    private String orgSlug;

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private MembershipRepository membershipRepository;

    private Cookie ownerCookie;
    private UUID organizationId;
    private UUID serviceId;
    private UUID consumerId;
    private UUID apiKeyId;
    private String apiKey;

    @BeforeEach
    void setUp() throws Exception {
        wireMock.resetAll();
        orgSlug = "usage-log-controller-org-" + UUID.randomUUID();
        ownerCookie = loginUser("usage-log-owner-" + UUID.randomUUID() + "@example.com");
        organizationId = createOrganization(ownerCookie, "Usage Log Org", orgSlug);
        consumerId = createApiConsumer(ownerCookie, organizationId, "Usage Consumer", "INTERNAL");
        serviceId = createApiService(
                ownerCookie,
                organizationId,
                "Usage Service",
                SERVICE_SLUG,
                wireMock.baseUrl(),
                INTERNAL_AUTH_HEADER,
                INTERNAL_SECRET
        );
        createRouteRule(ownerCookie, organizationId, serviceId, "GET", "/v1/transactions/**", "transactions.read");

        CreatedApiKey createdApiKey = createApiKeyWithId(
                ownerCookie,
                organizationId,
                serviceId,
                "Usage Key",
                "transactions.read"
        );
        apiKeyId = createdApiKey.id();
        apiKey = createdApiKey.key();
    }

    @Test
    @DisplayName("Should allow org owner to list and get usage logs")
    void shouldAllowOrgOwnerToListAndGetUsageLogs() throws Exception {
        String requestId = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/owner", "{\"status\":\"ok\"}");
        proxyGateway("/v1/transactions/owner", requestId);

        MvcResult listResult = mockMvc.perform(get("/api/organizations/{organizationId}/usage-logs", organizationId)
                        .cookie(ownerCookie)
                        .param("search", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(requestId))
                .andExpect(jsonPath("$.data.items[0].status_code").value(200))
                .andExpect(jsonPath("$.data.items[0].service_id").value(serviceId.toString()))
                .andExpect(jsonPath("$.data.items[0].api_key_id").value(apiKeyId.toString()))
                .andReturn();

        UUID logId = extractIdFromResponse(listResult.getResponse().getContentAsString());

        mockMvc.perform(get("/api/organizations/{organizationId}/usage-logs/{logId}", organizationId, logId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(logId.toString()))
                .andExpect(jsonPath("$.request_id").value(requestId))
                .andExpect(jsonPath("$.path").value("/v1/transactions/owner"));
    }

    @Test
    @DisplayName("Should accept created alias when sorting usage logs")
    void shouldAcceptCreatedAliasWhenSortingUsageLogs() throws Exception {
        String requestId = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/sorted", "{\"status\":\"ok\"}");
        proxyGateway("/v1/transactions/sorted", requestId);

        mockMvc.perform(get("/api/organizations/{organizationId}/usage-logs", organizationId)
                        .cookie(ownerCookie)
                        .param("sort", "created,desc")
                        .param("search", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(requestId));
    }

    @Test
    @DisplayName("Should allow ORG_VIEWER to list usage logs")
    void shouldAllowOrgViewerToListUsageLogs() throws Exception {
        String viewerEmail = "usage-log-viewer-" + UUID.randomUUID() + "@example.com";
        Cookie viewerCookie = loginUser(viewerEmail);
        addOrgMember(viewerEmail, organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);

        String requestId = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/viewer", "{\"status\":\"ok\"}");
        proxyGateway("/v1/transactions/viewer", requestId);

        mockMvc.perform(get("/api/organizations/{organizationId}/usage-logs", organizationId)
                        .cookie(viewerCookie)
                        .param("search", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(requestId));
    }

    @Test
    @DisplayName("Should deny usage log access when user lacks org permission")
    void shouldDenyUsageLogAccessWithoutPermission() throws Exception {
        Cookie outsiderCookie = loginUser("usage-log-outsider-" + UUID.randomUUID() + "@example.com");

        mockMvc.perform(get("/api/organizations/{organizationId}/usage-logs", organizationId)
                        .cookie(outsiderCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        UUID missingLogId = UUID.randomUUID();
        mockMvc.perform(get("/api/organizations/{organizationId}/usage-logs/{logId}", organizationId, missingLogId)
                        .cookie(outsiderCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should filter usage logs by query parameters")
    void shouldFilterUsageLogsByQueryParameters() throws Exception {
        String successRequestId = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/filter-success", "{\"status\":\"ok\"}");
        proxyGateway("/v1/transactions/filter-success", successRequestId);

        String scopeRequestId = UUID.randomUUID().toString();
        String readOnlyKey = createApiKey(ownerCookie, organizationId, serviceId, "Read Only Key", "health.read");
        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/filter-scope", orgSlug, SERVICE_SLUG)
                        .header("X-Api-Key", readOnlyKey)
                        .header("X-Request-Id", scopeRequestId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("insufficient_scope"));

        mockMvc.perform(get("/api/organizations/{organizationId}/usage-logs", organizationId)
                        .cookie(ownerCookie)
                        .param("service_id", serviceId.toString())
                        .param("consumer_id", consumerId.toString())
                        .param("api_key_id", apiKeyId.toString())
                        .param("status_code", "200")
                        .param("rate_limited", "false")
                        .param("method", "GET")
                        .param("search", successRequestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(successRequestId));

        mockMvc.perform(get("/api/organizations/{organizationId}/usage-logs", organizationId)
                        .cookie(ownerCookie)
                        .param("status_code", "403")
                        .param("error_code", "insufficient_scope")
                        .param("search", scopeRequestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(scopeRequestId))
                .andExpect(jsonPath("$.data.items[0].error_code").value("insufficient_scope"));
    }

    @Test
    @DisplayName("Should return not found for usage log outside organization scope")
    void shouldReturnNotFoundForMissingUsageLog() throws Exception {
        mockMvc.perform(get("/api/organizations/{organizationId}/usage-logs/{logId}", organizationId, UUID.randomUUID())
                        .cookie(ownerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Usage log not found"));
    }

    private void proxyGateway(String upstreamPath, String requestId) throws Exception {
        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}{path}", orgSlug, SERVICE_SLUG, upstreamPath)
                        .header("X-Api-Key", apiKey)
                        .header("X-Request-Id", requestId))
                .andExpect(status().isOk());
    }

    private void stubUpstreamSuccess(String upstreamPath, String body) {
        wireMock.stubFor(get(urlEqualTo(upstreamPath))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    private Cookie loginUser(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Usage Log Test User"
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

    private void addOrgMember(String email, UUID organizationId, String roleCode) {
        User user = userRepository.findByEmail(email).orElseThrow();
        Organization organization = organizationRepository.findById(organizationId).orElseThrow();
        Role role = roleRepository.findByCode(roleCode).orElseThrow();

        Membership membership = new Membership();
        membership.setUser(user);
        membership.setOrganization(organization);
        membership.setRole(role);
        membership.setStatus(MembershipStatus.ACTIVE);
        membershipRepository.save(membership);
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
