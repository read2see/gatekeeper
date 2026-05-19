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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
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
class AdminUsageLogControllerIntegrationTest {

    private static final String SERVICE_SLUG = "admin-usage-log-service";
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
    private UUID serviceAId;
    private UUID consumerAId;
    private UUID apiKeyAId;
    private String apiKeyA;
    private UUID serviceBId;
    private UUID consumerBId;
    private UUID apiKeyBId;
    private String apiKeyB;

    @BeforeEach
    void setUp() throws Exception {
        wireMock.resetAll();
        orgASlug = "admin-usage-log-org-a-" + UUID.randomUUID();
        orgBSlug = "admin-usage-log-org-b-" + UUID.randomUUID();

        ownerCookie = loginUser("aul-owner-" + UUID.randomUUID() + "@example.com");
        platformAdminCookie = loginRegisteredUser(
                "aul-admin-" + UUID.randomUUID() + "@example.com",
                true
        );
        platformStaffCookie = loginRegisteredUserWithPlatformStaff(
                "aul-staff-" + UUID.randomUUID() + "@example.com"
        );

        organizationAId = createOrganization(ownerCookie, "Admin Usage Log Org A", orgASlug);
        consumerAId = createApiConsumer(ownerCookie, organizationAId, "Org A Consumer", "INTERNAL");
        serviceAId = createApiService(
                ownerCookie,
                organizationAId,
                "Org A Service",
                SERVICE_SLUG,
                wireMock.baseUrl(),
                INTERNAL_AUTH_HEADER,
                INTERNAL_SECRET
        );
        createRouteRule(ownerCookie, organizationAId, serviceAId, "GET", "/v1/transactions/**", "transactions.read");
        CreatedApiKey createdApiKeyA = createApiKeyWithId(
                ownerCookie,
                organizationAId,
                serviceAId,
                consumerAId,
                "Org A Key",
                "transactions.read"
        );
        apiKeyAId = createdApiKeyA.id();
        apiKeyA = createdApiKeyA.key();

        organizationBId = createOrganization(ownerCookie, "Admin Usage Log Org B", orgBSlug);
        consumerBId = createApiConsumer(ownerCookie, organizationBId, "Org B Consumer", "INTERNAL");
        serviceBId = createApiService(
                ownerCookie,
                organizationBId,
                "Org B Service",
                SERVICE_SLUG,
                wireMock.baseUrl(),
                INTERNAL_AUTH_HEADER,
                INTERNAL_SECRET
        );
        createRouteRule(ownerCookie, organizationBId, serviceBId, "GET", "/v1/transactions/**", "transactions.read");
        CreatedApiKey createdApiKeyB = createApiKeyWithId(
                ownerCookie,
                organizationBId,
                serviceBId,
                consumerBId,
                "Org B Key",
                "transactions.read"
        );
        apiKeyBId = createdApiKeyB.id();
        apiKeyB = createdApiKeyB.key();
    }

    @Test
    @DisplayName("Should allow platform admin to list usage logs across organizations")
    void shouldAllowPlatformAdminToListCrossOrgUsageLogs() throws Exception {
        String requestIdA = UUID.randomUUID().toString();
        String requestIdB = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/org-a", "{\"status\":\"ok\"}");
        stubUpstreamSuccess("/v1/transactions/org-b", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/org-a", apiKeyA, requestIdA);
        proxyGateway(orgBSlug, "/v1/transactions/org-b", apiKeyB, requestIdB);

        mockMvc.perform(get("/api/admin/usage-logs")
                        .cookie(platformAdminCookie)
                        .param("search", requestIdA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].organization_id").value(organizationAId.toString()));

        mockMvc.perform(get("/api/admin/usage-logs")
                        .cookie(platformAdminCookie)
                        .param("search", requestIdB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].organization_id").value(organizationBId.toString()));
    }

    @Test
    @DisplayName("Should accept created alias when sorting platform usage logs")
    void shouldAcceptCreatedAliasWhenSortingPlatformUsageLogs() throws Exception {
        String requestId = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/platform-sorted", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/platform-sorted", apiKeyA, requestId);

        mockMvc.perform(get("/api/admin/usage-logs")
                        .cookie(platformAdminCookie)
                        .param("sort", "created,desc")
                        .param("search", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(requestId));
    }

    @Test
    @DisplayName("Should filter usage logs by organization_id")
    void shouldFilterUsageLogsByOrganizationId() throws Exception {
        String requestIdA = UUID.randomUUID().toString();
        String requestIdB = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/filter-a", "{\"status\":\"ok\"}");
        stubUpstreamSuccess("/v1/transactions/filter-b", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/filter-a", apiKeyA, requestIdA);
        proxyGateway(orgBSlug, "/v1/transactions/filter-b", apiKeyB, requestIdB);

        mockMvc.perform(get("/api/admin/usage-logs")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationAId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(requestIdA))
                .andExpect(jsonPath("$.data.items[0].organization_id").value(organizationAId.toString()))
                .andExpect(jsonPath("$.data.items[0].organization_name").value("Admin Usage Log Org A"));
    }

    @Test
    @DisplayName("Should return usage log detail with organization context")
    void shouldReturnUsageLogDetailWithOrganizationContext() throws Exception {
        String requestId = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/detail", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/detail", apiKeyA, requestId);

        MvcResult listResult = mockMvc.perform(get("/api/admin/usage-logs")
                        .cookie(platformAdminCookie)
                        .param("search", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andReturn();

        UUID logId = extractIdFromResponse(listResult.getResponse().getContentAsString());

        mockMvc.perform(get("/api/admin/usage-logs/{usageLogId}", logId)
                        .cookie(platformAdminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(logId.toString()))
                .andExpect(jsonPath("$.data.request_id").value(requestId))
                .andExpect(jsonPath("$.data.organization_id").value(organizationAId.toString()))
                .andExpect(jsonPath("$.data.organization_name").value("Admin Usage Log Org A"))
                .andExpect(jsonPath("$.data.path").value("/v1/transactions/detail"));
    }

    @Test
    @DisplayName("Should allow platform staff to view usage logs")
    void shouldAllowPlatformStaffToViewUsageLogs() throws Exception {
        String requestId = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/staff", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/staff", apiKeyA, requestId);

        mockMvc.perform(get("/api/admin/usage-logs")
                        .cookie(platformStaffCookie)
                        .param("search", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(requestId));
    }

    @Test
    @DisplayName("Should deny usage log access when user lacks platform permission")
    void shouldDenyUsageLogAccessWithoutPlatformPermission() throws Exception {
        Cookie regularUserCookie = loginRegisteredUser(
                "aul-regular-" + UUID.randomUUID() + "@example.com",
                false
        );

        mockMvc.perform(get("/api/admin/usage-logs").cookie(regularUserCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/usage-logs/{usageLogId}", UUID.randomUUID())
                        .cookie(regularUserCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should filter usage logs by query parameters")
    void shouldFilterUsageLogsByQueryParameters() throws Exception {
        String successRequestId = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/admin-filter-success", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/admin-filter-success", apiKeyA, successRequestId);

        String scopeRequestId = UUID.randomUUID().toString();
        String readOnlyKey = createApiKey(
                ownerCookie,
                organizationAId,
                serviceAId,
                consumerAId,
                "Admin Read Only Key",
                "health.read"
        );
        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}/v1/transactions/admin-filter-scope", orgASlug, SERVICE_SLUG)
                        .header("X-Api-Key", readOnlyKey)
                        .header("X-Request-Id", scopeRequestId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("insufficient_scope"));

        mockMvc.perform(get("/api/admin/usage-logs")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationAId.toString())
                        .param("service_id", serviceAId.toString())
                        .param("consumer_id", consumerAId.toString())
                        .param("api_key_id", apiKeyAId.toString())
                        .param("status_code", "200")
                        .param("rate_limited", "false")
                        .param("method", "GET")
                        .param("search", successRequestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(successRequestId));

        mockMvc.perform(get("/api/admin/usage-logs")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationAId.toString())
                        .param("status_code", "403")
                        .param("error_code", "insufficient_scope")
                        .param("search", scopeRequestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(scopeRequestId))
                .andExpect(jsonPath("$.data.items[0].error_code").value("insufficient_scope"));
    }

    @Test
    @DisplayName("Should filter usage logs by created_at range")
    void shouldFilterUsageLogsByCreatedAtRange() throws Exception {
        String requestId = UUID.randomUUID().toString();
        stubUpstreamSuccess("/v1/transactions/date-range", "{\"status\":\"ok\"}");
        proxyGateway(orgASlug, "/v1/transactions/date-range", apiKeyA, requestId);

        LocalDateTime from = LocalDateTime.now().minusMinutes(5);
        LocalDateTime to = LocalDateTime.now().plusMinutes(5);
        DateTimeFormatter formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

        mockMvc.perform(get("/api/admin/usage-logs")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationAId.toString())
                        .param("created_from", from.format(formatter))
                        .param("created_to", to.format(formatter))
                        .param("search", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].request_id").value(requestId));

        mockMvc.perform(get("/api/admin/usage-logs")
                        .cookie(platformAdminCookie)
                        .param("organization_id", organizationAId.toString())
                        .param("created_from", to.plusMinutes(1).format(formatter))
                        .param("search", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));
    }

    @Test
    @DisplayName("Should return not found for missing usage log")
    void shouldReturnNotFoundForMissingUsageLog() throws Exception {
        mockMvc.perform(get("/api/admin/usage-logs/{usageLogId}", UUID.randomUUID())
                        .cookie(platformAdminCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Usage log not found"));
    }

    private void proxyGateway(String orgSlug, String upstreamPath, String apiKey, String requestId) throws Exception {
        mockMvc.perform(get("/gateway/{orgSlug}/{serviceSlug}{path}", orgSlug, SERVICE_SLUG, upstreamPath)
                        .header("X-Api-Key", apiKey)
                        .header("X-Request-Id", requestId))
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
                                  "full_name": "Admin Usage Log Test User"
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
        return createApiKeyWithId(authCookie, organizationId, serviceId, consumerId, name, scope).key();
    }

    private CreatedApiKey createApiKeyWithId(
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

        String responseBody = result.getResponse().getContentAsString();
        return new CreatedApiKey(extractIdFromResponse(responseBody), extractKeyFromResponse(responseBody));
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
