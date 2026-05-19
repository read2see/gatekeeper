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
class ApiConsumerIntegrationTest {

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
    @DisplayName("Should create API consumer as ORG_OWNER with type and status")
    void shouldCreateApiConsumerAsOwner() throws Exception {
        Cookie ownerCookie = loginUser("consumer-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Consumer Org", "consumer-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/consumers", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Mobile App",
                                  "type": "INTERNAL"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.name").value("Mobile App"))
                .andExpect(jsonPath("$.type").value("INTERNAL"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Should allow ORG_VIEWER to list and get consumers but deny mutations")
    void shouldEnforceViewerReadOnlyAccess() throws Exception {
        Cookie ownerCookie = loginUser("consumer-viewer-owner@example.com");
        Cookie viewerCookie = loginUser("consumer-viewer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Consumer Viewer Org", "consumer-viewer-org");
        addOrgMember("consumer-viewer@example.com", organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);

        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Viewer Consumer", "EXTERNAL");

        mockMvc.perform(get("/api/organizations/{organizationId}/consumers", organizationId)
                        .cookie(viewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].name").value("Viewer Consumer"));

        mockMvc.perform(get("/api/organizations/{organizationId}/consumers/{consumerId}", organizationId, consumerId)
                        .cookie(viewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Viewer Consumer"));

        mockMvc.perform(post("/api/organizations/{organizationId}/consumers", organizationId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Blocked Consumer",
                                  "type": "INTERNAL"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch("/api/organizations/{organizationId}/consumers/{consumerId}", organizationId, consumerId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Renamed Consumer"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch("/api/organizations/{organizationId}/consumers/{consumerId}/status",
                        organizationId, consumerId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "SUSPENDED"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete("/api/organizations/{organizationId}/consumers/{consumerId}", organizationId, consumerId)
                        .cookie(viewerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should allow ORG_DEVELOPER to suspend consumer but deny archive delete")
    void shouldAllowDeveloperToSuspendButDenyArchiveDelete() throws Exception {
        Cookie ownerCookie = loginUser("consumer-dev-perm-owner@example.com");
        Cookie developerCookie = loginUser("consumer-dev-perm@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Consumer Dev Perm Org", "consumer-dev-perm-org");
        addOrgMember("consumer-dev-perm@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Dev Perm Consumer", "INTERNAL");

        mockMvc.perform(patch("/api/organizations/{organizationId}/consumers/{consumerId}/status",
                        organizationId, consumerId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "SUSPENDED"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(delete("/api/organizations/{organizationId}/consumers/{consumerId}", organizationId, consumerId)
                        .cookie(developerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should allow ORG_DEVELOPER to create and update consumers")
    void shouldAllowDeveloperToManageConsumers() throws Exception {
        Cookie ownerCookie = loginUser("consumer-dev-owner@example.com");
        Cookie developerCookie = loginUser("consumer-developer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Consumer Dev Org", "consumer-dev-org");
        addOrgMember("consumer-developer@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        MvcResult createResult = mockMvc.perform(post("/api/organizations/{organizationId}/consumers", organizationId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Partner App",
                                  "type": "PARTNER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("PARTNER"))
                .andReturn();

        UUID consumerId = extractIdFromResponse(createResult.getResponse().getContentAsString());

        mockMvc.perform(patch("/api/organizations/{organizationId}/consumers/{consumerId}", organizationId, consumerId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Updated Partner App",
                                  "type": "EXTERNAL"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Partner App"))
                .andExpect(jsonPath("$.type").value("EXTERNAL"));
    }

    @Test
    @DisplayName("Should support consumer status transitions and soft delete via archive")
    void shouldHandleConsumerStatusTransitionsAndSoftDelete() throws Exception {
        Cookie ownerCookie = loginUser("consumer-status-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Consumer Status Org", "consumer-status-org");
        UUID consumerId = createApiConsumer(ownerCookie, organizationId, "Status Consumer", "INTERNAL");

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

        mockMvc.perform(patch("/api/organizations/{organizationId}/consumers/{consumerId}/status",
                        organizationId, consumerId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "ACTIVE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(delete("/api/organizations/{organizationId}/consumers/{consumerId}", organizationId, consumerId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        mockMvc.perform(get("/api/organizations/{organizationId}/consumers/{consumerId}", organizationId, consumerId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Status Consumer"))
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        mockMvc.perform(patch("/api/organizations/{organizationId}/consumers/{consumerId}", organizationId, consumerId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Edited Archived Consumer",
                                  "type": "PARTNER"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Edited Archived Consumer"))
                .andExpect(jsonPath("$.type").value("PARTNER"))
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        mockMvc.perform(get("/api/organizations/{organizationId}/consumers", organizationId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)));

        mockMvc.perform(get("/api/organizations/{organizationId}/consumers", organizationId)
                        .param("include_archived", "true")
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].status").value("ARCHIVED"));

        mockMvc.perform(patch("/api/organizations/{organizationId}/consumers/{consumerId}/status",
                        organizationId, consumerId)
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
    @DisplayName("Should deny cross-org access to consumers")
    void shouldDenyCrossOrgAccess() throws Exception {
        Cookie orgAOwnerCookie = loginUser("consumer-cross-a-owner@example.com");
        Cookie orgBOwnerCookie = loginUser("consumer-cross-b-owner@example.com");
        UUID orgAId = createOrganization(orgAOwnerCookie, "Consumer Org A", "consumer-cross-org-a");
        UUID orgBId = createOrganization(orgBOwnerCookie, "Consumer Org B", "consumer-cross-org-b");

        UUID consumerInOrgA = createApiConsumer(orgAOwnerCookie, orgAId, "Org A Consumer", "INTERNAL");

        mockMvc.perform(get("/api/organizations/{organizationId}/consumers/{consumerId}", orgBId, consumerInOrgA)
                        .cookie(orgBOwnerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        Cookie orgAOutsiderCookie = loginUser("consumer-cross-outsider@example.com");

        mockMvc.perform(get("/api/organizations/{organizationId}/consumers/{consumerId}", orgAId, consumerInOrgA)
                        .cookie(orgAOutsiderCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should return 401 when consumer endpoints are called without authentication")
    void shouldRejectUnauthenticatedConsumerRequests() throws Exception {
        UUID organizationId = UUID.randomUUID();
        UUID consumerId = UUID.randomUUID();

        mockMvc.perform(get("/api/organizations/{organizationId}/consumers", organizationId))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/organizations/{organizationId}/consumers", organizationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "No Auth Consumer",
                                  "type": "INTERNAL"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/organizations/{organizationId}/consumers/{consumerId}", organizationId, consumerId))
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
