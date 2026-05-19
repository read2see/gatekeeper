package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.JwtUtils;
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
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserPlatformRoleRepository userPlatformRoleRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Test
    @DisplayName("Should return 403 when authenticated user has no platform roles")
    void shouldRejectAuthenticatedUserWithoutPlatformRoles() throws Exception {
        Cookie authCookie = loginRegisteredUser("regular-user@example.com", false);

        mockMvc.perform(get("/api/admin/health").cookie(authCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should return 200 when authenticated user has PLATFORM_ADMIN role")
    void shouldAllowPlatformAdminUser() throws Exception {
        Cookie authCookie = loginRegisteredUser("platform-admin@example.com", true);

        mockMvc.perform(get("/api/admin/health").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    @DisplayName("Should return paginated organization list for platform admin")
    void shouldListOrganizationsForPlatformAdmin() throws Exception {
        Cookie authCookie = loginRegisteredUser("platform-admin-list@example.com", true);
        createOrganization("Admin List Alpha", "admin-list-alpha");
        createOrganization("Admin List Beta", "admin-list-beta");

        mockMvc.perform(get("/api/admin/organizations")
                        .param("name", "Admin List")
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.meta.total").value(2))
                .andExpect(jsonPath("$.data.meta.current_page").value(1))
                .andExpect(jsonPath("$.data.items[0].slug").value(notNullValue()));
    }

    @Test
    @DisplayName("Should return 403 when non-admin tries to list organizations")
    void shouldRejectNonAdminFromListingOrganizations() throws Exception {
        Cookie authCookie = loginRegisteredUser("regular-user-list@example.com", false);

        mockMvc.perform(get("/api/admin/organizations").cookie(authCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should return paginated organization list for platform staff")
    void shouldListOrganizationsForPlatformStaff() throws Exception {
        Cookie authCookie = loginRegisteredUserWithPlatformStaff("platform-staff-list@example.com");
        createOrganization("Staff List Alpha", "staff-list-alpha");
        createOrganization("Staff List Beta", "staff-list-beta");

        mockMvc.perform(get("/api/admin/organizations")
                        .param("name", "Staff List")
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.meta.total").value(2));
    }

    @Test
    @DisplayName("Should return 403 when platform staff tries to access admin health")
    void shouldRejectPlatformStaffFromAdminHealth() throws Exception {
        Cookie authCookie = loginRegisteredUserWithPlatformStaff("platform-staff-health@example.com");

        mockMvc.perform(get("/api/admin/health").cookie(authCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should filter organizations by name on admin list")
    void shouldFilterOrganizationsByNameOnAdminList() throws Exception {
        Cookie authCookie = loginRegisteredUser("platform-admin-filter@example.com", true);
        createOrganization("Unique Filter Org", "unique-filter-org");
        createOrganization("Other Org", "other-org-filter");

        mockMvc.perform(get("/api/admin/organizations")
                        .param("name", "Unique Filter")
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].name").value("Unique Filter Org"));
    }

    @Test
    @DisplayName("Should search organizations on admin list")
    void shouldSearchOrganizationsOnAdminList() throws Exception {
        Cookie authCookie = loginRegisteredUser("platform-admin-search@example.com", true);
        createOrganization("Searchable Corp", "searchable-corp");
        createOrganization("Unrelated Inc", "unrelated-inc");

        mockMvc.perform(get("/api/admin/organizations")
                        .param("search", "searchable")
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].slug").value("searchable-corp"));
    }

    @Test
    @DisplayName("Should return 403 when non-platform user tries new admin user endpoints")
    void shouldRejectNonPlatformUserFromUserAdminEndpoints() throws Exception {
        Cookie authCookie = loginRegisteredUser("regular-user-admin-ops@example.com", false);
        User targetUser = registerVerifiedUser("target-user@example.com", "Target User");
        Organization organization = createOrganization("Suspend Target Org", "suspend-target-org");

        mockMvc.perform(get("/api/admin/users").cookie(authCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/users/{userId}/suspend", targetUser.getId()).cookie(authCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/admin/users/{userId}", targetUser.getId()).cookie(authCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/support/users/{userId}", targetUser.getId()).cookie(authCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/organizations/{organizationId}/suspend", organization.getId())
                        .cookie(authCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should allow platform staff to list users and inspect support records")
    void shouldAllowPlatformStaffToViewUsersAndInspectSupport() throws Exception {
        Cookie staffCookie = loginRegisteredUserWithPlatformStaff("platform-staff-users@example.com");
        User targetUser = registerVerifiedUser("staff-inspect-target@example.com", "Staff Inspect Target");

        mockMvc.perform(get("/api/admin/users").cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.items").isArray());

        mockMvc.perform(get("/api/admin/support/users/{userId}", targetUser.getId()).cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(targetUser.getId().toString()))
                .andExpect(jsonPath("$.data.masked_email").value("s***@example.com"));
    }

    @Test
    @DisplayName("Should return 403 when platform staff tries suspend, delete, or org suspend")
    void shouldRejectPlatformStaffFromSuspendOperations() throws Exception {
        Cookie staffCookie = loginRegisteredUserWithPlatformStaff("platform-staff-suspend@example.com");
        User targetUser = registerVerifiedUser("staff-suspend-target@example.com", "Staff Suspend Target");
        Organization organization = createOrganization("Staff Suspend Org", "staff-suspend-org");

        mockMvc.perform(post("/api/admin/users/{userId}/suspend", targetUser.getId()).cookie(staffCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/users/{userId}/reactivate", targetUser.getId()).cookie(staffCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/admin/users/{userId}", targetUser.getId()).cookie(staffCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/organizations/{organizationId}/suspend", organization.getId())
                        .cookie(staffCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should suspend and reactivate user for platform admin")
    void shouldSuspendAndReactivateUserForPlatformAdmin() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-user-ops@example.com", true);
        User targetUser = registerVerifiedUser("suspend-target@example.com", "Suspend Target");

        mockMvc.perform(post("/api/admin/users/{userId}/suspend", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false))
                .andExpect(jsonPath("$.data.email").value("suspend-target@example.com"))
                .andExpect(jsonPath("$.data.masked_email").doesNotExist());

        mockMvc.perform(post("/api/admin/users/{userId}/reactivate", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    @DisplayName("Should return 400 when platform admin tries to suspend or delete self")
    void shouldRejectSelfSuspendAndSelfDelete() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-self-guard@example.com", true);
        User adminUser = userRepository.findByEmail("platform-admin-self-guard@example.com").orElseThrow();

        mockMvc.perform(post("/api/admin/users/{userId}/suspend", adminUser.getId()).cookie(adminCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("You cannot suspend or delete your own account"));

        mockMvc.perform(delete("/api/admin/users/{userId}", adminUser.getId()).cookie(adminCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("You cannot suspend or delete your own account"));
    }

    @Test
    @DisplayName("Should soft delete user and block subsequent login")
    void shouldSoftDeleteUserAndBlockLogin() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-delete@example.com", true);
        User targetUser = registerVerifiedUser("delete-target@example.com", "Delete Target");

        mockMvc.perform(delete("/api/admin/users/{userId}", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false))
                .andExpect(jsonPath("$.data.deleted_at").value(notNullValue()));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "delete-target@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Should return 200 when deleting an already soft-deleted user")
    void shouldIdempotentlySoftDeleteUser() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-idempotent-delete@example.com", true);
        User targetUser = registerVerifiedUser("idempotent-delete@example.com", "Idempotent Delete Target");

        mockMvc.perform(delete("/api/admin/users/{userId}", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deleted_at").value(notNullValue()));

        mockMvc.perform(delete("/api/admin/users/{userId}", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deleted_at").value(notNullValue()))
                .andExpect(jsonPath("$.data.active").value(false));
    }

    @Test
    @DisplayName("Should idempotently suspend and reactivate users")
    void shouldIdempotentlySuspendAndReactivateUser() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-idempotent-user@example.com", true);
        User targetUser = registerVerifiedUser("idempotent-user@example.com", "Idempotent User");

        mockMvc.perform(post("/api/admin/users/{userId}/suspend", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(post("/api/admin/users/{userId}/suspend", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(post("/api/admin/users/{userId}/reactivate", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));

        mockMvc.perform(post("/api/admin/users/{userId}/reactivate", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    @DisplayName("Should suspend and reactivate organization for platform admin")
    void shouldSuspendAndReactivateOrganizationForPlatformAdmin() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-org-ops@example.com", true);
        Organization organization = createOrganization("Org Suspend Target", "org-suspend-target");

        mockMvc.perform(post("/api/admin/organizations/{organizationId}/suspend", organization.getId())
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

        mockMvc.perform(post("/api/admin/organizations/{organizationId}/reactivate", organization.getId())
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Should idempotently suspend and reactivate organizations")
    void shouldIdempotentlySuspendAndReactivateOrganization() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-idempotent-org@example.com", true);
        Organization organization = createOrganization("Org Idempotent Target", "org-idempotent-target");

        mockMvc.perform(post("/api/admin/organizations/{organizationId}/suspend", organization.getId())
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

        mockMvc.perform(post("/api/admin/organizations/{organizationId}/suspend", organization.getId())
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

        mockMvc.perform(post("/api/admin/organizations/{organizationId}/reactivate", organization.getId())
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        mockMvc.perform(post("/api/admin/organizations/{organizationId}/reactivate", organization.getId())
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Should filter user list by email, active status, and search")
    void shouldFilterUserList() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-user-filter@example.com", true);
        registerVerifiedUser("filter-alpha@example.com", "Filter Alpha User");
        User inactiveUser = registerVerifiedUser("filter-beta@example.com", "Filter Beta User");
        inactiveUser.setActive(false);
        userRepository.save(inactiveUser);

        mockMvc.perform(get("/api/admin/users")
                        .param("email", "filter-alpha")
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].email").value("filter-alpha@example.com"))
                .andExpect(jsonPath("$.data.items[0].masked_email").doesNotExist());

        mockMvc.perform(get("/api/admin/users")
                        .param("active", "false")
                        .param("full_name", "Filter Beta")
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].active").value(false));

        mockMvc.perform(get("/api/admin/users")
                        .param("search", "Filter Alpha")
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].full_name").value("Filter Alpha User"));
    }

    @Test
    @DisplayName("Should paginate user list")
    void shouldPaginateUserList() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-user-page@example.com", true);
        registerVerifiedUser("page-user-one@example.com", "Page User One");
        registerVerifiedUser("page-user-two@example.com", "Page User Two");
        registerVerifiedUser("page-user-three@example.com", "Page User Three");

        mockMvc.perform(get("/api/admin/users")
                        .param("search", "page-user")
                        .param("size", "2")
                        .param("page", "0")
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.meta.total").value(3))
                .andExpect(jsonPath("$.data.meta.current_page").value(1));
    }

    @Test
    @DisplayName("Should sort user list by created alias")
    void shouldSortUserListByCreatedAlias() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-user-sort@example.com", true);

        mockMvc.perform(get("/api/admin/users")
                        .param("sort", "created,desc")
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isArray());
    }

    @Test
    @DisplayName("Should sort organization list by created alias")
    void shouldSortOrganizationListByCreatedAlias() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-org-sort@example.com", true);
        createOrganization("Sort Alias Org", "sort-alias-org");

        mockMvc.perform(get("/api/admin/organizations")
                        .param("sort", "created,desc")
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isArray());
    }

    @Test
    @DisplayName("Should exclude soft-deleted users by default and include them when requested")
    void shouldRespectIncludeDeletedFilterOnUserList() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-deleted-filter@example.com", true);
        User deletedUser = registerVerifiedUser("list-deleted-user@example.com", "List Deleted User");
        registerVerifiedUser("list-active-user@example.com", "List Active User");

        mockMvc.perform(delete("/api/admin/users/{userId}", deletedUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/users")
                        .param("email", "list-active-user@example.com")
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].full_name").value("List Active User"))
                .andExpect(jsonPath("$.data.items[0].deleted_at").doesNotExist());

        mockMvc.perform(get("/api/admin/users")
                        .param("email", "list-")
                        .param("includeDeleted", "true")
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)));
    }

    @Test
    @DisplayName("Should mask emails in support inspect responses and omit sensitive fields")
    void shouldMaskEmailsInSupportInspectResponses() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-support@example.com", true);
        User targetUser = registerVerifiedUser("support-inspect@example.com", "Support Inspect User");
        Organization organization = createOrganization("Support Inspect Org", "support-inspect-org");

        mockMvc.perform(get("/api/admin/support/users/{userId}", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.masked_email").value("s***@example.com"))
                .andExpect(jsonPath("$.data.email").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.deleted_at").doesNotExist());

        mockMvc.perform(get("/api/admin/support/organizations/{organizationId}", organization.getId())
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(organization.getId().toString()))
                .andExpect(jsonPath("$.data.members").isArray());
    }

    @Test
    @DisplayName("Should expose deletedAt when inspecting a soft-deleted user")
    void shouldExposeDeletedAtOnSupportInspectForDeletedUser() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-deleted-inspect@example.com", true);
        User targetUser = registerVerifiedUser("deleted-inspect@example.com", "Deleted Inspect User");

        mockMvc.perform(delete("/api/admin/users/{userId}", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/support/users/{userId}", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deleted_at").value(notNullValue()))
                .andExpect(jsonPath("$.data.active").value(false))
                .andExpect(jsonPath("$.data.masked_email").value("d***@example.com"));
    }

    @Test
    @DisplayName("Should return user detail for platform admin and staff")
    void shouldReturnUserDetailForPlatformAdminAndStaff() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-user-detail@example.com", true);
        Cookie staffCookie = loginRegisteredUserWithPlatformStaff("platform-staff-user-detail@example.com");
        User targetUser = registerVerifiedUser("user-detail-target@example.com", "User Detail Target");
        assignPlatformStaffRole(targetUser);

        mockMvc.perform(get("/api/admin/users/{userId}", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(targetUser.getId().toString()))
                .andExpect(jsonPath("$.data.full_name").value("User Detail Target"))
                .andExpect(jsonPath("$.data.email").value("user-detail-target@example.com"))
                .andExpect(jsonPath("$.data.masked_email").doesNotExist())
                .andExpect(jsonPath("$.data.platform_role_codes", hasSize(1)))
                .andExpect(jsonPath("$.data.platform_role_codes[0]").value(PlatformRoleSeeder.PLATFORM_STAFF_CODE))
                .andExpect(jsonPath("$.data.memberships").doesNotExist());

        mockMvc.perform(get("/api/admin/users/{userId}", targetUser.getId()).cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(targetUser.getId().toString()));
    }

    @Test
    @DisplayName("Should return organization detail for platform admin and staff")
    void shouldReturnOrganizationDetailForPlatformAdminAndStaff() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-org-detail@example.com", true);
        Cookie staffCookie = loginRegisteredUserWithPlatformStaff("platform-staff-org-detail@example.com");
        Organization organization = createOrganization("Org Detail Target", "org-detail-target");

        mockMvc.perform(get("/api/admin/organizations/{organizationId}", organization.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(organization.getId().toString()))
                .andExpect(jsonPath("$.data.name").value("Org Detail Target"))
                .andExpect(jsonPath("$.data.membership_count").value(0))
                .andExpect(jsonPath("$.data.api_consumer_count").value(0))
                .andExpect(jsonPath("$.data.api_service_count").value(0))
                .andExpect(jsonPath("$.data.api_key_count").value(0))
                .andExpect(jsonPath("$.data.members").doesNotExist());

        mockMvc.perform(get("/api/admin/organizations/{organizationId}", organization.getId()).cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slug").value("org-detail-target"));
    }

    @Test
    @DisplayName("Should return 404 for missing user or organization detail")
    void shouldReturn404ForMissingAdminDetailResources() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-detail-404@example.com", true);
        UUID missingUserId = UUID.randomUUID();
        UUID missingOrganizationId = UUID.randomUUID();

        mockMvc.perform(get("/api/admin/users/{userId}", missingUserId).cookie(adminCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get("/api/admin/organizations/{organizationId}", missingOrganizationId).cookie(adminCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should return 403 when regular user requests admin detail endpoints")
    void shouldRejectRegularUserFromAdminDetailEndpoints() throws Exception {
        Cookie authCookie = loginRegisteredUser("regular-user-detail@example.com", false);
        User targetUser = registerVerifiedUser("detail-forbidden-user@example.com", "Detail Forbidden User");
        Organization organization = createOrganization("Detail Forbidden Org", "detail-forbidden-org");

        mockMvc.perform(get("/api/admin/users/{userId}", targetUser.getId()).cookie(authCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/organizations/{organizationId}", organization.getId()).cookie(authCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should update user status via PATCH and keep POST aliases working")
    void shouldUpdateUserStatusViaPatchAndKeepPostAliasesWorking() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-patch-user@example.com", true);
        User targetUser = registerVerifiedUser("patch-user-target@example.com", "Patch User Target");

        mockMvc.perform(patch("/api/admin/users/{userId}/status", targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "active": false
                                }
                                """)
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(patch("/api/admin/users/{userId}/status", targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "active": true
                                }
                                """)
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));

        mockMvc.perform(post("/api/admin/users/{userId}/suspend", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(post("/api/admin/users/{userId}/reactivate", targetUser.getId()).cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    @DisplayName("Should update organization status via PATCH and keep POST aliases working")
    void shouldUpdateOrganizationStatusViaPatchAndKeepPostAliasesWorking() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-patch-org@example.com", true);
        Organization organization = createOrganization("Patch Org Target", "patch-org-target");

        mockMvc.perform(patch("/api/admin/organizations/{organizationId}/status", organization.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "SUSPENDED"
                                }
                                """)
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

        mockMvc.perform(patch("/api/admin/organizations/{organizationId}/status", organization.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "ACTIVE"
                                }
                                """)
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        mockMvc.perform(post("/api/admin/organizations/{organizationId}/suspend", organization.getId())
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

        mockMvc.perform(post("/api/admin/organizations/{organizationId}/reactivate", organization.getId())
                        .cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Should return 400 when platform admin tries to self-suspend via PATCH")
    void shouldRejectSelfSuspendViaPatch() throws Exception {
        Cookie adminCookie = loginRegisteredUser("platform-admin-self-patch@example.com", true);
        User adminUser = userRepository.findByEmail("platform-admin-self-patch@example.com").orElseThrow();

        mockMvc.perform(patch("/api/admin/users/{userId}/status", adminUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "active": false
                                }
                                """)
                        .cookie(adminCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("You cannot suspend or delete your own account"));
    }

    @Test
    @DisplayName("Should return 403 when platform staff tries PATCH status endpoints")
    void shouldRejectPlatformStaffFromPatchStatusEndpoints() throws Exception {
        Cookie staffCookie = loginRegisteredUserWithPlatformStaff("platform-staff-patch@example.com");
        User targetUser = registerVerifiedUser("staff-patch-target@example.com", "Staff Patch Target");
        Organization organization = createOrganization("Staff Patch Org", "staff-patch-org");

        mockMvc.perform(patch("/api/admin/users/{userId}/status", targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "active": false
                                }
                                """)
                        .cookie(staffCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/admin/organizations/{organizationId}/status", organization.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "SUSPENDED"
                                }
                                """)
                        .cookie(staffCookie))
                .andExpect(status().isForbidden());
    }

    private User registerVerifiedUser(String email, String fullName) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "%s"
                                }
                                """.formatted(email, fullName)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        return userRepository.save(user);
    }

    private Cookie loginRegisteredUser(String email, boolean assignPlatformAdmin) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Admin Test User"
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

    private Organization createOrganization(String name, String slug) {
        Organization organization = new Organization();
        organization.setName(name);
        organization.setSlug(slug);
        return organizationRepository.save(organization);
    }

    private Cookie loginRegisteredUserWithPlatformStaff(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Platform Staff User"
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
}
