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
import com.ga.gatekeeper.security.JwtUtils;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "app.encryption.secret=abcdefghijklmnopqrstuvwxyz123456")
class ApiRateLimitPolicyIntegrationTest {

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

    @Test
    @DisplayName("Should create, get, update, toggle status, and delete rate limit policy")
    void shouldManageRateLimitPolicyLifecycle() throws Exception {
        Cookie ownerCookie = loginUser("rate-limit-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Rate Limit Org", "rate-limit-org");
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Rate Limit Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Rate Limit Service", "rate-limit-service");
        UUID apiKeyId = createApiKey(ownerCookie, organizationId, serviceId, consumerId, "Rate Limit Key", "api.read");

        mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "request_limit": 100,
                                  "window_unit": "MINUTES",
                                  "window_size": 1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.api_key_id").value(apiKeyId.toString()))
                .andExpect(jsonPath("$.request_limit").value(100))
                .andExpect(jsonPath("$.window_unit").value("MINUTES"))
                .andExpect(jsonPath("$.window_size").value(1))
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.request_limit").value(100))
                .andExpect(jsonPath("$.window_unit").value("MINUTES"));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "request_limit": 50,
                                  "window_unit": "HOURS",
                                  "window_size": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.request_limit").value(50))
                .andExpect(jsonPath("$.window_unit").value("HOURS"))
                .andExpect(jsonPath("$.window_size").value(2))
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy/status",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "active": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.request_limit").value(50));

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should reject duplicate rate limit policy creation with 409")
    void shouldRejectDuplicatePolicy() throws Exception {
        Cookie ownerCookie = loginUser("rate-limit-dup-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Rate Limit Dup Org", "rate-limit-dup-org");
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Dup Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Dup Service", "rate-limit-dup-service");
        UUID apiKeyId = createApiKey(ownerCookie, organizationId, serviceId, consumerId, "Dup Key", "api.read");

        createRateLimitPolicy(ownerCookie, organizationId, serviceId, apiKeyId, 10, "SECONDS", 1);

        mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "request_limit": 20,
                                  "window_unit": "MINUTES",
                                  "window_size": 1
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("A rate limit policy already exists for this API key"));
    }

    @Test
    @DisplayName("Should allow ORG_DEVELOPER to manage rate limit policies")
    void shouldAllowDeveloperToManageRateLimitPolicies() throws Exception {
        Cookie ownerCookie = loginUser("rate-limit-dev-owner@example.com");
        Cookie developerCookie = loginUser("rate-limit-developer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Rate Limit Dev Org", "rate-limit-dev-org");
        addOrgMember("rate-limit-developer@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Dev Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Dev Service", "rate-limit-dev-service");
        UUID apiKeyId = createApiKey(ownerCookie, organizationId, serviceId, consumerId, "Dev Key", "api.read");

        mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "request_limit": 25,
                                  "window_unit": "MINUTES",
                                  "window_size": 1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.request_limit").value(25));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "request_limit": 30
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.request_limit").value(30));

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(developerCookie))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should allow ORG_VIEWER to read but deny rate limit policy mutations")
    void shouldEnforceViewerReadOnlyAccess() throws Exception {
        Cookie ownerCookie = loginUser("rate-limit-viewer-owner@example.com");
        Cookie viewerCookie = loginUser("rate-limit-viewer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Rate Limit Viewer Org", "rate-limit-viewer-org");
        addOrgMember("rate-limit-viewer@example.com", organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Viewer Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Viewer Service", "rate-limit-viewer-service");
        UUID apiKeyId = createApiKey(ownerCookie, organizationId, serviceId, consumerId, "Viewer Key", "api.read");

        createRateLimitPolicy(ownerCookie, organizationId, serviceId, apiKeyId, 5, "MINUTES", 1);

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(viewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.request_limit").value(5));

        mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "request_limit": 1,
                                  "window_unit": "SECONDS",
                                  "window_size": 1
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "request_limit": 10
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(viewerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should deny cross-org and non-member access to rate limit policies")
    void shouldDenyCrossOrgAccess() throws Exception {
        Cookie orgAOwnerCookie = loginUser("rate-limit-cross-a-owner@example.com");
        Cookie orgBOwnerCookie = loginUser("rate-limit-cross-b-owner@example.com");
        Cookie outsiderCookie = loginUser("rate-limit-cross-outsider@example.com");
        UUID orgAId = createOrganization(orgAOwnerCookie, "Rate Limit Org A", "rate-limit-cross-org-a");
        UUID orgBId = createOrganization(orgBOwnerCookie, "Rate Limit Org B", "rate-limit-cross-org-b");
        UUID consumerId = createApiConsumer(orgAOwnerCookie, orgAId, "Cross Org Consumer", "INTERNAL");
        UUID serviceId = createApiService(orgAOwnerCookie, orgAId, "Cross Org Service", "rate-limit-cross-service");
        UUID apiKeyId = createApiKey(orgAOwnerCookie, orgAId, serviceId, consumerId, "Cross Org Key", "api.read");

        createRateLimitPolicy(orgAOwnerCookie, orgAId, serviceId, apiKeyId, 10, "MINUTES", 1);

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        orgBId,
                        serviceId,
                        apiKeyId)
                        .cookie(orgBOwnerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy",
                        orgAId,
                        serviceId,
                        apiKeyId)
                        .cookie(outsiderCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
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

    private Cookie loginUser(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Test User"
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

    private UUID createApiService(Cookie authCookie, UUID organizationId, String name, String slug) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/organizations/{organizationId}/services", organizationId)
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "slug": "%s",
                                  "base_url": "https://api.example.com"
                                }
                                """.formatted(name, slug)))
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

    private UUID createApiKey(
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

        return extractIdFromResponse(result.getResponse().getContentAsString());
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

    private static UUID extractIdFromResponse(String responseBody) {
        String idField = "\"id\":\"";
        int start = responseBody.indexOf(idField) + idField.length();
        int end = responseBody.indexOf('"', start);
        return UUID.fromString(responseBody.substring(start, end));
    }
}
