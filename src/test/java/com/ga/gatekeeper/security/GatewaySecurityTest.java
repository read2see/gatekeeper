package com.ga.gatekeeper.security;

import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GatewaySecurityTest {

    private static final String API_KEY_HEADER = "X-Api-Key";
    private static final String SAMPLE_API_KEY = "gk_live_sample_key_for_admin_rejection_test";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Should reject gateway requests that only provide JWT authentication")
    void gatewayShouldRejectJwtOnly() throws Exception {
        Cookie authCookie = loginRegisteredUser("gateway-security-jwt@example.com");

        mockMvc.perform(get("/gateway/acme/payments/v1/health").cookie(authCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("invalid_api_key"));
    }

    @Test
    @DisplayName("Should reject admin requests that only provide an API key")
    void adminShouldRejectApiKeyOnly() throws Exception {
        mockMvc.perform(get("/api/organizations").header(API_KEY_HEADER, SAMPLE_API_KEY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should reject protected admin endpoints when only an API key is provided")
    void adminProtectedEndpointShouldRejectApiKeyOnly() throws Exception {
        mockMvc.perform(get("/api/auth/protected").header(API_KEY_HEADER, SAMPLE_API_KEY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should allow protected admin endpoints when a valid JWT cookie is present")
    void adminProtectedEndpointShouldAllowJwt() throws Exception {
        Cookie authCookie = loginRegisteredUser("gateway-security-admin-jwt@example.com");

        mockMvc.perform(get("/api/auth/protected").cookie(authCookie))
                .andExpect(status().isNotFound());
    }

    private Cookie loginRegisteredUser(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Gateway Security User"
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
}
