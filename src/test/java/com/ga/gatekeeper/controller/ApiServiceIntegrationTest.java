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

import static org.hamcrest.Matchers.hasSize;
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
class ApiServiceIntegrationTest {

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
    @DisplayName("Should create API service as ORG_OWNER with slug, status, and masked secret")
    void shouldCreateApiServiceAsOwner() throws Exception {
        Cookie ownerCookie = loginUser("svc-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Service Org", "service-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/services", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Payments API",
                                  "slug": "payments-api",
                                  "base_url": "https://api.example.com",
                                  "internal_auth_header_name": "X-Internal-Token",
                                  "internal_secret": "super-secret-value"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.name").value("Payments API"))
                .andExpect(jsonPath("$.slug").value("payments-api"))
                .andExpect(jsonPath("$.base_url").value("https://api.example.com"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.internal_auth_header_name").value("X-Internal-Token"))
                .andExpect(jsonPath("$.has_internal_secret").value(true))
                .andExpect(jsonPath("$.encrypted_internal_secret").doesNotExist())
                .andExpect(jsonPath("$.internal_secret").doesNotExist());
    }

    @Test
    @DisplayName("Should allow ORG_VIEWER to list and get services but deny mutations")
    void shouldEnforceViewerReadOnlyAccess() throws Exception {
        Cookie ownerCookie = loginUser("svc-viewer-owner@example.com");
        Cookie viewerCookie = loginUser("svc-viewer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Viewer Org", "viewer-org");
        addOrgMember("svc-viewer@example.com", organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);

        UUID serviceId = createApiService(ownerCookie, organizationId, "Viewer Service", "viewer-service");

        mockMvc.perform(get("/api/organizations/{organizationId}/services", organizationId)
                        .cookie(viewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].slug").value("viewer-service"));

        mockMvc.perform(get("/api/organizations/{organizationId}/services/{serviceId}", organizationId, serviceId)
                        .cookie(viewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("viewer-service"));

        mockMvc.perform(post("/api/organizations/{organizationId}/services", organizationId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Blocked Service",
                                  "base_url": "https://blocked.example.com"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch("/api/organizations/{organizationId}/services/{serviceId}", organizationId, serviceId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Renamed Service"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch("/api/organizations/{organizationId}/services/{serviceId}/status",
                        organizationId, serviceId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "SUSPENDED"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete("/api/organizations/{organizationId}/services/{serviceId}", organizationId, serviceId)
                        .cookie(viewerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should allow ORG_DEVELOPER to suspend service but deny archive and delete")
    void shouldAllowDeveloperToSuspendButDenyArchiveAndDelete() throws Exception {
        Cookie ownerCookie = loginUser("svc-dev-perm-owner@example.com");
        Cookie developerCookie = loginUser("svc-dev-perm@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Dev Perm Org", "dev-perm-org");
        addOrgMember("svc-dev-perm@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);
        UUID serviceId = createApiService(ownerCookie, organizationId, "Dev Perm Service", "dev-perm-service");

        mockMvc.perform(patch("/api/organizations/{organizationId}/services/{serviceId}/status",
                        organizationId, serviceId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "SUSPENDED"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(patch("/api/organizations/{organizationId}/services/{serviceId}/status",
                        organizationId, serviceId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "ARCHIVED"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete("/api/organizations/{organizationId}/services/{serviceId}", organizationId, serviceId)
                        .cookie(developerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should deny ORG_DEVELOPER from deactivating or deleting route rules")
    void shouldDenyDeveloperFromRouteRuleDeactivateAndDelete() throws Exception {
        Cookie ownerCookie = loginUser("route-dev-deny-owner@example.com");
        Cookie developerCookie = loginUser("route-dev-deny@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Route Dev Deny Org", "route-dev-deny-org");
        addOrgMember("route-dev-deny@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);
        UUID serviceId = createApiService(ownerCookie, organizationId, "Route Dev Deny Service", "route-dev-deny-service");
        UUID routeRuleId = createRouteRule(ownerCookie, organizationId, serviceId, "GET", "/dev-deny", "dev.read");

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}/status",
                        organizationId,
                        serviceId,
                        routeRuleId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "active": false
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}",
                        organizationId,
                        serviceId,
                        routeRuleId)
                        .cookie(developerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should allow ORG_DEVELOPER to create and update route rules")
    void shouldAllowDeveloperToManageRouteRules() throws Exception {
        Cookie ownerCookie = loginUser("route-owner@example.com");
        Cookie developerCookie = loginUser("route-developer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Route Org", "route-org");
        addOrgMember("route-developer@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        UUID serviceId = createApiService(ownerCookie, organizationId, "Route Service", "route-service");

        MvcResult createResult = mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules",
                        organizationId,
                        serviceId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "method": "GET",
                                  "path_pattern": "/users/{id}",
                                  "required_scope": "users.read"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.method").value("GET"))
                .andExpect(jsonPath("$.path_pattern").value("/users/{id}"))
                .andExpect(jsonPath("$.required_scope").value("users.read"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();

        UUID routeRuleId = extractIdFromResponse(createResult.getResponse().getContentAsString());

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}",
                        organizationId,
                        serviceId,
                        routeRuleId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "required_scope": "users.read.all"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.required_scope").value("users.read.all"));
    }

    @Test
    @DisplayName("Should reject duplicate service slug within organization")
    void shouldRejectDuplicateServiceSlug() throws Exception {
        Cookie ownerCookie = loginUser("dup-slug-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Dup Slug Org", "dup-slug-org");

        createApiService(ownerCookie, organizationId, "First Service", "shared-service-slug");

        mockMvc.perform(post("/api/organizations/{organizationId}/services", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Second Service",
                                  "slug": "shared-service-slug",
                                  "base_url": "https://second.example.com"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.slug").exists());
    }

    @Test
    @DisplayName("Should reject duplicate route rule for same method and path pattern")
    void shouldRejectDuplicateRouteRule() throws Exception {
        Cookie ownerCookie = loginUser("dup-route-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Dup Route Org", "dup-route-org");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Dup Route Service", "dup-route-service");

        createRouteRule(ownerCookie, organizationId, serviceId, "POST", "/orders", "orders.write");

        mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules",
                        organizationId,
                        serviceId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "method": "POST",
                                  "path_pattern": "/orders",
                                  "required_scope": "orders.create"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.route_rule").exists());
    }

    @Test
    @DisplayName("Should support service status transitions and soft delete via archive")
    void shouldHandleServiceStatusTransitionsAndSoftDelete() throws Exception {
        Cookie ownerCookie = loginUser("status-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Status Org", "status-org");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Status Service", "status-service");

        mockMvc.perform(patch("/api/organizations/{organizationId}/services/{serviceId}/status",
                        organizationId, serviceId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "SUSPENDED"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(patch("/api/organizations/{organizationId}/services/{serviceId}/status",
                        organizationId, serviceId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "ACTIVE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(delete("/api/organizations/{organizationId}/services/{serviceId}", organizationId, serviceId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        mockMvc.perform(get("/api/organizations/{organizationId}/services/{serviceId}", organizationId, serviceId)
                        .cookie(ownerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get("/api/organizations/{organizationId}/services", organizationId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));

        mockMvc.perform(get("/api/organizations/{organizationId}/services", organizationId)
                        .param("include_archived", "true")
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].status").value("ARCHIVED"));

        mockMvc.perform(patch("/api/organizations/{organizationId}/services/{serviceId}/status",
                        organizationId, serviceId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "ACTIVE"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should support route rule enable/disable and soft delete")
    void shouldHandleRouteRuleStatusAndSoftDelete() throws Exception {
        Cookie ownerCookie = loginUser("route-status-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Route Status Org", "route-status-org");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Route Status Service", "route-status-service");
        UUID routeRuleId = createRouteRule(ownerCookie, organizationId, serviceId, "GET", "/health", "health.read");

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}/status",
                        organizationId,
                        serviceId,
                        routeRuleId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "active": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}/status",
                        organizationId,
                        serviceId,
                        routeRuleId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "active": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}",
                        organizationId,
                        serviceId,
                        routeRuleId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}",
                        organizationId,
                        serviceId,
                        routeRuleId)
                        .cookie(ownerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules",
                        organizationId,
                        serviceId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));
    }

    @Test
    @DisplayName("Should deny cross-org access to services and route rules")
    void shouldDenyCrossOrgAccess() throws Exception {
        Cookie orgAOwnerCookie = loginUser("cross-org-a-owner@example.com");
        Cookie orgBOwnerCookie = loginUser("cross-org-b-owner@example.com");
        UUID orgAId = createOrganization(orgAOwnerCookie, "Org A", "cross-org-a");
        UUID orgBId = createOrganization(orgBOwnerCookie, "Org B", "cross-org-b");

        UUID serviceInOrgA = createApiService(orgAOwnerCookie, orgAId, "Org A Service", "org-a-service");
        UUID routeRuleInOrgA = createRouteRule(
                orgAOwnerCookie,
                orgAId,
                serviceInOrgA,
                "GET",
                "/items",
                "items.read"
        );

        mockMvc.perform(get("/api/organizations/{organizationId}/services/{serviceId}", orgBId, serviceInOrgA)
                        .cookie(orgBOwnerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules/{routeRuleId}",
                        orgBId,
                        serviceInOrgA,
                        routeRuleInOrgA)
                        .cookie(orgBOwnerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        Cookie orgAOutsiderCookie = loginUser("cross-org-outsider@example.com");

        mockMvc.perform(get("/api/organizations/{organizationId}/services/{serviceId}", orgAId, serviceInOrgA)
                        .cookie(orgAOutsiderCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should return 401 when service endpoints are called without authentication")
    void shouldRejectUnauthenticatedServiceRequests() throws Exception {
        UUID organizationId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();

        mockMvc.perform(get("/api/organizations/{organizationId}/services", organizationId))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/organizations/{organizationId}/services", organizationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "No Auth Service",
                                  "base_url": "https://no-auth.example.com"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/route-rules",
                        organizationId,
                        serviceId))
                .andExpect(status().isUnauthorized());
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

    private UUID createRouteRule(
            Cookie authCookie,
            UUID organizationId,
            UUID serviceId,
            String method,
            String pathPattern,
            String requiredScope
    ) throws Exception {
        MvcResult result = mockMvc.perform(post(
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
                .andExpect(status().isCreated())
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
