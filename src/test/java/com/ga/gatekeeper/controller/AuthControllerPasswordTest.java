package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.JwtUtils;
import com.ga.gatekeeper.service.UserTokenService;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerPasswordTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserTokenService userTokenService;

    @Test
    @DisplayName("Should complete forgot, reset, and login with new password")
    void shouldCompleteForgotResetAndLoginFlow() throws Exception {
        registerVerifiedUser("reset-flow@example.com", "password123", "Reset Flow User");

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "reset-flow@example.com"
                                }
                                """))
                .andExpect(status().isAccepted());

        User user = userRepository.findByEmail("reset-flow@example.com").orElseThrow();
        String rawToken = userTokenService.issueToken(user, TokenType.PASSWORD_RESET).rawToken();

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "password": "new-password456"
                                }
                                """.formatted(rawToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Your password has been reset. You can now log in."));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "reset-flow@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "reset-flow@example.com",
                                  "password": "new-password456"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("reset-flow@example.com"));
    }

    @Test
    @DisplayName("Should return 202 for forgot-password even when email is unknown")
    void shouldReturnAcceptedForUnknownEmailOnForgotPassword() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "missing@example.com"
                                }
                                """))
                .andExpect(status().isAccepted());
    }

    @Test
    @DisplayName("Should require auth cookie for change-password")
    void shouldRequireAuthForChangePassword() throws Exception {
        mockMvc.perform(post("/api/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "current_password": "password123",
                                  "new_password": "new-password456"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should change password when authenticated and reject old password")
    void shouldChangePasswordWhenAuthenticated() throws Exception {
        registerVerifiedUser("change-pw@example.com", "password123", "Change Password User");

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "change-pw@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(JwtUtils.ACCESS_TOKEN_COOKIE_NAME))
                .andReturn();

        Cookie authCookie = loginResult.getResponse().getCookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);

        mockMvc.perform(post("/api/auth/change-password")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "current_password": "password123",
                                  "new_password": "new-password456"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Your password has been changed."));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "change-pw@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "change-pw@example.com",
                                  "password": "new-password456"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("change-pw@example.com"));
    }

    @Test
    @DisplayName("Should return 400 with field errors for invalid reset-password payload")
    void shouldReturnValidationErrorsForInvalidResetPasswordPayload() throws Exception {
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "",
                                  "password": "short"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.token").exists())
                .andExpect(jsonPath("$.field_errors.password").exists());
    }

    @Test
    @DisplayName("Should return 400 with field errors for invalid change-password payload")
    void shouldReturnValidationErrorsForInvalidChangePasswordPayload() throws Exception {
        registerVerifiedUser("validation@example.com", "password123", "Validation User");

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "validation@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();

        Cookie authCookie = loginResult.getResponse().getCookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);

        mockMvc.perform(post("/api/auth/change-password")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "current_password": "",
                                  "new_password": "short"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.currentPassword").exists())
                .andExpect(jsonPath("$.field_errors.newPassword").exists());
    }

    @Test
    @DisplayName("Should return 400 for invalid reset token")
    void shouldReturnBadRequestForInvalidResetToken() throws Exception {
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "invalid-token",
                                  "password": "new-password456"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid or expired token"));
    }

    @Test
    @DisplayName("Should return field error on current_password for wrong current password")
    void shouldReturnFieldErrorForWrongCurrentPassword() throws Exception {
        registerVerifiedUser("wrong-pw@example.com", "password123", "Wrong Password User");

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "wrong-pw@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();

        Cookie authCookie = loginResult.getResponse().getCookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);

        mockMvc.perform(post("/api/auth/change-password")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "current_password": "wrong-password",
                                  "new_password": "new-password456"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field_errors.current_password")
                        .value("Current password is incorrect"));
    }

    @Test
    @DisplayName("Should return field error on new_password when new password matches current password")
    void shouldReturnFieldErrorWhenNewPasswordMatchesCurrent() throws Exception {
        registerVerifiedUser("same-pw@example.com", "password123", "Same Password User");

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "same-pw@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();

        Cookie authCookie = loginResult.getResponse().getCookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);

        mockMvc.perform(post("/api/auth/change-password")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "current_password": "password123",
                                  "new_password": "password123"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field_errors.new_password")
                        .value("New password must be different from current password"));
    }

    private void registerVerifiedUser(String email, String password, String fullName) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s",
                                  "full_name": "%s"
                                }
                                """.formatted(email, password, fullName)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
    }
}
