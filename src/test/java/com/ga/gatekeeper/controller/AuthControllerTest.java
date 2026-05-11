package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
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

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserPlatformRoleRepository userPlatformRoleRepository;

    @Test
    @DisplayName("Should return 201 for valid registration")
    void shouldRegisterUser() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "new-user@example.com",
                                  "password": "password123",
                                  "full_name": "New User"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.email").value("new-user@example.com"))
                .andExpect(jsonPath("$.full_name").value("New User"));
    }

    @Test
    @DisplayName("Should return 400 for invalid registration payload")
    void shouldRejectInvalidRegistration() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "",
                                  "password": "short",
                                  "full_name": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.email").exists())
                .andExpect(jsonPath("$.field_errors.password").exists())
                .andExpect(jsonPath("$.field_errors.fullName").exists());
    }

    @Test
    @DisplayName("Should return generic 400 when email is already registered")
    void shouldRejectDuplicateEmail() throws Exception {
        String payload = """
                {
                  "email": "duplicate@example.com",
                  "password": "password123",
                  "full_name": "Duplicate User"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Email or password are invalid"))
                .andExpect(jsonPath("$.field_errors.email").value("Email or password are invalid"))
                .andExpect(jsonPath("$.field_errors.password").value("Email or password are invalid"))
                .andExpect(jsonPath("$.field_errors.fullName").doesNotExist());
    }

    @Test
    @DisplayName("Should return 200 and Set-Cookie for verified user login")
    void shouldLoginAndSetAuthCookie() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "login-user@example.com",
                                  "password": "password123",
                                  "full_name": "Login User"
                                }
                                """))
                .andExpect(status().isCreated());

        verifyUserEmail("login-user@example.com");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "login-user@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().exists("Set-Cookie"))
                .andExpect(cookie().exists(JwtUtils.ACCESS_TOKEN_COOKIE_NAME))
                .andExpect(jsonPath("$.email").value("login-user@example.com"))
                .andExpect(jsonPath("$.full_name").value("Login User"))
                .andExpect(jsonPath("$.id").value(notNullValue()));
    }

    @Test
    @DisplayName("Should return 403 when email is not verified")
    void shouldRejectLoginWhenEmailNotVerified() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "unverified@example.com",
                                  "password": "password123",
                                  "full_name": "Unverified User"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "unverified@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Email must be verified before login"))
                .andExpect(jsonPath("$.field_errors.email").value("Email must be verified before login"));
    }

    @Test
    @DisplayName("Should return 401 for invalid login credentials")
    void shouldRejectInvalidLoginCredentials() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "bad-login@example.com",
                                  "password": "password123",
                                  "full_name": "Bad Login User"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "bad-login@example.com",
                                  "password": "wrong-password"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Email or password are invalid"))
                .andExpect(jsonPath("$.field_errors.email").value("Email or password are invalid"))
                .andExpect(jsonPath("$.field_errors.password").value("Email or password are invalid"));
    }

    @Test
    @DisplayName("Should return 401 when login email is unknown")
    void shouldRejectUnknownLoginEmail() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "missing@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Email or password are invalid"));
    }

    @Test
    @DisplayName("Should return 204 and clear auth cookie on logout")
    void shouldLogoutAndClearAuthCookie() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(header().exists("Set-Cookie"))
                .andExpect(cookie().exists(JwtUtils.ACCESS_TOKEN_COOKIE_NAME))
                .andExpect(cookie().value(JwtUtils.ACCESS_TOKEN_COOKIE_NAME, ""))
                .andExpect(cookie().maxAge(JwtUtils.ACCESS_TOKEN_COOKIE_NAME, 0));
    }

    @Test
    @DisplayName("Should return 400 for invalid login payload")
    void shouldRejectInvalidLoginPayload() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "",
                                  "password": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field_errors.email").exists())
                .andExpect(jsonPath("$.field_errors.password").exists());
    }

    @Test
    @DisplayName("Should return 401 for unauthenticated me request")
    void shouldRejectUnauthenticatedMeRequest() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should return 200 with current user profile for authenticated request")
    void shouldReturnCurrentUserProfile() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "me-user@example.com",
                                  "password": "password123",
                                  "full_name": "Me User"
                                }
                                """))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail("me-user@example.com").orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
        assignPlatformAdminRole(user);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "me-user@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(JwtUtils.ACCESS_TOKEN_COOKIE_NAME))
                .andReturn();

        Cookie authCookie = loginResult.getResponse().getCookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);

        mockMvc.perform(get("/api/auth/me").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.email").value("me-user@example.com"))
                .andExpect(jsonPath("$.full_name").value("Me User"))
                .andExpect(jsonPath("$.email_verified").value(true))
                .andExpect(jsonPath("$.platform_roles[0]").value("PLATFORM_ADMIN"));
    }

    private void verifyUserEmail(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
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
}
