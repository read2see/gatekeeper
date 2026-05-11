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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Should allow unauthenticated users to access register endpoint")
    void registerEndpointShouldBePublic() throws Exception {
        mockMvc.perform(post("/api/auth/register"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should allow unauthenticated users to access login endpoint")
    void loginEndpointShouldBePublic() throws Exception {
        mockMvc.perform(post("/api/auth/login"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should allow unauthenticated users to access logout endpoint")
    void logoutEndpointShouldBePublic() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Should reject unauthenticated users from protected endpoints")
    void protectedEndpointShouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/auth/protected"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should allow authenticated requests when valid JWT cookie is present")
    void authenticatedRequestWithCookieShouldPassSecurity() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "login-security@example.com",
                                  "password": "password123",
                                  "full_name": "Login Security User"
                                }
                                """))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail("login-security@example.com").orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "login-security@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(JwtUtils.ACCESS_TOKEN_COOKIE_NAME))
                .andReturn();

        Cookie authCookie = loginResult.getResponse().getCookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);

        mockMvc.perform(get("/api/auth/protected").cookie(authCookie))
                .andExpect(status().isNotFound());
    }
}
