package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.UserProfileMapper;
import com.ga.gatekeeper.dto.request.user.UpdateUserProfileRequest;
import com.ga.gatekeeper.dto.response.user.UserProfileResponse;
import com.ga.gatekeeper.exception.SelfReactivationForbiddenException;
import com.ga.gatekeeper.exception.UserNotFoundException;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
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

    private UserProfileService userProfileService;

    @BeforeEach
    void setUp() {
        userProfileService = new UserProfileService(
                orgAuthorizationService,
                userRepository,
                userProfileMapper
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
    @DisplayName("Should update full name and avatar URL")
    void shouldUpdateProfileFields() {
        User user = activeUser();
        UserProfileResponse response = profileResponse(user);
        UpdateUserProfileRequest request = new UpdateUserProfileRequest(
                "New Name",
                "https://cdn.example.com/avatar.png"
        );

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);
        when(userRepository.save(user)).thenReturn(user);
        when(userProfileMapper.toUserProfileResponse(user)).thenReturn(response);

        userProfileService.updateCurrentProfile(request);

        assertThat(user.getFullName()).isEqualTo("New Name");
        assertThat(user.getAvatarUrl()).isEqualTo("https://cdn.example.com/avatar.png");
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Should clear avatar URL when blank string is provided")
    void shouldClearAvatarUrlWhenBlank() {
        User user = activeUser();
        user.setAvatarUrl("https://cdn.example.com/old.png");
        UserProfileResponse response = profileResponse(user);

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);
        when(userRepository.save(user)).thenReturn(user);
        when(userProfileMapper.toUserProfileResponse(user)).thenReturn(response);

        userProfileService.updateCurrentProfile(new UpdateUserProfileRequest(null, ""));

        assertThat(user.getAvatarUrl()).isNull();
    }

    @Test
    @DisplayName("Should leave avatar URL unchanged when not provided")
    void shouldLeaveAvatarUrlUnchangedWhenNotProvided() {
        User user = activeUser();
        user.setAvatarUrl("https://cdn.example.com/existing.png");

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);
        when(userRepository.save(user)).thenReturn(user);
        when(userProfileMapper.toUserProfileResponse(user)).thenReturn(profileResponse(user));

        userProfileService.updateCurrentProfile(new UpdateUserProfileRequest("Renamed User", null));

        assertThat(user.getAvatarUrl()).isEqualTo("https://cdn.example.com/existing.png");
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
}
