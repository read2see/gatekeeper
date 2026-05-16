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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
