package com.ga.gatekeeper.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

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
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should reject unauthenticated users from protected endpoints")
    void protectedEndpointShouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/auth/protected"))
                .andExpect(status().isUnauthorized());
    }


}
