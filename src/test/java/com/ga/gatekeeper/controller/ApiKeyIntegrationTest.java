package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.Permission;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.RolePermission;
import com.ga.gatekeeper.model.RolePermissionId;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.PermissionRepository;
import com.ga.gatekeeper.repository.RolePermissionRepository;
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
class ApiKeyIntegrationTest {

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

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Test
    @DisplayName("Should allow ORG_VIEWER to list and get API keys but deny mutations")
    void shouldEnforceViewerReadOnlyAccess() throws Exception {
        Cookie ownerCookie = loginUser("api-key-viewer-owner@example.com");
        Cookie viewerCookie = loginUser("api-key-viewer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Api Key Viewer Org", "api-key-viewer-org");
        addOrgMember("api-key-viewer@example.com", organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Viewer Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Viewer Service", "api-key-viewer-service");
        UUID apiKeyId = createApiKey(ownerCookie, organizationId, serviceId, consumerId, "Viewer Key", "api.read");

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys",
                        organizationId,
                        serviceId)
                        .cookie(viewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].name").value("Viewer Key"));

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(viewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Viewer Key"));

        mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys",
                        organizationId,
                        serviceId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "consumer_id": "%s",
                                  "name": "Blocked Key",
                                  "scopes": ["api.read"]
                                }
                                """.formatted(consumerId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}/status",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "REVOKED"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}/scopes",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "scopes": ["api.write"]
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(viewerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should allow ORG_DEVELOPER to create and revoke API keys")
    void shouldAllowDeveloperToCreateAndRevokeApiKeys() throws Exception {
        Cookie ownerCookie = loginUser("api-key-dev-owner@example.com");
        Cookie developerCookie = loginUser("api-key-developer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Api Key Dev Org", "api-key-dev-org");
        addOrgMember("api-key-developer@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Dev Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Dev Service", "api-key-dev-service");

        MvcResult createResult = mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys",
                        organizationId,
                        serviceId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "consumer_id": "%s",
                                  "name": "Developer Key",
                                  "scopes": ["api.read"]
                                }
                                """.formatted(consumerId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key").value(notNullValue()))
                .andExpect(jsonPath("$.name").value("Developer Key"))
                .andReturn();

        UUID apiKeyId = extractIdFromResponse(createResult.getResponse().getContentAsString());

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(developerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"));
    }

    @Test
    @DisplayName("Should allow ORG_OWNER to create scoped API keys")
    void shouldAllowOwnerToCreateScopedApiKey() throws Exception {
        Cookie ownerCookie = loginUser("api-key-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Api Key Owner Org", "api-key-owner-org");
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Owner Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Owner Service", "api-key-owner-service");

        mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys",
                        organizationId,
                        serviceId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "consumer_id": "%s",
                                  "name": "Owner Key",
                                  "scopes": ["api.read", "api.write"]
                                }
                                """.formatted(consumerId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.key").value(notNullValue()))
                .andExpect(jsonPath("$.name").value("Owner Key"));
    }

    @Test
    @DisplayName("Should allow ORG_OWNER to update API key scopes")
    void shouldAllowOwnerToUpdateApiKeyScopes() throws Exception {
        Cookie ownerCookie = loginUser("api-key-scope-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Api Key Scope Owner Org", "api-key-scope-owner-org");
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Scope Owner Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Scope Owner Service", "api-key-scope-owner-service");
        UUID apiKeyId = createApiKey(ownerCookie, organizationId, serviceId, consumerId, "Scope Owner Key", "api.read");

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}/scopes",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "scopes": ["transactions.read", "transactions.write"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key_prefix").value(notNullValue()))
                .andExpect(jsonPath("$.key").doesNotExist())
                .andExpect(jsonPath("$.scopes", hasSize(2)))
                .andExpect(jsonPath("$.scopes[0]").value("transactions.read"))
                .andExpect(jsonPath("$.scopes[1]").value("transactions.write"));
    }

    @Test
    @DisplayName("Should allow ORG_DEVELOPER to update API key scopes")
    void shouldAllowDeveloperToUpdateApiKeyScopes() throws Exception {
        Cookie ownerCookie = loginUser("api-key-scope-dev-owner@example.com");
        Cookie developerCookie = loginUser("api-key-scope-developer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Api Key Scope Dev Org", "api-key-scope-dev-org");
        addOrgMember("api-key-scope-developer@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Scope Dev Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Scope Dev Service", "api-key-scope-dev-service");
        UUID apiKeyId = createApiKey(ownerCookie, organizationId, serviceId, consumerId, "Scope Dev Key", "api.read");

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}/scopes",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "scopes": ["transactions.read", "transactions.write"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key_prefix").value(notNullValue()))
                .andExpect(jsonPath("$.key").doesNotExist())
                .andExpect(jsonPath("$.scopes", hasSize(2)))
                .andExpect(jsonPath("$.scopes[0]").value("transactions.read"))
                .andExpect(jsonPath("$.scopes[1]").value("transactions.write"));
    }

    @Test
    @DisplayName("Should reject scope update for revoked API key")
    void shouldRejectScopeUpdateForRevokedKey() throws Exception {
        Cookie ownerCookie = loginUser("api-key-scope-revoked@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Api Key Scope Revoked Org", "api-key-scope-revoked-org");
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Scope Revoked Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Scope Revoked Service", "api-key-scope-revoked-service");
        UUID apiKeyId = createApiKey(ownerCookie, organizationId, serviceId, consumerId, "Scope Revoked Key", "api.read");

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}/status",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "REVOKED"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}/scopes",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "scopes": ["transactions.read"]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Should reject empty scopes on API key scope update")
    void shouldRejectEmptyScopesOnUpdate() throws Exception {
        Cookie ownerCookie = loginUser("api-key-scope-empty@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Api Key Scope Empty Org", "api-key-scope-empty-org");
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Scope Empty Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Scope Empty Service", "api-key-scope-empty-service");
        UUID apiKeyId = createApiKey(ownerCookie, organizationId, serviceId, consumerId, "Scope Empty Key", "api.read");

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys/{keyId}/scopes",
                        organizationId,
                        serviceId,
                        apiKeyId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "scopes": []
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field_errors.scopes").exists());
    }

    @Test
    @DisplayName("Should deny API key create when role has create but not scopes.manage")
    void shouldDenyCreateWhenRoleHasCreateButNotScopesManage() throws Exception {
        Cookie ownerCookie = loginUser("api-key-creator-owner@example.com");
        Cookie limitedCookie = loginUser("api-key-creator-only@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Api Key Creator Org", "api-key-creator-org");
        Role customRole = createCustomOrgRole("API_KEY_CREATOR_ONLY", PermissionCodes.ORG_API_KEYS_CREATE);
        addOrgMember("api-key-creator-only@example.com", organizationId, customRole.getCode());
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Creator Consumer", "INTERNAL");
        UUID serviceId = createApiService(ownerCookie, organizationId, "Creator Service", "api-key-creator-service");

        mockMvc.perform(post(
                        "/api/organizations/{organizationId}/services/{serviceId}/api-keys",
                        organizationId,
                        serviceId)
                        .cookie(limitedCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "consumer_id": "%s",
                                  "name": "Blocked Key",
                                  "scopes": ["api.read"]
                                }
                                """.formatted(consumerId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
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

    private Role createCustomOrgRole(String code, String... permissionCodes) {
        Role role = new Role();
        role.setCode(code);
        role.setName("Custom " + code);
        role.setScopeType(ScopeType.ORGANIZATION);
        role.setSystemRole(false);
        roleRepository.save(role);

        for (String permissionCode : permissionCodes) {
            Permission permission = permissionRepository.findByCode(permissionCode).orElseThrow();
            RolePermission rolePermission = new RolePermission();
            RolePermissionId id = new RolePermissionId();
            id.setRoleId(role.getId());
            id.setPermissionId(permission.getId());
            rolePermission.setId(id);
            rolePermission.setRole(role);
            rolePermission.setPermission(permission);
            rolePermissionRepository.save(rolePermission);
        }
        return role;
    }

    private static UUID extractIdFromResponse(String responseBody) {
        String idField = "\"id\":\"";
        int start = responseBody.indexOf(idField) + idField.length();
        int end = responseBody.indexOf('"', start);
        return UUID.fromString(responseBody.substring(start, end));
    }
}
