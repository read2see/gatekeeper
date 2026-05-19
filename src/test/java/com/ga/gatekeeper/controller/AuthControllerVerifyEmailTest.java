package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.service.UserTokenService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "app.mail.frontend-base-url=http://localhost:3000")
class AuthControllerVerifyEmailTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserTokenService userTokenService;

    @Test
    @DisplayName("Should verify email with valid token and allow login")
    void shouldVerifyEmailWithValidToken() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "verify@example.com",
                                  "password": "password123",
                                  "full_name": "Verify User"
                                }
                                """))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail("verify@example.com").orElseThrow();
        assertThat(user.isEmailVerified()).isFalse();

        String rawToken = userTokenService.issueToken(user, TokenType.EMAIL_VERIFICATION).rawToken();

        mockMvc.perform(get("/api/auth/verify-email").param("token", rawToken))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost:3000/auth/login?verified=1"));

        User verifiedUser = userRepository.findByEmail("verify@example.com").orElseThrow();
        assertThat(verifiedUser.isEmailVerified()).isTrue();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "verify@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("verify@example.com"));
    }
}
