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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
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
class AdminPlatformAccessMatrixTest {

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

    private Cookie platformAdminCookie;
    private Cookie platformStaffCookie;
    private Cookie regularUserCookie;
    private User targetUser;
    private Organization organization;
    private Role staffRole;

    @BeforeEach
    void setUp() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        platformAdminCookie = loginRegisteredUser("matrix-admin-" + suffix + "@example.com", true);
        platformStaffCookie = loginRegisteredUserWithPlatformStaff("matrix-staff-" + suffix + "@example.com");
        regularUserCookie = loginRegisteredUser("matrix-regular-" + suffix + "@example.com", false);
        targetUser = registerVerifiedUser("matrix-target-" + suffix + "@example.com", "Matrix Target");
        organization = createOrganization("Matrix Org " + suffix, "matrix-org-" + suffix);
        staffRole = requirePlatformRole(PlatformRoleSeeder.PLATFORM_STAFF_CODE);
    }

    @Nested
    @DisplayName("Profile GET/PATCH")
    class ProfileAccess {

        @Test
        @DisplayName("Should allow platform admin to read and update own profile")
        void shouldAllowPlatformAdminProfileAccess() throws Exception {
            mockMvc.perform(get("/api/users/me").cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").exists());

            mockMvc.perform(patch("/api/users/me")
                            .cookie(platformAdminCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "full_name": "Matrix Admin Profile"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.full_name").value("Matrix Admin Profile"));
        }

        @Test
        @DisplayName("Should allow platform staff to read and update own profile")
        void shouldAllowPlatformStaffProfileAccess() throws Exception {
            mockMvc.perform(get("/api/users/me").cookie(platformStaffCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").exists());

            mockMvc.perform(patch("/api/users/me")
                            .cookie(platformStaffCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "full_name": "Matrix Staff Profile"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.full_name").value("Matrix Staff Profile"));
        }

        @Test
        @DisplayName("Should allow regular user to read and update own profile")
        void shouldAllowRegularUserProfileAccess() throws Exception {
            mockMvc.perform(get("/api/users/me").cookie(regularUserCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").exists());

            mockMvc.perform(patch("/api/users/me")
                            .cookie(regularUserCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "full_name": "Matrix Regular Profile"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.full_name").value("Matrix Regular Profile"));
        }
    }

    @Nested
    @DisplayName("Admin lists, detail, logs, and analytics")
    class AdminReadAccess {

        @Test
        @DisplayName("Should allow platform admin and staff to access admin read endpoints")
        void shouldAllowAdminAndStaffReadAccess() throws Exception {
            for (Cookie cookie : new Cookie[] {platformAdminCookie, platformStaffCookie}) {
                mockMvc.perform(get("/api/admin/organizations").cookie(cookie))
                        .andExpect(status().isOk());

                mockMvc.perform(get("/api/admin/users").cookie(cookie))
                        .andExpect(status().isOk());

                mockMvc.perform(get("/api/admin/users/{userId}", targetUser.getId()).cookie(cookie))
                        .andExpect(status().isOk());

                mockMvc.perform(get("/api/admin/organizations/{organizationId}", organization.getId()).cookie(cookie))
                        .andExpect(status().isOk());

                mockMvc.perform(get("/api/admin/support/users/{userId}", targetUser.getId()).cookie(cookie))
                        .andExpect(status().isOk());

                mockMvc.perform(get("/api/admin/support/organizations/{organizationId}", organization.getId())
                                .cookie(cookie))
                        .andExpect(status().isOk());

                mockMvc.perform(get("/api/admin/usage-logs").cookie(cookie))
                        .andExpect(status().isOk());

                mockMvc.perform(get("/api/admin/analytics/overview").cookie(cookie))
                        .andExpect(status().isOk());

                mockMvc.perform(get("/api/admin/analytics/timeseries")
                                .cookie(cookie)
                                .param("bucket", "HOUR"))
                        .andExpect(status().isOk());

                mockMvc.perform(get("/api/admin/analytics/breakdown/organizations").cookie(cookie))
                        .andExpect(status().isOk());
            }
        }

        @Test
        @DisplayName("Should deny regular user access to admin read endpoints")
        void shouldDenyRegularUserReadAccess() throws Exception {
            mockMvc.perform(get("/api/admin/organizations").cookie(regularUserCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/users").cookie(regularUserCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/users/{userId}", targetUser.getId()).cookie(regularUserCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/organizations/{organizationId}", organization.getId())
                            .cookie(regularUserCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/support/users/{userId}", targetUser.getId()).cookie(regularUserCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/support/organizations/{organizationId}", organization.getId())
                            .cookie(regularUserCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/usage-logs").cookie(regularUserCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/analytics/overview").cookie(regularUserCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/analytics/timeseries")
                            .cookie(regularUserCookie)
                            .param("bucket", "HOUR"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should allow only platform admin to access admin health")
        void shouldRestrictAdminHealthToPlatformAdmin() throws Exception {
            mockMvc.perform(get("/api/admin/health").cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ok"));

            mockMvc.perform(get("/api/admin/health").cookie(platformStaffCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/health").cookie(regularUserCookie))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Suspend, status PATCH, DELETE user, org suspend")
    class AdminMutationAccess {

        @Test
        @DisplayName("Should allow platform admin to mutate user and organization status")
        void shouldAllowPlatformAdminMutations() throws Exception {
            User mutationTarget = registerVerifiedUser(
                    "matrix-mutation-target-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com",
                    "Mutation Target"
            );
            Organization mutationOrg = createOrganization(
                    "Mutation Org",
                    "matrix-mutation-org-" + UUID.randomUUID().toString().substring(0, 8)
            );

            mockMvc.perform(patch("/api/admin/users/{userId}/status", mutationTarget.getId())
                            .cookie(platformAdminCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "active": false
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.active").value(false));

            mockMvc.perform(patch("/api/admin/organizations/{organizationId}/status", mutationOrg.getId())
                            .cookie(platformAdminCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "status": "SUSPENDED"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("SUSPENDED"));
        }

        @Test
        @DisplayName("Should deny platform staff and regular users from admin mutation endpoints")
        void shouldDenyStaffAndRegularUserMutations() throws Exception {
            for (Cookie cookie : new Cookie[] {platformStaffCookie, regularUserCookie}) {
                mockMvc.perform(patch("/api/admin/users/{userId}/status", targetUser.getId())
                                .cookie(cookie)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "active": false
                                        }
                                        """))
                        .andExpect(status().isForbidden());

                mockMvc.perform(patch("/api/admin/organizations/{organizationId}/status", organization.getId())
                                .cookie(cookie)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "status": "SUSPENDED"
                                        }
                                        """))
                        .andExpect(status().isForbidden());

                mockMvc.perform(post("/api/admin/users/{userId}/suspend", targetUser.getId()).cookie(cookie))
                        .andExpect(status().isForbidden());

                mockMvc.perform(post("/api/admin/users/{userId}/reactivate", targetUser.getId()).cookie(cookie))
                        .andExpect(status().isForbidden());

                mockMvc.perform(delete("/api/admin/users/{userId}", targetUser.getId()).cookie(cookie))
                        .andExpect(status().isForbidden());

                mockMvc.perform(post("/api/admin/organizations/{organizationId}/suspend", organization.getId())
                                .cookie(cookie))
                        .andExpect(status().isForbidden());

                mockMvc.perform(post("/api/admin/organizations/{organizationId}/reactivate", organization.getId())
                                .cookie(cookie))
                        .andExpect(status().isForbidden());
            }
        }
    }

    @Nested
    @DisplayName("Role management")
    class RoleManagementAccess {

        @Test
        @DisplayName("Should allow only platform admin to list all platform roles")
        void shouldRestrictRoleListToPlatformAdmin() throws Exception {
            mockMvc.perform(get("/api/admin/roles").cookie(platformAdminCookie))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/admin/roles").cookie(platformStaffCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/admin/roles").cookie(regularUserCookie))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should allow platform admin and staff to list user role assignments")
        void shouldAllowAdminAndStaffUserRoleAssignments() throws Exception {
            assignPlatformRole(targetUser, PlatformRoleSeeder.PLATFORM_STAFF_CODE);

            mockMvc.perform(get("/api/admin/users/{userId}/roles", targetUser.getId()).cookie(platformAdminCookie))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/admin/users/{userId}/roles", targetUser.getId()).cookie(platformStaffCookie))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/admin/users/{userId}/roles", targetUser.getId()).cookie(regularUserCookie))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should allow only platform admin to assign or remove roles")
        void shouldRestrictRoleMutationsToPlatformAdmin() throws Exception {
            mockMvc.perform(post("/api/admin/users/{userId}/roles", targetUser.getId())
                            .cookie(platformAdminCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "role_code": "%s"
                                    }
                                    """.formatted(PlatformRoleSeeder.PLATFORM_STAFF_CODE)))
                    .andExpect(status().isOk());

            mockMvc.perform(delete("/api/admin/users/{userId}/roles/{roleId}", targetUser.getId(), staffRole.getId())
                            .cookie(platformAdminCookie))
                    .andExpect(status().isNoContent());

            mockMvc.perform(post("/api/admin/users/{userId}/roles", targetUser.getId())
                            .cookie(platformStaffCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "role_code": "%s"
                                    }
                                    """.formatted(PlatformRoleSeeder.PLATFORM_STAFF_CODE)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(delete("/api/admin/users/{userId}/roles/{roleId}", targetUser.getId(), staffRole.getId())
                            .cookie(platformStaffCookie))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/admin/users/{userId}/roles", targetUser.getId())
                            .cookie(regularUserCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "role_code": "%s"
                                    }
                                    """.formatted(PlatformRoleSeeder.PLATFORM_STAFF_CODE)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(delete("/api/admin/users/{userId}/roles/{roleId}", targetUser.getId(), staffRole.getId())
                            .cookie(regularUserCookie))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Existing AdminController route regression")
    class AdminRouteRegression {

        @Test
        @DisplayName("Should preserve legacy POST suspend/reactivate and DELETE routes for platform admin")
        void shouldPreserveLegacyAdminRoutesForPlatformAdmin() throws Exception {
            User regressionUser = registerVerifiedUser(
                    "matrix-regression-user-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com",
                    "Regression User"
            );
            Organization regressionOrg = createOrganization(
                    "Regression Org",
                    "matrix-regression-org-" + UUID.randomUUID().toString().substring(0, 8)
            );

            mockMvc.perform(get("/api/admin/health").cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ok"));

            mockMvc.perform(get("/api/admin/organizations").cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(200))
                    .andExpect(jsonPath("$.data.items").isArray());

            mockMvc.perform(get("/api/admin/users").cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(200))
                    .andExpect(jsonPath("$.data.items").isArray());

            mockMvc.perform(get("/api/admin/support/users/{userId}", regressionUser.getId()).cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.id").value(regressionUser.getId().toString()));

            mockMvc.perform(get("/api/admin/support/organizations/{organizationId}", regressionOrg.getId())
                            .cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.id").value(regressionOrg.getId().toString()));

            mockMvc.perform(post("/api/admin/users/{userId}/suspend", regressionUser.getId()).cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.active").value(false))
                    .andExpect(jsonPath("$.data.email").value(notNullValue()))
                    .andExpect(jsonPath("$.data.masked_email").doesNotExist());

            mockMvc.perform(post("/api/admin/users/{userId}/reactivate", regressionUser.getId()).cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.active").value(true));

            mockMvc.perform(post("/api/admin/organizations/{organizationId}/suspend", regressionOrg.getId())
                            .cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

            mockMvc.perform(post("/api/admin/organizations/{organizationId}/reactivate", regressionOrg.getId())
                            .cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("ACTIVE"));

            mockMvc.perform(delete("/api/admin/users/{userId}", regressionUser.getId()).cookie(platformAdminCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.active").value(false))
                    .andExpect(jsonPath("$.data.deleted_at").value(notNullValue()));
        }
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
                                  "full_name": "Matrix Test User"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);

        if (assignPlatformAdmin) {
            assignPlatformAdminRole(user);
        }

        return loginUser(email);
    }

    private Cookie loginRegisteredUserWithPlatformStaff(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Matrix Staff User"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
        assignPlatformStaffRole(user);

        return loginUser(email);
    }

    private Cookie loginUser(String email) throws Exception {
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

    private void assignPlatformAdminRole(User user) {
        Role platformAdmin = requirePlatformRole(PlatformRoleSeeder.PLATFORM_ADMIN_CODE);
        if (userPlatformRoleRepository.existsByUserIdAndRoleId(user.getId(), platformAdmin.getId())) {
            return;
        }

        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(user);
        assignment.setRole(platformAdmin);
        userPlatformRoleRepository.save(assignment);
    }

    private void assignPlatformStaffRole(User user) {
        Role platformStaff = requirePlatformRole(PlatformRoleSeeder.PLATFORM_STAFF_CODE);
        if (userPlatformRoleRepository.existsByUserIdAndRoleId(user.getId(), platformStaff.getId())) {
            return;
        }

        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(user);
        assignment.setRole(platformStaff);
        userPlatformRoleRepository.save(assignment);
    }

    private void assignPlatformRole(User user, String roleCode) {
        Role role = requirePlatformRole(roleCode);
        if (userPlatformRoleRepository.existsByUserIdAndRoleId(user.getId(), role.getId())) {
            return;
        }

        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(user);
        assignment.setRole(role);
        userPlatformRoleRepository.save(assignment);
    }

    private Role requirePlatformRole(String roleCode) {
        return roleRepository.findByCode(roleCode).orElseGet(() -> {
            Role role = new Role();
            role.setName(roleCode);
            role.setCode(roleCode);
            role.setScopeType(ScopeType.PLATFORM);
            role.setSystemRole(true);
            return roleRepository.save(role);
        });
    }
}
