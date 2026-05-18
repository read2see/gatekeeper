package com.ga.gatekeeper.service;

import com.ga.gatekeeper.config.AvatarStorageProperties;
import com.ga.gatekeeper.dto.mapper.UserProfileMapper;
import com.ga.gatekeeper.dto.request.user.UpdateUserProfileRequest;
import com.ga.gatekeeper.dto.response.user.UserProfileResponse;
import com.ga.gatekeeper.exception.SelfReactivationForbiddenException;
import com.ga.gatekeeper.exception.UserNotFoundException;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.storage.AvatarStorage;
import com.ga.gatekeeper.storage.StoredAvatar;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

    @Mock
    private OrgAuthorizationService orgAuthorizationService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileMapper userProfileMapper;

    @Mock
    private AvatarStorage avatarStorage;

    @Mock
    private AvatarStorageProperties avatarStorageProperties;

    @Mock
    private MultipartFile multipartFile;

    private UserProfileService userProfileService;

    @BeforeEach
    void setUp() {
        userProfileService = new UserProfileService(
                orgAuthorizationService,
                userRepository,
                userProfileMapper,
                avatarStorage,
                avatarStorageProperties
        );
    }

    @Test
    @DisplayName("Should return current user profile")
    void shouldReturnCurrentUserProfile() {
        User user = activeUser();
        UserProfileResponse response = profileResponse(user);

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);
        when(userProfileMapper.toUserProfileResponse(user)).thenReturn(response);

        assertThat(userProfileService.getCurrentProfile()).isEqualTo(response);
    }

    @Test
    @DisplayName("Should update full name only")
    void shouldUpdateFullName() {
        User user = activeUser();
        user.setAvatarUrl("https://cdn.example.com/existing.png");
        UserProfileResponse response = profileResponse(user);
        UpdateUserProfileRequest request = new UpdateUserProfileRequest("New Name");

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);
        when(userRepository.save(user)).thenReturn(user);
        when(userProfileMapper.toUserProfileResponse(user)).thenReturn(response);

        userProfileService.updateCurrentProfile(request);

        assertThat(user.getFullName()).isEqualTo("New Name");
        assertThat(user.getAvatarUrl()).isEqualTo("https://cdn.example.com/existing.png");
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Should upload avatar and delete previous managed avatar")
    void shouldUploadAvatarAndDeletePreviousManagedAvatar() throws Exception {
        User user = activeUser();
        String managedUrl = "http://localhost:8080/api/users/" + user.getId() + "/avatar";
        user.setAvatarUrl(managedUrl);
        String newManagedUrl = "http://localhost:8080/api/users/" + user.getId() + "/avatar";
        byte[] pngBytes = minimalPngBytes();

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);
        when(avatarStorageProperties.getAllowedContentTypes()).thenReturn(List.of("image/png"));
        when(avatarStorageProperties.getMaxSizeBytes()).thenReturn(2L * 1024 * 1024);
        when(multipartFile.isEmpty()).thenReturn(false);
        when(multipartFile.getContentType()).thenReturn("image/png");
        when(multipartFile.getSize()).thenReturn((long) pngBytes.length);
        when(multipartFile.getBytes()).thenReturn(pngBytes);
        when(avatarStorage.isManagedUrl(managedUrl)).thenReturn(true);
        when(avatarStorage.resolveStorageKey(managedUrl)).thenReturn(Optional.of(user.getId() + ".png"));
        when(avatarStorage.store(user.getId(), pngBytes, "image/png"))
                .thenReturn(new StoredAvatar(user.getId() + ".png", newManagedUrl));
        when(userRepository.save(user)).thenReturn(user);
        when(userProfileMapper.toUserProfileResponse(user)).thenReturn(profileResponse(user));

        UserProfileResponse result = userProfileService.uploadAvatar(multipartFile);

        verify(avatarStorage).deleteByKey(user.getId() + ".png");
        assertThat(user.getAvatarUrl()).isEqualTo(newManagedUrl);
        assertThat(result.avatarUrl()).isEqualTo(newManagedUrl);
    }

    @Test
    @DisplayName("Should delete managed avatar and clear avatar URL")
    void shouldDeleteManagedAvatar() {
        User user = activeUser();
        String managedUrl = "http://localhost:8080/api/users/" + user.getId() + "/avatar";
        user.setAvatarUrl(managedUrl);

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);
        when(avatarStorage.isManagedUrl(managedUrl)).thenReturn(true);
        when(avatarStorage.resolveStorageKey(managedUrl)).thenReturn(Optional.of(user.getId() + ".png"));
        when(userRepository.save(user)).thenReturn(user);
        when(userProfileMapper.toUserProfileResponse(user)).thenReturn(profileResponse(user));

        userProfileService.deleteAvatar();

        verify(avatarStorage).deleteByKey(user.getId() + ".png");
        assertThat(user.getAvatarUrl()).isNull();
    }

    @Test
    @DisplayName("Should not delete external avatar URL on delete")
    void shouldNotDeleteExternalAvatarUrlOnDelete() {
        User user = activeUser();
        user.setAvatarUrl("https://cdn.example.com/external.png");

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);
        when(avatarStorage.isManagedUrl("https://cdn.example.com/external.png")).thenReturn(false);
        when(userRepository.save(user)).thenReturn(user);
        when(userProfileMapper.toUserProfileResponse(user)).thenReturn(profileResponse(user));

        userProfileService.deleteAvatar();

        verify(avatarStorage, never()).deleteByKey(any());
        assertThat(user.getAvatarUrl()).isNull();
    }

    @Test
    @DisplayName("Should return avatar resource by user id")
    void shouldReturnAvatarResourceByUserId() {
        UUID userId = UUID.randomUUID();
        Resource resource = new ByteArrayResource(new byte[] {1, 2, 3});

        when(avatarStorage.loadByUserId(userId)).thenReturn(Optional.of(resource));

        assertThat(userProfileService.getAvatarResource(userId)).contains(resource);
    }

    @Test
    @DisplayName("Should deactivate current user")
    void shouldDeactivateCurrentUser() {
        User user = activeUser();
        UserProfileResponse response = new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                null,
                true,
                false,
                user.getCreatedAt(),
                user.getUpdatedAt()
        );

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);
        when(userRepository.save(user)).thenReturn(user);
        when(userProfileMapper.toUserProfileResponse(user)).thenReturn(response);

        UserProfileResponse result = userProfileService.deactivateCurrentUser();

        assertThat(user.isActive()).isFalse();
        assertThat(result.active()).isFalse();
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Should reject deactivation for soft-deleted user")
    void shouldRejectDeactivationForDeletedUser() {
        User user = activeUser();
        user.setDeletedAt(LocalDateTime.now());

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);

        assertThatThrownBy(userProfileService::deactivateCurrentUser)
                .isInstanceOf(UserNotFoundException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject self-reactivation")
    void shouldRejectSelfReactivation() {
        assertThatThrownBy(() -> userProfileService.rejectSelfReactivation(true))
                .isInstanceOf(SelfReactivationForbiddenException.class)
                .hasMessage("Self-reactivation requires admin assistance");
    }

    @Test
    @DisplayName("Should allow deactivation request validation when active is false")
    void shouldAllowDeactivationRequest() {
        userProfileService.rejectSelfReactivation(false);
    }

    private static User activeUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setPassword("hashed");
        user.setFullName("Test User");
        user.setActive(true);
        user.setEmailVerified(true);
        user.setCreatedAt(LocalDateTime.now().minusDays(1));
        user.setUpdatedAt(LocalDateTime.now());
        return user;
    }

    private static UserProfileResponse profileResponse(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getAvatarUrl(),
                user.isEmailVerified(),
                user.isActive(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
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
}
