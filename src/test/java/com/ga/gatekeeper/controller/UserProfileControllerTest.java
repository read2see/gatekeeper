package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.JwtUtils;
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
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Should return 401 for unauthenticated profile request")
    void shouldRejectUnauthenticatedProfileRequest() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should return 200 with current user profile for authenticated request")
    void shouldReturnCurrentUserProfile() throws Exception {
        Cookie authCookie = loginUser("profile-user@example.com", "Profile User");

        mockMvc.perform(get("/api/users/me").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.email").value("profile-user@example.com"))
                .andExpect(jsonPath("$.full_name").value("Profile User"))
                .andExpect(jsonPath("$.avatar_url").value(nullValue()))
                .andExpect(jsonPath("$.email_verified").value(true))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.created_at").value(notNullValue()))
                .andExpect(jsonPath("$.updated_at").value(notNullValue()))
                .andExpect(jsonPath("$.platform_roles").doesNotExist());
    }

    @Test
    @DisplayName("Should update full name and avatar URL for authenticated user")
    void shouldUpdateProfile() throws Exception {
        Cookie authCookie = loginUser("update-profile@example.com", "Update User");

        mockMvc.perform(patch("/api/users/me")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "full_name": "Updated Name",
                                  "avatar_url": "https://cdn.example.com/avatar.png"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.full_name").value("Updated Name"))
                .andExpect(jsonPath("$.avatar_url").value("https://cdn.example.com/avatar.png"));
    }

    @Test
    @DisplayName("Should clear avatar URL when blank string is provided")
    void shouldClearAvatarUrl() throws Exception {
        Cookie authCookie = loginUser("clear-avatar@example.com", "Clear Avatar User");

        mockMvc.perform(patch("/api/users/me")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "avatar_url": "https://cdn.example.com/avatar.png"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar_url").value("https://cdn.example.com/avatar.png"));

        mockMvc.perform(patch("/api/users/me")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "avatar_url": ""
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar_url").value(nullValue()));
    }

    @Test
    @DisplayName("Should return 400 for invalid full name")
    void shouldRejectInvalidFullName() throws Exception {
        Cookie authCookie = loginUser("invalid-name@example.com", "Invalid Name User");

        mockMvc.perform(patch("/api/users/me")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "full_name": "ab"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.fullName").exists());
    }

    @Test
    @DisplayName("Should return 400 for oversized avatar URL")
    void shouldRejectOversizedAvatarUrl() throws Exception {
        Cookie authCookie = loginUser("oversized-avatar@example.com", "Oversized Avatar User");
        String oversizedUrl = "https://example.com/" + "a".repeat(2048);

        mockMvc.perform(patch("/api/users/me")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "avatar_url": "%s"
                                }
                                """.formatted(oversizedUrl)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.avatarUrl").exists());
    }

    @Test
    @DisplayName("Should deactivate current user and block subsequent login")
    void shouldDeactivateCurrentUser() throws Exception {
        Cookie authCookie = loginUser("deactivate-user@example.com", "Deactivate User");

        mockMvc.perform(patch("/api/users/me/status")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "active": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "deactivate-user@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Should return 400 when attempting self-reactivation")
    void shouldRejectSelfReactivation() throws Exception {
        Cookie authCookie = loginUser("reactivate-user@example.com", "Reactivate User");

        mockMvc.perform(patch("/api/users/me/status")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "active": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Self-reactivation requires admin assistance"));
    }

    private Cookie loginUser(String email, String fullName) throws Exception {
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
}
