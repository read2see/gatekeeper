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

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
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
class AnalyticsControllerIntegrationTest {

    private static final String SERVICE_SLUG = "analytics-service";
    private static final String INTERNAL_AUTH_HEADER = "X-Internal-Token";
    private static final String INTERNAL_SECRET = "upstream-secret-token";
    private static final DateTimeFormatter DATE_TIME_PARAM_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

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
        orgSlug = "analytics-controller-org-" + UUID.randomUUID();
        ownerCookie = loginUser("analytics-owner-" + UUID.randomUUID() + "@example.com");
        organizationId = createOrganization(ownerCookie, "Analytics Org", orgSlug);
        consumerId = createApiConsumer(ownerCookie, organizationId, "Analytics Consumer", "INTERNAL");
        serviceId = createApiService(
                ownerCookie,
                organizationId,
                "Analytics Service",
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
                "Analytics Key",
                "transactions.read"
        );
        apiKeyId = createdApiKey.id();
        apiKey = createdApiKey.key();
    }

    @Test
    @DisplayName("Should allow org owner to fetch overview with success and failure counts")
    void shouldAllowOrgOwnerToFetchOverview() throws Exception {
        stubUpstreamSuccess("/v1/transactions/overview-success", "{\"status\":\"ok\"}");
        proxyGateway("/v1/transactions/overview-success", UUID.randomUUID().toString());

        String scopeRequestId = UUID.randomUUID().toString();
        String readOnlyKey = createApiKey(ownerCookie, organizationId, serviceId, "Read Only Key", "health.read");
        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/overview-failure", orgSlug, SERVICE_SLUG)
                        .header("X-Api-Key", readOnlyKey)
                        .header("X-Request-Id", scopeRequestId))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/overview", organizationId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests").value(2))
                .andExpect(jsonPath("$.data.successful_requests").value(1))
                .andExpect(jsonPath("$.data.failed_requests").value(1))
                .andExpect(jsonPath("$.data.error_rate", greaterThan(0.0)));
    }

    @Test
    @DisplayName("Should allow ORG_VIEWER to fetch analytics")
    void shouldAllowOrgViewerToFetchAnalytics() throws Exception {
        String viewerEmail = "analytics-viewer-" + UUID.randomUUID() + "@example.com";
        Cookie viewerCookie = loginUser(viewerEmail);
        addOrgMember(viewerEmail, organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);

        stubUpstreamSuccess("/v1/transactions/viewer", "{\"status\":\"ok\"}");
        proxyGateway("/v1/transactions/viewer", UUID.randomUUID().toString());

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/overview", organizationId)
                        .cookie(viewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests").value(1));
    }

    @Test
    @DisplayName("Should deny analytics access when user lacks org permission")
    void shouldDenyAnalyticsAccessWithoutPermission() throws Exception {
        Cookie outsiderCookie = loginUser("analytics-outsider-" + UUID.randomUUID() + "@example.com");

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/overview", organizationId)
                        .cookie(outsiderCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should constrain analytics results with filters")
    void shouldFilterAnalyticsResults() throws Exception {
        stubUpstreamSuccess("/v1/transactions/filter-success", "{\"status\":\"ok\"}");
        proxyGateway("/v1/transactions/filter-success", UUID.randomUUID().toString());

        String scopeRequestId = UUID.randomUUID().toString();
        String readOnlyKey = createApiKey(ownerCookie, organizationId, serviceId, "Filter Key", "health.read");
        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/filter-failure", orgSlug, SERVICE_SLUG)
                        .header("X-Api-Key", readOnlyKey)
                        .header("X-Request-Id", scopeRequestId))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/overview", organizationId)
                        .cookie(ownerCookie)
                        .param("status_code", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests").value(1))
                .andExpect(jsonPath("$.data.failed_requests").value(0));

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/breakdown/status-codes", organizationId)
                        .cookie(ownerCookie)
                        .param("status_code", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].status_code").value(200))
                .andExpect(jsonPath("$.data.items[0].request_count").value(1));
    }

    @Test
    @DisplayName("Should exclude usage logs from other organizations")
    void shouldExcludeCrossOrgUsageLogs() throws Exception {
        stubUpstreamSuccess("/v1/transactions/cross-org", "{\"status\":\"ok\"}");
        proxyGateway("/v1/transactions/cross-org", UUID.randomUUID().toString());

        String otherOrgSlug = "analytics-other-org-" + UUID.randomUUID();
        UUID otherOrganizationId = createOrganization(ownerCookie, "Other Analytics Org", otherOrgSlug);

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/overview", otherOrganizationId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests").value(0))
                .andExpect(jsonPath("$.data.error_rate").value(0.0));

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/breakdown/services", otherOrganizationId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", empty()));
    }

    @Test
    @DisplayName("Should return time series buckets for proxied requests")
    void shouldReturnTimeSeriesBuckets() throws Exception {
        stubUpstreamSuccess("/v1/transactions/timeseries-a", "{\"status\":\"ok\"}");
        stubUpstreamSuccess("/v1/transactions/timeseries-b", "{\"status\":\"ok\"}");
        proxyGateway("/v1/transactions/timeseries-a", UUID.randomUUID().toString());
        proxyGateway("/v1/transactions/timeseries-b", UUID.randomUUID().toString());

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/timeseries", organizationId)
                        .cookie(ownerCookie)
                        .param("bucket", "HOUR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bucket").value("HOUR"))
                .andExpect(jsonPath("$.data.points", notNullValue()))
                .andExpect(jsonPath("$.data.points", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.points[0].bucket_start").exists())
                .andExpect(jsonPath("$.data.points[0].request_count", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("Should order top paths by request count descending")
    void shouldOrderTopPathsByRequestCount() throws Exception {
        stubUpstreamSuccess("/v1/transactions/top-path-a", "{\"status\":\"ok\"}");
        stubUpstreamSuccess("/v1/transactions/top-path-b", "{\"status\":\"ok\"}");

        proxyGateway("/v1/transactions/top-path-a", UUID.randomUUID().toString());
        proxyGateway("/v1/transactions/top-path-a", UUID.randomUUID().toString());
        proxyGateway("/v1/transactions/top-path-b", UUID.randomUUID().toString());

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/breakdown/top-paths", organizationId)
                        .cookie(ownerCookie)
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.items[0].path").value("/v1/transactions/top-path-a"))
                .andExpect(jsonPath("$.data.items[0].request_count").value(2))
                .andExpect(jsonPath("$.data.items[1].path").value("/v1/transactions/top-path-b"))
                .andExpect(jsonPath("$.data.items[1].request_count").value(1));
    }

    @Test
    @DisplayName("Should order slowest paths by average response time descending")
    void shouldOrderSlowestPathsByAverageResponseTime() throws Exception {
        wireMock.stubFor(get(urlEqualTo("/v1/transactions/slow-path"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withFixedDelay(400)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":\"ok\"}")));
        wireMock.stubFor(get(urlEqualTo("/v1/transactions/fast-path"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withFixedDelay(50)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":\"ok\"}")));

        proxyGateway("/v1/transactions/fast-path", UUID.randomUUID().toString());
        proxyGateway("/v1/transactions/slow-path", UUID.randomUUID().toString());

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/breakdown/slowest-paths", organizationId)
                        .cookie(ownerCookie)
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.items[0].path").value("/v1/transactions/slow-path"))
                .andExpect(jsonPath("$.data.items[0].average_response_time_ms", greaterThan(100.0)))
                .andExpect(jsonPath("$.data.items[1].path").value("/v1/transactions/fast-path"));
    }

    @Test
    @DisplayName("Should return empty analytics for future date range")
    void shouldReturnEmptyAnalyticsForFutureDateRange() throws Exception {
        stubUpstreamSuccess("/v1/transactions/future-range", "{\"status\":\"ok\"}");
        proxyGateway("/v1/transactions/future-range", UUID.randomUUID().toString());

        LocalDateTime futureFrom = LocalDateTime.now().plusDays(1);
        LocalDateTime futureTo = LocalDateTime.now().plusDays(2);

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/overview", organizationId)
                        .cookie(ownerCookie)
                        .param("created_from", futureFrom.format(DATE_TIME_PARAM_FORMAT))
                        .param("created_to", futureTo.format(DATE_TIME_PARAM_FORMAT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests").value(0))
                .andExpect(jsonPath("$.data.error_rate").value(0.0));

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/timeseries", organizationId)
                        .cookie(ownerCookie)
                        .param("bucket", "HOUR")
                        .param("created_from", futureFrom.format(DATE_TIME_PARAM_FORMAT))
                        .param("created_to", futureTo.format(DATE_TIME_PARAM_FORMAT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.points", empty()));

        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/breakdown/services", organizationId)
                        .cookie(ownerCookie)
                        .param("created_from", futureFrom.format(DATE_TIME_PARAM_FORMAT))
                        .param("created_to", futureTo.format(DATE_TIME_PARAM_FORMAT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", empty()));
    }

    @Test
    @DisplayName("Should reject time series request without bucket")
    void shouldRejectTimeSeriesWithoutBucket() throws Exception {
        mockMvc.perform(get("/api/organizations/{organizationId}/analytics/timeseries", organizationId)
                        .cookie(ownerCookie))
                .andExpect(status().isBadRequest());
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
                                  "full_name": "Analytics Test User"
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
