package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.Role;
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
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "app.encryption.secret=abcdefghijklmnopqrstuvwxyz123456")
class UserProfileControllerTest {

    private static final String BACKEND_BASE_URL = "http://localhost:8085";

    private static Path avatarRoot;

    @DynamicPropertySource
    static void registerAvatarStorageProperties(DynamicPropertyRegistry registry) throws IOException {
        avatarRoot = Files.createTempDirectory("user-profile-avatar-test");
        registry.add("app.avatar.storage.local.root-path", () -> avatarRoot.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserPlatformRoleRepository userPlatformRoleRepository;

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
    @DisplayName("Should update full name only for authenticated user")
    void shouldUpdateProfile() throws Exception {
        Cookie authCookie = loginUser("update-profile@example.com", "Update User");

        mockMvc.perform(patch("/api/users/me")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "full_name": "Updated Name"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.full_name").value("Updated Name"))
                .andExpect(jsonPath("$.avatar_url").value(nullValue()));
    }

    @Test
    @DisplayName("Should not duplicate platform roles when updating profile")
    void shouldNotDuplicatePlatformRolesWhenUpdatingProfile() throws Exception {
        String email = "update-profile-roles@example.com";
        Cookie authCookie = loginUser(email, "Update Role User");
        User user = userRepository.findByEmail(email).orElseThrow();
        assignPlatformRole(user, PlatformRoleSeeder.PLATFORM_STAFF_CODE);

        mockMvc.perform(patch("/api/users/me")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "full_name": "Updated Role User"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.full_name").value("Updated Role User"));

        mockMvc.perform(patch("/api/users/me")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "full_name": "Updated Role User Again"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.full_name").value("Updated Role User Again"));

        Role staffRole = roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_STAFF_CODE).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(
                userPlatformRoleRepository.findByUserIdAndRoleId(user.getId(), staffRole.getId())
        ).isPresent();
        org.assertj.core.api.Assertions.assertThat(userPlatformRoleRepository.findByUserId(user.getId()))
                .hasSize(1);
    }

    @Test
    @DisplayName("Should ignore avatar_url field in profile PATCH")
    void shouldIgnoreAvatarUrlInPatch() throws Exception {
        String email = "ignore-avatar-patch@example.com";
        Cookie authCookie = loginUser(email, "Ignore Avatar Patch User");
        User user = userRepository.findByEmail(email).orElseThrow();
        user.setAvatarUrl("https://cdn.example.com/existing.png");
        userRepository.save(user);

        mockMvc.perform(patch("/api/users/me")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "full_name": "Renamed User",
                                  "avatar_url": "https://cdn.example.com/other.png"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.full_name").value("Renamed User"))
                .andExpect(jsonPath("$.avatar_url").value("https://cdn.example.com/existing.png"));
    }

    @Test
    @DisplayName("Should upload avatar and return managed avatar URL")
    void shouldUploadAvatarWithValidPng() throws Exception {
        String email = "upload-avatar@example.com";
        Cookie authCookie = loginUser(email, "Upload Avatar User");
        UUID userId = userRepository.findByEmail(email).orElseThrow().getId();
        String managedUrl = BACKEND_BASE_URL + "/api/users/" + userId + "/avatar";
        byte[] pngBytes = minimalPngBytes();

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/avatar")
                        .file(new MockMultipartFile("file", "avatar.png", "image/png", pngBytes))
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar_url").value(managedUrl));

        Path storedAvatar = avatarRoot.resolve(userId + ".png");
        assertThat(storedAvatar).exists().isRegularFile();
        assertThat(Files.readAllBytes(storedAvatar)).isEqualTo(pngBytes);
    }

    @Test
    @DisplayName("Should replace avatar content on re-upload")
    void shouldReplaceAvatarOnReupload() throws Exception {
        String email = "reupload-avatar@example.com";
        Cookie authCookie = loginUser(email, "Reupload Avatar User");
        UUID userId = userRepository.findByEmail(email).orElseThrow().getId();
        byte[] initialBytes = minimalPngBytes();
        byte[] replacementBytes = minimalJpegBytes();

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/avatar")
                        .file(new MockMultipartFile("file", "avatar.png", "image/png", initialBytes))
                        .cookie(authCookie))
                .andExpect(status().isOk());

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/avatar")
                        .file(new MockMultipartFile("file", "avatar.jpg", "image/jpeg", replacementBytes))
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar_url").value(BACKEND_BASE_URL + "/api/users/" + userId + "/avatar"));

        mockMvc.perform(get("/api/users/{userId}/avatar", userId))
                .andExpect(status().isOk())
                .andExpect(content().bytes(replacementBytes));
    }

    @Test
    @DisplayName("Should delete avatar and clear avatar URL")
    void shouldDeleteAvatar() throws Exception {
        String email = "delete-avatar@example.com";
        Cookie authCookie = loginUser(email, "Delete Avatar User");

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/avatar")
                        .file(validPngFile())
                        .cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar_url").value(notNullValue()));

        mockMvc.perform(delete("/api/users/me/avatar").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar_url").value(nullValue()));
    }

    @Test
    @DisplayName("Should treat delete avatar as idempotent when already null")
    void shouldDeleteAvatarWhenAlreadyNull() throws Exception {
        Cookie authCookie = loginUser("delete-null-avatar@example.com", "Delete Null Avatar User");

        mockMvc.perform(delete("/api/users/me/avatar").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar_url").value(nullValue()));
    }

    @Test
    @DisplayName("Should return 400 for invalid avatar content type")
    void shouldRejectInvalidAvatarType() throws Exception {
        Cookie authCookie = loginUser("invalid-avatar-type@example.com", "Invalid Avatar Type User");

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/avatar")
                        .file(new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes()))
                        .cookie(authCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.file").exists());
    }

    @Test
    @DisplayName("Should return 400 for oversized avatar file")
    void shouldRejectOversizedAvatar() throws Exception {
        Cookie authCookie = loginUser("oversized-avatar@example.com", "Oversized Avatar User");
        byte[] oversizedBytes = new byte[2 * 1024 * 1024 + 1];
        System.arraycopy(minimalPngBytes(), 0, oversizedBytes, 0, minimalPngBytes().length);

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/avatar")
                        .file(new MockMultipartFile("file", "avatar.png", "image/png", oversizedBytes))
                        .cookie(authCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.file").exists());
    }

    @Test
    @DisplayName("Should return 401 for unauthenticated avatar upload")
    void shouldRejectUnauthenticatedAvatarUpload() throws Exception {
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/avatar")
                        .file(validPngFile()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should return 401 for unauthenticated avatar delete")
    void shouldRejectUnauthenticatedAvatarDelete() throws Exception {
        mockMvc.perform(delete("/api/users/me/avatar"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should return avatar image without authentication")
    void shouldReturnAvatarWithoutAuth() throws Exception {
        String email = "public-avatar@example.com";
        Cookie authCookie = loginUser(email, "Public Avatar User");
        UUID userId = userRepository.findByEmail(email).orElseThrow().getId();
        byte[] pngBytes = minimalPngBytes();

        mockMvc.perform(multipart(HttpMethod.PUT, "/api/users/me/avatar")
                        .file(new MockMultipartFile("file", "avatar.png", "image/png", pngBytes))
                        .cookie(authCookie))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/{userId}/avatar", userId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG))
                .andExpect(header().string("Cache-Control", "max-age=3600, public"))
                .andExpect(content().bytes(pngBytes));
    }

    @Test
    @DisplayName("Should return 404 when user has no avatar")
    void shouldReturn404WhenNoAvatar() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(get("/api/users/{userId}/avatar", userId))
                .andExpect(status().isNotFound());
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

    private void assignPlatformRole(User user, String roleCode) {
        Role role = roleRepository.findByCode(roleCode).orElseThrow();
        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(user);
        assignment.setRole(role);
        userPlatformRoleRepository.save(assignment);
    }

    private static MockMultipartFile validPngFile() {
        return new MockMultipartFile("file", "avatar.png", "image/png", minimalPngBytes());
    }

    private static byte[] minimalPngBytes() {
        return new byte[] {
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
                0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
                0x08, 0x06, 0x00, 0x00, 0x00, (byte) 0x1F, (byte) 0x15, (byte) 0xC4,
                (byte) 0x89, 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
                0x54, 0x78, (byte) 0x9C, 0x63, 0x00, 0x01, 0x00, 0x00,
                0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, (byte) 0xB4, 0x00,
                0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, (byte) 0xAE,
                0x42, 0x60, (byte) 0x82
        };
    }

    private static byte[] minimalJpegBytes() {
        return new byte[] {
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46,
                0x49, 0x46, 0x00, 0x01, 0x01, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00,
                (byte) 0xFF, (byte) 0xDB, 0x00, 0x43, 0x00, 0x08, 0x06, 0x06, 0x07, 0x06,
                0x05, 0x08, 0x07, 0x07, 0x07, 0x09, 0x09, 0x08, 0x0A, 0x0C, 0x14, 0x0D,
                0x0C, 0x0B, 0x0B, 0x0C, 0x19, 0x12, 0x13, 0x0F, 0x14, 0x1D, 0x1A, 0x1F,
                0x1E, 0x1D, 0x1A, 0x1C, 0x1C, 0x20, 0x24, 0x2E, 0x27, 0x20, 0x22, 0x2C,
                0x23, 0x1C, 0x1C, 0x28, 0x37, 0x29, 0x2C, 0x30, 0x31, 0x34, 0x34, 0x34,
                0x1F, 0x27, 0x39, 0x3D, 0x38, 0x32, 0x3C, 0x2E, 0x33, 0x34, 0x32,
                (byte) 0xFF, (byte) 0xC0, 0x00, 0x0B, 0x08, 0x00, 0x01, 0x00, 0x01, 0x01,
                0x01, 0x11, 0x00,
                (byte) 0xFF, (byte) 0xC4, 0x00, 0x14, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00,
                0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x03,
                (byte) 0xFF, (byte) 0xC4, 0x00, 0x14, 0x10, 0x01, 0x00, 0x00, 0x00, 0x00,
                0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                (byte) 0xFF, (byte) 0xDA, 0x00, 0x08, 0x01, 0x01, 0x00, 0x00, 0x3F, 0x00,
                (byte) 0xD2, (byte) 0xCF, 0x20,
                (byte) 0xFF, (byte) 0xD9
        };
    }
}
