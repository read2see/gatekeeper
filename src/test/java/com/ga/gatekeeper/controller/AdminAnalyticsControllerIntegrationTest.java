package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.JwtUtils;
import com.ga.gatekeeper.seed.PlatformRoleSeeder;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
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
class AdminAnalyticsControllerIntegrationTest {

    private static final String SERVICE_SLUG = "admin-analytics-service";
    private static final String INTERNAL_AUTH_HEADER = "X-Internal-Token";
    private static final String INTERNAL_SECRET = "upstream-secret-token";

    private String orgASlug;
    private String orgBSlug;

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
    private UserPlatformRoleRepository userPlatformRoleRepository;

    private Cookie ownerCookie;
    private Cookie platformAdminCookie;
    private Cookie platformStaffCookie;
    private UUID organizationAId;
    private UUID organizationBId;
    private String apiKeyA;
    private String apiKeyB;

    @BeforeEach
    void setUp() throws Exception {
        wireMock.resetAll();
        orgASlug = "admin-analytics-org-a-" + UUID.randomUUID();
        orgBSlug = "admin-analytics-org-b-" + UUID.randomUUID();

        ownerCookie = loginUser("aa-owner-" + UUID.randomUUID() + "@example.com");
        platformAdminCookie = loginRegisteredUser(
                "aa-admin-" + UUID.randomUUID() + "@example.com",
                true
        );
        platformStaffCookie = loginRegisteredUserWithPlatformStaff(
                "aa-staff-" + UUID.randomUUID() + "@example.com"
        );

        organizationAId = createOrganization(ownerCookie, "Admin Analytics Org A", orgASlug);
        UUID consumerAId = createApiConsumer(ownerCookie, organizationAId, "Org A Consumer", "INTERNAL");
        UUID serviceAId = createApiService(
                ownerCookie,
                organizationAId,
                "Org A Service",
                SERVICE_SLUG,
                wireMock.baseUrl(),
                INTERNAL_AUTH_HEADER,
                INTERNAL_SECRET
        );
        createRouteRule(ownerCookie, organizationAId, serviceAId, "GET", "/v1/transactions/**", "transactions.read");
        apiKeyA = createApiKey(
                ownerCookie,
                organizationAId,
                serviceAId,
                consumerAId,
                "Org A Key",
                "transactions.read"
        );

        organizationBId = createOrganization(ownerCookie, "Admin Analytics Org B", orgBSlug);
        UUID consumerBId = createApiConsumer(ownerCookie, organizationBId, "Org B Consumer", "INTERNAL");
        UUID serviceBId = createApiService(
                ownerCookie,
                organizationBId,
                "Org B Service",
                SERVICE_SLUG,
                wireMock.baseUrl(),
                INTERNAL_AUTH_HEADER,
                INTERNAL_SECRET
        );
        createRouteRule(ownerCookie, organizationBId, serviceBId, "GET", "/v1/transactions/**", "transactions.read");
        apiKeyB = createApiKey(
                ownerCookie,
                organizationBId,
                serviceBId,
                consumerBId,
                "Org B Key",
                "transactions.read"
        );
    }

    @Test
    @DisplayName("Should aggregate overview across organizations")
    void shouldAggregateOverviewAcrossOrganizations() throws Exception {
        stubUpstreamSuccess("/v1/transactions/overview-a", "{\"status\":\"ok\"}");
        stubUpstreamSuccess("/v1/transactions/overview-b", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/overview-a", apiKeyA);
        proxyGateway(orgBSlug, "/v1/transactions/overview-b", apiKeyB);

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .cookie(platformAdminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.successful_requests", greaterThanOrEqualTo(2)));

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationAId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests").value(1));

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationBId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests").value(1));
    }

    @Test
    @DisplayName("Should filter overview by organization_id")
    void shouldFilterOverviewByOrganizationId() throws Exception {
        stubUpstreamSuccess("/v1/transactions/filter-a", "{\"status\":\"ok\"}");
        stubUpstreamSuccess("/v1/transactions/filter-b", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/filter-a", apiKeyA);
        proxyGateway(orgBSlug, "/v1/transactions/filter-b", apiKeyB);

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationAId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests").value(1))
                .andExpect(jsonPath("$.data.successful_requests").value(1));

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationBId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests").value(1))
                .andExpect(jsonPath("$.data.successful_requests").value(1));
    }

    @Test
    @DisplayName("Should return time series buckets for HOUR, DAY, and MONTH")
    void shouldReturnTimeSeriesBuckets() throws Exception {
        stubUpstreamSuccess("/v1/transactions/timeseries-a", "{\"status\":\"ok\"}");
        stubUpstreamSuccess("/v1/transactions/timeseries-b", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/timeseries-a", apiKeyA);
        proxyGateway(orgBSlug, "/v1/transactions/timeseries-b", apiKeyB);

        for (String bucket : new String[]{"HOUR", "DAY", "MONTH"}) {
            mockMvc.perform(get("/api/admin/analytics/timeseries")
                            .cookie(platformAdminCookie)
                            .param("bucket", bucket))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.bucket").value(bucket))
                    .andExpect(jsonPath("$.data.points", notNullValue()))
                    .andExpect(jsonPath("$.data.points", hasSize(greaterThanOrEqualTo(1))))
                    .andExpect(jsonPath("$.data.points[0].bucket_start").exists())
                    .andExpect(jsonPath("$.data.points[0].request_count", greaterThanOrEqualTo(1)));
        }
    }

    @Test
    @DisplayName("Should filter time series by organization_id")
    void shouldFilterTimeSeriesByOrganizationId() throws Exception {
        stubUpstreamSuccess("/v1/transactions/ts-filter-a", "{\"status\":\"ok\"}");
        stubUpstreamSuccess("/v1/transactions/ts-filter-b", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/ts-filter-a", apiKeyA);
        proxyGateway(orgBSlug, "/v1/transactions/ts-filter-b", apiKeyB);

        mockMvc.perform(get("/api/admin/analytics/timeseries")
                        .cookie(platformAdminCookie)
                        .param("bucket", "HOUR")
                        .param("organization_id", organizationAId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.points[0].request_count").value(1));
    }

    @Test
    @DisplayName("Should accept browser ISO instant date filters on all admin analytics endpoints")
    void shouldAcceptIsoInstantDateFiltersOnAdminAnalyticsEndpoints() throws Exception {
        stubUpstreamSuccess("/v1/transactions/instant-range", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/instant-range", apiKeyA);

        String createdFrom = Instant.now().minus(1, ChronoUnit.DAYS).toString();
        String createdTo = Instant.now().plus(1, ChronoUnit.DAYS).toString();

        for (String path : new String[]{
                "/api/admin/analytics/overview",
                "/api/admin/analytics/timeseries",
                "/api/admin/analytics/breakdown/api-keys",
                "/api/admin/analytics/breakdown/consumers",
                "/api/admin/analytics/breakdown/services",
                "/api/admin/analytics/breakdown/organizations",
                "/api/admin/analytics/breakdown/top-paths",
                "/api/admin/analytics/breakdown/slowest-paths",
                "/api/admin/analytics/breakdown/status-codes"
        }) {
            MockHttpServletRequestBuilder request = get(path)
                    .cookie(platformAdminCookie)
                    .param("organization_id", organizationAId.toString())
                    .param("created_from", createdFrom)
                    .param("created_to", createdTo);

            if (path.endsWith("/timeseries")) {
                request.param("bucket", "HOUR");
            }

            mockMvc.perform(request)
                    .andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("Should allow platform staff to view analytics")
    void shouldAllowPlatformStaffToViewAnalytics() throws Exception {
        stubUpstreamSuccess("/v1/transactions/staff", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/staff", apiKeyA);

        mockMvc.perform(get("/api/admin/analytics/overview")
                        .cookie(platformStaffCookie)
                        .param("organization_id", organizationAId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_requests").value(1));

        mockMvc.perform(get("/api/admin/analytics/timeseries")
                        .cookie(platformStaffCookie)
                        .param("organization_id", organizationAId.toString())
                        .param("bucket", "HOUR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.points[0].request_count", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("Should deny analytics access when user lacks platform permission")
    void shouldDenyAnalyticsAccessWithoutPlatformPermission() throws Exception {
        Cookie regularUserCookie = loginRegisteredUser(
                "aa-regular-" + UUID.randomUUID() + "@example.com",
                false
        );

        mockMvc.perform(get("/api/admin/analytics/overview").cookie(regularUserCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/analytics/timeseries")
                        .cookie(regularUserCookie)
                        .param("bucket", "HOUR"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should reject time series request without bucket")
    void shouldRejectTimeSeriesWithoutBucket() throws Exception {
        mockMvc.perform(get("/api/admin/analytics/timeseries")
                        .cookie(platformAdminCookie))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should aggregate organization breakdown across tenants")
    void shouldAggregateOrganizationBreakdownAcrossTenants() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        stubUpstreamSuccess("/v1/transactions/org-breakdown-a-" + suffix, "{\"status\":\"ok\"}");
        stubUpstreamSuccess("/v1/transactions/org-breakdown-b-" + suffix, "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/org-breakdown-a-" + suffix, apiKeyA);
        proxyGateway(orgBSlug, "/v1/transactions/org-breakdown-b-" + suffix, apiKeyB);

        mockMvc.perform(get("/api/admin/analytics/breakdown/organizations")
                        .cookie(platformAdminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(greaterThanOrEqualTo(2))));

        mockMvc.perform(get("/api/admin/analytics/breakdown/organizations")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationAId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].organization_id").value(organizationAId.toString()))
                .andExpect(jsonPath("$.data.items[0].organization_name").value("Admin Analytics Org A"))
                .andExpect(jsonPath("$.data.items[0].request_count").value(greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/admin/analytics/breakdown/organizations")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationBId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].organization_id").value(organizationBId.toString()))
                .andExpect(jsonPath("$.data.items[0].request_count").value(greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("Should return service breakdown scoped by organization")
    void shouldReturnServiceBreakdownAcrossOrganizations() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        stubUpstreamSuccess("/v1/transactions/service-breakdown-a-" + suffix, "{\"status\":\"ok\"}");
        stubUpstreamSuccess("/v1/transactions/service-breakdown-b-" + suffix, "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/service-breakdown-a-" + suffix, apiKeyA);
        proxyGateway(orgBSlug, "/v1/transactions/service-breakdown-b-" + suffix, apiKeyB);

        mockMvc.perform(get("/api/admin/analytics/breakdown/services")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationAId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].service_name").value("Org A Service"))
                .andExpect(jsonPath("$.data.items[0].request_count").value(greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/admin/analytics/breakdown/services")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationBId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].service_name").value("Org B Service"))
                .andExpect(jsonPath("$.data.items[0].request_count").value(greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("Should order top paths by request count within an organization")
    void shouldOrderTopPathsAcrossOrganizations() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String orgSlug = "admin-analytics-top-paths-" + suffix;
        UUID organizationId = createOrganization(ownerCookie, "Top Paths Org " + suffix, orgSlug);
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Top Paths Consumer", "INTERNAL");
        UUID serviceId = createApiService(
                ownerCookie,
                organizationId,
                "Top Paths Service",
                SERVICE_SLUG,
                wireMock.baseUrl(),
                INTERNAL_AUTH_HEADER,
                INTERNAL_SECRET
        );
        createRouteRule(ownerCookie, organizationId, serviceId, "GET", "/v1/transactions/**", "transactions.read");
        String apiKey = createApiKey(
                ownerCookie,
                organizationId,
                serviceId,
                consumerId,
                "Top Paths Key",
                "transactions.read"
        );

        String topPath = "/v1/transactions/top-path-a-" + suffix;
        String otherPath = "/v1/transactions/top-path-b-" + suffix;

        stubUpstreamSuccess(topPath, "{\"status\":\"ok\"}");
        stubUpstreamSuccess(otherPath, "{\"status\":\"ok\"}");

        proxyGateway(orgSlug, topPath, apiKey);
        proxyGateway(orgSlug, topPath, apiKey);
        proxyGateway(orgSlug, otherPath, apiKey);

        mockMvc.perform(get("/api/admin/analytics/breakdown/top-paths")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationId.toString())
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.items[0].path").value(topPath))
                .andExpect(jsonPath("$.data.items[0].request_count").value(2))
                .andExpect(jsonPath("$.data.items[1].path").value(otherPath))
                .andExpect(jsonPath("$.data.items[1].request_count").value(1));
    }

    @Test
    @DisplayName("Should allow platform staff to view breakdown endpoints")
    void shouldAllowPlatformStaffToViewBreakdowns() throws Exception {
        stubUpstreamSuccess("/v1/transactions/staff-breakdown", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/staff-breakdown", apiKeyA);

        mockMvc.perform(get("/api/admin/analytics/breakdown/status-codes")
                        .cookie(platformStaffCookie)
                        .param("organization_id", organizationAId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("Should deny breakdown access when user lacks platform permission")
    void shouldDenyBreakdownAccessWithoutPlatformPermission() throws Exception {
        Cookie regularUserCookie = loginRegisteredUser(
                "aa-breakdown-regular-" + UUID.randomUUID() + "@example.com",
                false
        );

        mockMvc.perform(get("/api/admin/analytics/breakdown/organizations").cookie(regularUserCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/analytics/breakdown/services").cookie(regularUserCookie))
                .andExpect(status().isForbidden());
    }

    private void proxyGateway(String orgSlug, String upstreamPath, String apiKey) throws Exception {
        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}{path}", orgSlug, SERVICE_SLUG, upstreamPath)
                        .header("X-Api-Key", apiKey)
                        .header("X-Request-Id", UUID.randomUUID().toString()))
                .andExpect(status().isOk());
    }

    private void stubUpstreamSuccess(String upstreamPath, String body) {
        wireMock.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo(upstreamPath))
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
                                  "full_name": "Admin Analytics Test User"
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

    private Cookie loginRegisteredUser(String email, boolean assignPlatformAdmin) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Platform Admin Test User"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);

        if (assignPlatformAdmin) {
            assignPlatformAdminRole(user);
        }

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

    private Cookie loginRegisteredUserWithPlatformStaff(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Platform Staff Test User"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
        assignPlatformStaffRole(user);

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

    private void assignPlatformAdminRole(User user) {
        Role platformAdmin = roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_ADMIN_CODE)
                .orElseGet(() -> {
                    Role role = new Role();
                    role.setName("Platform Administrator");
                    role.setCode(PlatformRoleSeeder.PLATFORM_ADMIN_CODE);
                    role.setScopeType(ScopeType.PLATFORM);
                    role.setSystemRole(true);
                    return roleRepository.save(role);
                });

        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(user);
        assignment.setRole(platformAdmin);
        userPlatformRoleRepository.save(assignment);
    }

    private void assignPlatformStaffRole(User user) {
        Role platformStaff = roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_STAFF_CODE)
                .orElseGet(() -> {
                    Role role = new Role();
                    role.setName("Platform Staff");
                    role.setCode(PlatformRoleSeeder.PLATFORM_STAFF_CODE);
                    role.setScopeType(ScopeType.PLATFORM);
                    role.setSystemRole(true);
                    return roleRepository.save(role);
                });

        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(user);
        assignment.setRole(platformStaff);
        userPlatformRoleRepository.save(assignment);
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
            UUID consumerId,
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

        return extractKeyFromResponse(result.getResponse().getContentAsString());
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
