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
import com.ga.gatekeeper.seed.PlatformRoleSeeder;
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

import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
class MembershipIntegrationTest {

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
    @DisplayName("Should allow owner to add member by email")
    void shouldAllowOwnerToAddMemberByEmail() throws Exception {
        Cookie ownerCookie = loginUser("mem-add-email-owner@example.com");
        loginUser("mem-add-email-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Add Email Org", "add-email-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mem-add-email-dev@example.com",
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.email").value("mem-add-email-dev@example.com"))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Should allow owner to add member by user_id")
    void shouldAllowOwnerToAddMemberByUserId() throws Exception {
        Cookie ownerCookie = loginUser("mem-add-id-owner@example.com");
        loginUser("mem-add-id-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Add Id Org", "add-id-org");

        User developer = userRepository.findByEmail("mem-add-id-dev@example.com").orElseThrow();

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "user_id": "%s",
                                  "role_code": "ORG_VIEWER"
                                }
                                """.formatted(developer.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user_id").value(developer.getId().toString()))
                .andExpect(jsonPath("$.email").value("mem-add-id-dev@example.com"))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_VIEWER_CODE))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Should allow owner to remove non-owner member")
    void shouldAllowOwnerToRemoveNonOwnerMember() throws Exception {
        Cookie ownerCookie = loginUser("mem-remove-owner@example.com");
        loginUser("mem-remove-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Remove Org", "remove-org");
        addOrgMember("mem-remove-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        Membership developerMembership = findMembership("mem-remove-dev@example.com", organizationId);

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        developerMembership.getId()
                ).cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(developerMembership.getId().toString()))
                .andExpect(jsonPath("$.status").value("REMOVED"));

        mockMvc.perform(get("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)));

        mockMvc.perform(get(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        developerMembership.getId()
                ).cookie(ownerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should allow owner to update member role")
    void shouldAllowOwnerToUpdateMemberRole() throws Exception {
        Cookie ownerCookie = loginUser("mem-role-owner@example.com");
        loginUser("mem-role-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Role Org", "role-org");
        addOrgMember("mem-role-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        Membership developerMembership = findMembership("mem-role-dev@example.com", organizationId);

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/memberships/{membershipId}/role",
                        organizationId,
                        developerMembership.getId()
                ).cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(developerMembership.getId().toString()))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_VIEWER_CODE))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Should reactivate previously removed member on re-add")
    void shouldReactivatePreviouslyRemovedMember() throws Exception {
        Cookie ownerCookie = loginUser("mem-reactivate-owner@example.com");
        loginUser("mem-reactivate-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Reactivate Org", "reactivate-org");
        addOrgMember("mem-reactivate-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        Membership developerMembership = findMembership("mem-reactivate-dev@example.com", organizationId);
        LocalDateTime originalJoinedAt = developerMembership.getJoinedAt();

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        developerMembership.getId()
                ).cookie(ownerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REMOVED"));

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mem-reactivate-dev@example.com",
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(developerMembership.getId().toString()))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_VIEWER_CODE))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        Membership reactivated = membershipRepository.findById(developerMembership.getId()).orElseThrow();
        assertEquals(originalJoinedAt, reactivated.getJoinedAt());
    }

    @Test
    @DisplayName("Should deny ORG_DEVELOPER from membership mutations")
    void shouldDenyDeveloperFromMembershipMutations() throws Exception {
        Cookie ownerCookie = loginUser("mem-perm-dev-owner@example.com");
        Cookie developerCookie = loginUser("mem-perm-dev@example.com");
        loginUser("mem-perm-target@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Perm Dev Org", "perm-dev-org");
        addOrgMember("mem-perm-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);
        addOrgMember("mem-perm-target@example.com", organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);

        Membership targetMembership = findMembership("mem-perm-target@example.com", organizationId);

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mem-perm-target@example.com",
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        targetMembership.getId()
                ).cookie(developerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/memberships/{membershipId}/role",
                        organizationId,
                        targetMembership.getId()
                ).cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should deny ORG_VIEWER from membership mutations")
    void shouldDenyViewerFromMembershipMutations() throws Exception {
        Cookie ownerCookie = loginUser("mem-perm-viewer-owner@example.com");
        Cookie viewerCookie = loginUser("mem-perm-viewer@example.com");
        loginUser("mem-perm-viewer-target@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Perm Viewer Org", "perm-viewer-org");
        addOrgMember("mem-perm-viewer@example.com", organizationId, OrganizationRoleSeeder.ORG_VIEWER_CODE);
        addOrgMember("mem-perm-viewer-target@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        Membership targetMembership = findMembership("mem-perm-viewer-target@example.com", organizationId);

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mem-perm-viewer-target@example.com",
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        targetMembership.getId()
                ).cookie(viewerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/memberships/{membershipId}/role",
                        organizationId,
                        targetMembership.getId()
                ).cookie(viewerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should deny non-member from membership mutations")
    void shouldDenyNonMemberFromMembershipMutations() throws Exception {
        Cookie ownerCookie = loginUser("mem-perm-outsider-owner@example.com");
        Cookie outsiderCookie = loginUser("mem-perm-outsider@example.com");
        loginUser("mem-perm-outsider-target@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Perm Outsider Org", "perm-outsider-org");
        addOrgMember("mem-perm-outsider-target@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        Membership targetMembership = findMembership("mem-perm-outsider-target@example.com", organizationId);

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(outsiderCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mem-perm-outsider-target@example.com",
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        targetMembership.getId()
                ).cookie(outsiderCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/memberships/{membershipId}/role",
                        organizationId,
                        targetMembership.getId()
                ).cookie(outsiderCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should return 401 when membership mutation endpoints are called without authentication")
    void shouldRejectUnauthenticatedMembershipMutations() throws Exception {
        UUID organizationId = UUID.randomUUID();
        UUID membershipId = UUID.randomUUID();

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "nobody@example.com",
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        membershipId
                ))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/memberships/{membershipId}/role",
                        organizationId,
                        membershipId
                ).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should return 409 when adding duplicate active member")
    void shouldRejectDuplicateActiveMember() throws Exception {
        Cookie ownerCookie = loginUser("mem-dup-owner@example.com");
        loginUser("mem-dup-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Dup Org", "dup-org");
        addOrgMember("mem-dup-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mem-dup-dev@example.com",
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Should return 409 when adding member with suspended membership")
    void shouldRejectDuplicateSuspendedMember() throws Exception {
        Cookie ownerCookie = loginUser("mem-suspended-owner@example.com");
        loginUser("mem-suspended-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Suspended Org", "suspended-org");
        addOrgMember("mem-suspended-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        Membership suspendedMembership = findMembership("mem-suspended-dev@example.com", organizationId);
        suspendedMembership.setStatus(MembershipStatus.SUSPENDED);
        membershipRepository.save(suspendedMembership);

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mem-suspended-dev@example.com",
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Should return 404 when adding unknown user")
    void shouldReturn404ForUnknownUserOnAdd() throws Exception {
        Cookie ownerCookie = loginUser("mem-unknown-user-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Unknown User Org", "unknown-user-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "does-not-exist@example.com",
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should return 404 when adding soft-deleted user")
    void shouldReturn404ForSoftDeletedUserOnAdd() throws Exception {
        Cookie ownerCookie = loginUser("mem-deleted-user-owner@example.com");
        loginUser("mem-deleted-user@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Deleted User Org", "deleted-user-org");

        User deletedUser = userRepository.findByEmail("mem-deleted-user@example.com").orElseThrow();
        deletedUser.setDeletedAt(LocalDateTime.now());
        userRepository.save(deletedUser);

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mem-deleted-user@example.com",
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should return 400 when role code is invalid")
    void shouldRejectInvalidRoleCode() throws Exception {
        Cookie ownerCookie = loginUser("mem-invalid-role-owner@example.com");
        loginUser("mem-invalid-role-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invalid Role Org", "invalid-role-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mem-invalid-role-dev@example.com",
                                  "role_code": "NOT_A_ROLE"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.role_code").exists());
    }

    @Test
    @DisplayName("Should return 400 when role code is not an organization role")
    void shouldRejectNonOrganizationRoleCode() throws Exception {
        Cookie ownerCookie = loginUser("mem-platform-role-owner@example.com");
        loginUser("mem-platform-role-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Platform Role Org", "platform-role-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mem-platform-role-dev@example.com",
                                  "role_code": "%s"
                                }
                                """.formatted(PlatformRoleSeeder.PLATFORM_ADMIN_CODE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.role_code").exists());
    }

    @Test
    @DisplayName("Should return 400 when removing last organization owner")
    void shouldRejectRemovingLastOwner() throws Exception {
        Cookie ownerCookie = loginUser("mem-last-owner-remove@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Last Owner Remove Org", "last-owner-remove-org");

        Membership ownerMembership = findMembership("mem-last-owner-remove@example.com", organizationId);

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        ownerMembership.getId()
                ).cookie(ownerCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Should return 400 when demoting last organization owner")
    void shouldRejectDemotingLastOwner() throws Exception {
        Cookie ownerCookie = loginUser("mem-last-owner-demote@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Last Owner Demote Org", "last-owner-demote-org");

        Membership ownerMembership = findMembership("mem-last-owner-demote@example.com", organizationId);

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/memberships/{membershipId}/role",
                        organizationId,
                        ownerMembership.getId()
                ).cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Should return 400 when owner attempts self-removal")
    void shouldRejectSelfRemoval() throws Exception {
        Cookie ownerCookie = loginUser("mem-self-remove-owner@example.com");
        loginUser("mem-self-remove-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Self Remove Org", "self-remove-org");
        addOrgMember("mem-self-remove-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        Membership ownerMembership = findMembership("mem-self-remove-owner@example.com", organizationId);

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        ownerMembership.getId()
                ).cookie(ownerCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Should return 404 for unknown membership")
    void shouldReturn404ForUnknownMembership() throws Exception {
        Cookie ownerCookie = loginUser("mem-unknown-membership-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Unknown Membership Org", "unknown-membership-org");
        UUID unknownMembershipId = UUID.randomUUID();

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        organizationId,
                        unknownMembershipId
                ).cookie(ownerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/memberships/{membershipId}/role",
                        organizationId,
                        unknownMembershipId
                ).cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should return 404 when membership belongs to another organization")
    void shouldReturn404ForCrossOrgMembership() throws Exception {
        Cookie orgAOwnerCookie = loginUser("mem-cross-a-owner@example.com");
        Cookie orgBOwnerCookie = loginUser("mem-cross-b-owner@example.com");
        loginUser("mem-cross-dev@example.com");
        UUID orgAId = createOrganization(orgAOwnerCookie, "Cross Org A", "cross-org-a");
        UUID orgBId = createOrganization(orgBOwnerCookie, "Cross Org B", "cross-org-b");
        addOrgMember("mem-cross-dev@example.com", orgAId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        Membership membershipInOrgA = findMembership("mem-cross-dev@example.com", orgAId);

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/memberships/{membershipId}",
                        orgBId,
                        membershipInOrgA.getId()
                ).cookie(orgBOwnerCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/memberships/{membershipId}/role",
                        orgBId,
                        membershipInOrgA.getId()
                ).cookie(orgBOwnerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should return 200 unchanged for no-op role update")
    void shouldAllowNoOpRoleUpdate() throws Exception {
        Cookie ownerCookie = loginUser("mem-noop-owner@example.com");
        loginUser("mem-noop-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Noop Org", "noop-org");
        addOrgMember("mem-noop-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        Membership developerMembership = findMembership("mem-noop-dev@example.com", organizationId);

        mockMvc.perform(patch(
                        "/api/organizations/{organizationId}/memberships/{membershipId}/role",
                        organizationId,
                        developerMembership.getId()
                ).cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(developerMembership.getId().toString()))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Should return 400 when create request is missing user identifier")
    void shouldRejectMissingUserIdentifierOnCreate() throws Exception {
        Cookie ownerCookie = loginUser("mem-missing-id-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Missing Id Org", "missing-id-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.userId").exists())
                .andExpect(jsonPath("$.field_errors.email").exists());
    }

    @Test
    @DisplayName("Should return 400 when create request provides both user_id and email")
    void shouldRejectAmbiguousUserIdentifierOnCreate() throws Exception {
        Cookie ownerCookie = loginUser("mem-ambiguous-id-owner@example.com");
        loginUser("mem-ambiguous-id-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Ambiguous Id Org", "ambiguous-id-org");

        User developer = userRepository.findByEmail("mem-ambiguous-id-dev@example.com").orElseThrow();

        mockMvc.perform(post("/api/organizations/{organizationId}/memberships", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "user_id": "%s",
                                  "email": "mem-ambiguous-id-dev@example.com",
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """.formatted(developer.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.userId").exists())
                .andExpect(jsonPath("$.field_errors.email").exists());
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

    private Membership findMembership(String email, UUID organizationId) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return membershipRepository.findByUserIdAndOrganizationId(user.getId(), organizationId).orElseThrow();
    }

    private static UUID extractIdFromResponse(String responseBody) {
        String idField = "\"id\":\"";
        int start = responseBody.indexOf(idField) + idField.length();
        int end = responseBody.indexOf('"', start);
        return UUID.fromString(responseBody.substring(start, end));
    }
}
