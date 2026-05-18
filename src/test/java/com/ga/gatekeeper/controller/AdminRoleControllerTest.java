package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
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

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminRoleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserPlatformRoleRepository userPlatformRoleRepository;

    @Test
    @DisplayName("Should list platform roles with permission codes for platform admin")
    void shouldListPlatformRolesForAdmin() throws Exception {
        Cookie authCookie = loginRegisteredUser("roles-admin-list@example.com", true);

        mockMvc.perform(get("/api/admin/roles").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].code").value(PlatformRoleSeeder.PLATFORM_ADMIN_CODE))
                .andExpect(jsonPath("$.data[0].permission_codes").isArray())
                .andExpect(jsonPath("$.data[1].code").value(PlatformRoleSeeder.PLATFORM_STAFF_CODE))
                .andExpect(jsonPath("$.data[1].permission_codes").isArray());
    }

    @Test
    @DisplayName("Should assign PLATFORM_STAFF role to user")
    void shouldAssignPlatformStaffRole() throws Exception {
        Cookie authCookie = loginRegisteredUser("roles-admin-assign@example.com", true);
        User targetUser = registerVerifiedUser("roles-target-assign@example.com", "Role Target");

        mockMvc.perform(post("/api/admin/users/{userId}/roles", targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "%s"
                                }
                                """.formatted(PlatformRoleSeeder.PLATFORM_STAFF_CODE))
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.role_code").value(PlatformRoleSeeder.PLATFORM_STAFF_CODE))
                .andExpect(jsonPath("$.data.assignment_id").exists())
                .andExpect(jsonPath("$.data.assigned_at").exists());
    }

    @Test
    @DisplayName("Should reject assigning organization role as platform role")
    void shouldRejectAssigningOrganizationRole() throws Exception {
        Cookie authCookie = loginRegisteredUser("roles-admin-org-reject@example.com", true);
        User targetUser = registerVerifiedUser("roles-target-org-reject@example.com", "Org Role Target");

        mockMvc.perform(post("/api/admin/users/{userId}/roles", targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "%s"
                                }
                                """.formatted(OrganizationRoleSeeder.ORG_OWNER_CODE))
                        .cookie(authCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Role must be a platform role"));
    }

    @Test
    @DisplayName("Should return existing assignment when platform role is assigned twice")
    void shouldReturnExistingAssignmentOnDuplicateAssign() throws Exception {
        Cookie authCookie = loginRegisteredUser("roles-admin-dup@example.com", true);
        User targetUser = registerVerifiedUser("roles-target-dup@example.com", "Duplicate Target");
        assignPlatformRole(targetUser, PlatformRoleSeeder.PLATFORM_STAFF_CODE);

        MvcResult firstResult = mockMvc.perform(post("/api/admin/users/{userId}/roles", targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "%s"
                                }
                                """.formatted(PlatformRoleSeeder.PLATFORM_STAFF_CODE))
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andReturn();

        String firstAssignmentId = readJsonPath(firstResult, "$.data.assignment_id");

        mockMvc.perform(post("/api/admin/users/{userId}/roles", targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "%s"
                                }
                                """.formatted(PlatformRoleSeeder.PLATFORM_STAFF_CODE))
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignment_id").value(firstAssignmentId));
    }

    @Test
    @DisplayName("Should remove platform role assignment")
    void shouldRemovePlatformRole() throws Exception {
        Cookie authCookie = loginRegisteredUser("roles-admin-remove@example.com", true);
        User targetUser = registerVerifiedUser("roles-target-remove@example.com", "Remove Target");
        Role staffRole = requirePlatformRole(PlatformRoleSeeder.PLATFORM_STAFF_CODE);
        assignPlatformRole(targetUser, PlatformRoleSeeder.PLATFORM_STAFF_CODE);

        mockMvc.perform(delete("/api/admin/users/{userId}/roles/{roleId}", targetUser.getId(), staffRole.getId())
                        .cookie(authCookie))
                .andExpect(status().isNoContent());

        List<UserPlatformRole> assignments = userPlatformRoleRepository.findByUserId(targetUser.getId());
        assertThat(assignments).noneMatch(assignment -> staffRole.getId().equals(assignment.getRole().getId()));
    }

    @Test
    @DisplayName("Should reject removing the last platform administrator")
    void shouldRejectRemovingLastPlatformAdmin() throws Exception {
        User soleAdmin = registerVerifiedUser("roles-sole-admin@example.com", "Sole Admin");
        assignPlatformAdminRole(soleAdmin);
        removeAllPlatformAdminAssignmentsExcept(soleAdmin.getId());

        Cookie authCookie = loginUser(soleAdmin.getEmail());
        Role adminRole = requirePlatformRole(PlatformRoleSeeder.PLATFORM_ADMIN_CODE);

        mockMvc.perform(delete("/api/admin/users/{userId}/roles/{roleId}", soleAdmin.getId(), adminRole.getId())
                        .cookie(authCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cannot remove the last platform administrator"));
    }

    @Test
    @DisplayName("Should reject actor removing their own last platform admin role")
    void shouldRejectSelfRemovingLastPlatformAdminRole() throws Exception {
        User soleAdmin = registerVerifiedUser("roles-self-lockout@example.com", "Self Lockout Admin");
        assignPlatformAdminRole(soleAdmin);
        removeAllPlatformAdminAssignmentsExcept(soleAdmin.getId());

        Cookie authCookie = loginUser(soleAdmin.getEmail());
        Role adminRole = requirePlatformRole(PlatformRoleSeeder.PLATFORM_ADMIN_CODE);

        mockMvc.perform(delete("/api/admin/users/{userId}/roles/{roleId}", soleAdmin.getId(), adminRole.getId())
                        .cookie(authCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cannot remove the last platform administrator"));
    }

    @Test
    @DisplayName("Should allow platform staff to list user role assignments")
    void shouldAllowPlatformStaffToListUserRoles() throws Exception {
        Cookie staffCookie = loginRegisteredUserWithPlatformStaff("roles-staff-view@example.com");
        User targetUser = registerVerifiedUser("roles-target-staff-view@example.com", "Staff View Target");
        assignPlatformRole(targetUser, PlatformRoleSeeder.PLATFORM_STAFF_CODE);

        mockMvc.perform(get("/api/admin/users/{userId}/roles", targetUser.getId()).cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].role_code").value(PlatformRoleSeeder.PLATFORM_STAFF_CODE));
    }

    @Test
    @DisplayName("Should reject platform staff from listing all platform roles")
    void shouldRejectPlatformStaffFromListingAllRoles() throws Exception {
        Cookie staffCookie = loginRegisteredUserWithPlatformStaff("roles-staff-list@example.com");

        mockMvc.perform(get("/api/admin/roles").cookie(staffCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should reject platform staff from assigning or removing roles")
    void shouldRejectPlatformStaffFromMutatingRoles() throws Exception {
        Cookie staffCookie = loginRegisteredUserWithPlatformStaff("roles-staff-mutate@example.com");
        User targetUser = registerVerifiedUser("roles-target-staff-mutate@example.com", "Staff Mutate Target");
        Role staffRole = requirePlatformRole(PlatformRoleSeeder.PLATFORM_STAFF_CODE);
        assignPlatformRole(targetUser, PlatformRoleSeeder.PLATFORM_STAFF_CODE);

        mockMvc.perform(post("/api/admin/users/{userId}/roles", targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "%s"
                                }
                                """.formatted(PlatformRoleSeeder.PLATFORM_STAFF_CODE))
                        .cookie(staffCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/admin/users/{userId}/roles/{roleId}", targetUser.getId(), staffRole.getId())
                        .cookie(staffCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should reject regular user from all role endpoints")
    void shouldRejectRegularUserFromRoleEndpoints() throws Exception {
        Cookie regularCookie = loginRegisteredUser("roles-regular-user@example.com", false);
        User targetUser = registerVerifiedUser("roles-target-regular@example.com", "Regular Target");
        Role staffRole = requirePlatformRole(PlatformRoleSeeder.PLATFORM_STAFF_CODE);

        mockMvc.perform(get("/api/admin/roles").cookie(regularCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/users/{userId}/roles", targetUser.getId()).cookie(regularCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/users/{userId}/roles", targetUser.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role_code": "%s"
                                }
                                """.formatted(PlatformRoleSeeder.PLATFORM_STAFF_CODE))
                        .cookie(regularCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/admin/users/{userId}/roles/{roleId}", targetUser.getId(), staffRole.getId())
                        .cookie(regularCookie))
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
                                  "full_name": "Admin Role Test User"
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

        return loginUser(email);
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

    private void removeAllPlatformAdminAssignmentsExcept(UUID keepUserId) {
        Role adminRole = requirePlatformRole(PlatformRoleSeeder.PLATFORM_ADMIN_CODE);
        userPlatformRoleRepository.findAll().stream()
                .filter(assignment -> adminRole.getId().equals(assignment.getRole().getId()))
                .filter(assignment -> !keepUserId.equals(assignment.getUser().getId()))
                .forEach(userPlatformRoleRepository::delete);
    }

    private String readJsonPath(MvcResult result, String jsonPath) throws Exception {
        return com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), jsonPath);
    }
}
