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
class OrganizationIntegrationTest {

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
    @DisplayName("Should create organization and bootstrap creator as ORG_OWNER")
    void shouldCreateOrganizationAndBootstrapOwner() throws Exception {
        Cookie authCookie = loginUser("owner@example.com");

        mockMvc.perform(post("/api/organizations")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Acme Corp",
                                  "slug": "acme-corp"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.name").value("Acme Corp"))
                .andExpect(jsonPath("$.slug").value("acme-corp"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_OWNER_CODE));

        User owner = userRepository.findByEmail("owner@example.com").orElseThrow();
        Organization organization = organizationRepository.findBySlug("acme-corp").orElseThrow();
        Membership membership = membershipRepository
                .findByUserIdAndOrganizationIdAndStatus(owner.getId(), organization.getId(), MembershipStatus.ACTIVE)
                .orElseThrow();

        org.junit.jupiter.api.Assertions.assertEquals(
                OrganizationRoleSeeder.ORG_OWNER_CODE,
                membership.getRole().getCode()
        );
    }

    @Test
    @DisplayName("Should return 400 when creating organization with duplicate slug")
    void shouldRejectDuplicateSlugOnCreate() throws Exception {
        Cookie authCookie = loginUser("slug-owner@example.com");

        mockMvc.perform(post("/api/organizations")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "First Org",
                                  "slug": "shared-slug"
                                }
                                """))
                .andExpect(status().isCreated());

        Cookie secondUserCookie = loginUser("slug-owner-2@example.com");

        mockMvc.perform(post("/api/organizations")
                        .cookie(secondUserCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Second Org",
                                  "slug": "shared-slug"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.slug").exists());
    }

    @Test
    @DisplayName("Should list only organizations where user has active membership")
    void shouldListOnlyUserOrganizations() throws Exception {
        Cookie userACookie = loginUser("list-user-a@example.com");
        Cookie userBCookie = loginUser("list-user-b@example.com");

        createOrganization(userACookie, "Org A One", "org-a-one");
        createOrganization(userACookie, "Org A Two", "org-a-two");
        createOrganization(userBCookie, "Org B One", "org-b-one");

        mockMvc.perform(get("/api/organizations").cookie(userACookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.meta.total").value(2))
                .andExpect(jsonPath("$.data.meta.current_page").value(1))
                .andExpect(jsonPath("$.data.items[0].role_code").value(OrganizationRoleSeeder.ORG_OWNER_CODE))
                .andExpect(jsonPath("$.data.items[1].role_code").value(OrganizationRoleSeeder.ORG_OWNER_CODE));

        mockMvc.perform(get("/api/organizations").cookie(userBCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.meta.total").value(1))
                .andExpect(jsonPath("$.data.items[0].slug").value("org-b-one"));
    }

    @Test
    @DisplayName("Should allow active member to get organization details")
    void shouldAllowActiveMemberToGetOrganization() throws Exception {
        Cookie authCookie = loginUser("member-get@example.com");
        UUID organizationId = createOrganization(authCookie, "Member Org", "member-org");

        mockMvc.perform(get("/api/organizations/{organizationId}", organizationId).cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(organizationId.toString()))
                .andExpect(jsonPath("$.name").value("Member Org"))
                .andExpect(jsonPath("$.slug").value("member-org"))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_OWNER_CODE));
    }

    @Test
    @DisplayName("Should return 403 when non-member tries to get organization")
    void shouldDenyNonMemberFromGettingOrganization() throws Exception {
        Cookie ownerCookie = loginUser("get-owner@example.com");
        Cookie outsiderCookie = loginUser("get-outsider@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Private Org", "private-org");

        mockMvc.perform(get("/api/organizations/{organizationId}", organizationId).cookie(outsiderCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should return 404 when organization does not exist")
    void shouldReturn404ForUnknownOrganization() throws Exception {
        Cookie authCookie = loginUser("unknown-org@example.com");
        UUID unknownOrganizationId = UUID.randomUUID();

        mockMvc.perform(get("/api/organizations/{organizationId}", unknownOrganizationId).cookie(authCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should allow owner to update organization name and slug")
    void shouldAllowOwnerToUpdateOrganization() throws Exception {
        Cookie authCookie = loginUser("update-owner@example.com");
        UUID organizationId = createOrganization(authCookie, "Old Name", "old-slug");

        mockMvc.perform(patch("/api/organizations/{organizationId}", organizationId)
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "New Name",
                                  "slug": "new-slug"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.slug").value("new-slug"))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_OWNER_CODE));
    }

    @Test
    @DisplayName("Should return 403 when non-owner tries to update organization")
    void shouldDenyNonOwnerFromUpdatingOrganization() throws Exception {
        Cookie ownerCookie = loginUser("update-owner-user@example.com");
        Cookie developerCookie = loginUser("update-developer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Team Org", "team-org");

        addOrgMember("update-developer@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        mockMvc.perform(patch("/api/organizations/{organizationId}", organizationId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Hijacked Name"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should return 400 when updating organization to duplicate slug")
    void shouldRejectDuplicateSlugOnUpdate() throws Exception {
        Cookie authCookie = loginUser("update-slug@example.com");

        createOrganization(authCookie, "Primary Org", "primary-slug");
        UUID secondOrgId = createOrganization(authCookie, "Secondary Org", "secondary-slug");

        mockMvc.perform(patch("/api/organizations/{organizationId}", secondOrgId)
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "slug": "primary-slug"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.slug").exists());
    }

    @Test
    @DisplayName("Should allow owner to delete organization")
    void shouldAllowOwnerToDeleteOrganization() throws Exception {
        Cookie authCookie = loginUser("delete-owner@example.com");
        UUID organizationId = createOrganization(authCookie, "Delete Org", "delete-org");

        mockMvc.perform(delete("/api/organizations/{organizationId}", organizationId)
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(organizationId.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_OWNER_CODE));

        org.junit.jupiter.api.Assertions.assertFalse(organizationRepository.existsById(organizationId));

        mockMvc.perform(get("/api/organizations").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(0)))
                .andExpect(jsonPath("$.data.meta.total").value(0));
    }

    @Test
    @DisplayName("Should return 403 when non-owner tries to delete organization")
    void shouldDenyNonOwnerFromDeletingOrganization() throws Exception {
        Cookie ownerCookie = loginUser("delete-owner-user@example.com");
        Cookie developerCookie = loginUser("delete-developer@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Delete Protected Org", "delete-protected-org");

        addOrgMember("delete-developer@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        mockMvc.perform(delete("/api/organizations/{organizationId}", organizationId)
                        .cookie(developerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should allow ORG_VIEWER to get organization details")
    void shouldAllowViewerToGetOrganization() throws Exception {
        Cookie ownerCookie = loginUser("viewer-get-owner@example.com");
        Cookie viewerCookie = loginUser("viewer-get@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Viewer Get Org", "viewer-get-org");
        addOrgMember("viewer-get@example.com", organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);

        mockMvc.perform(get("/api/organizations/{organizationId}", organizationId).cookie(viewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(organizationId.toString()))
                .andExpect(jsonPath("$.name").value("Viewer Get Org"))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_VIEWER_CODE));
    }

    @Test
    @DisplayName("Should return 403 when ORG_DEVELOPER tries to list memberships")
    void shouldDenyDeveloperFromListingMemberships() throws Exception {
        Cookie ownerCookie = loginUser("members-dev-deny-owner@example.com");
        Cookie developerCookie = loginUser("members-dev-deny@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Dev Deny Org", "dev-deny-org");
        addOrgMember("members-dev-deny@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        mockMvc.perform(get("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(developerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should return 403 when ORG_VIEWER tries to list memberships")
    void shouldDenyViewerFromListingMemberships() throws Exception {
        Cookie ownerCookie = loginUser("members-viewer-deny-owner@example.com");
        Cookie viewerCookie = loginUser("members-viewer-deny@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Viewer Deny Org", "viewer-deny-org");
        addOrgMember("members-viewer-deny@example.com", organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);

        mockMvc.perform(get("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(viewerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should allow owner to list memberships")
    void shouldAllowActiveMemberToListMemberships() throws Exception {
        Cookie ownerCookie = loginUser("members-list-owner@example.com");
        loginUser("members-list-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Members Org", "members-org");

        addOrgMember("members-list-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        mockMvc.perform(get("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.meta.total").value(2))
                .andExpect(jsonPath("$.data.meta.current_page").value(1))
                .andExpect(jsonPath("$.data.items[0].email").value(notNullValue()))
                .andExpect(jsonPath("$.data.items[0].role_code").value(notNullValue()))
                .andExpect(jsonPath("$.data.items[0].status").value(notNullValue()));
    }

    @Test
    @DisplayName("Should allow active member to get membership details")
    void shouldAllowActiveMemberToGetMembership() throws Exception {
        Cookie ownerCookie = loginUser("members-get-owner@example.com");
        loginUser("members-get-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Member Detail Org", "member-detail-org");

        addOrgMember("members-get-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        User developer = userRepository.findByEmail("members-get-dev@example.com").orElseThrow();
        Membership developerMembership = membershipRepository
                .findByUserIdAndOrganizationIdAndStatus(
                        developer.getId(),
                        organizationId,
                        MembershipStatus.ACTIVE
                )
                .orElseThrow();

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        developerMembership.getId()
                ).cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(developerMembership.getId().toString()))
                .andExpect(jsonPath("$.email").value("members-get-dev@example.com"))
                .andExpect(jsonPath("$.full_name").value("Test User"))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Should return 403 when non-member tries to list memberships")
    void shouldDenyNonMemberFromListingMemberships() throws Exception {
        Cookie ownerCookie = loginUser("members-deny-owner@example.com");
        Cookie outsiderCookie = loginUser("members-deny-outsider@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Protected Org", "protected-org");

        mockMvc.perform(get("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(outsiderCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should return 404 when membership does not exist in organization")
    void shouldReturn404ForUnknownMembership() throws Exception {
        Cookie authCookie = loginUser("unknown-membership@example.com");
        UUID organizationId = createOrganization(authCookie, "Lookup Org", "lookup-org");
        UUID unknownMembershipId = UUID.randomUUID();

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        unknownMembershipId
                ).cookie(authCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should return 401 when organization endpoints are called without authentication")
    void shouldRejectUnauthenticatedOrganizationRequests() throws Exception {
        mockMvc.perform(post("/api/organizations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "No Auth Org"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        UUID organizationId = UUID.randomUUID();

        mockMvc.perform(get("/api/organizations"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/organizations/{organizationId}", organizationId))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/organizations/{organizationId}/memberships", organizationId))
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

        String responseBody = result.getResponse().getContentAsString();
        String idField = "\"id\":\"";
        int start = responseBody.indexOf(idField) + idField.length();
        int end = responseBody.indexOf('"', start);
        return UUID.fromString(responseBody.substring(start, end));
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
}
