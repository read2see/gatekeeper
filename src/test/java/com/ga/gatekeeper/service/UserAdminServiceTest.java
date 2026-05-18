package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.UserAdminMapper;
import com.ga.gatekeeper.dto.response.admin.UserAdminDetailResponse;
import com.ga.gatekeeper.dto.response.admin.UserAdminResponse;
import com.ga.gatekeeper.exception.SelfSuspensionForbiddenException;
import com.ga.gatekeeper.exception.UserNotFoundException;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.seed.PlatformRoleSeeder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class UserAdminServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserPlatformRoleRepository userPlatformRoleRepository;

    @Mock
    private UserAdminMapper userAdminMapper;

    private UserAdminService userAdminService;

    private UUID userId;
    private UUID actorId;
    private User user;

    @BeforeEach
    void setUp() {
        userAdminService = new UserAdminService(userRepository, userPlatformRoleRepository, userAdminMapper);
        userId = UUID.randomUUID();
        actorId = UUID.randomUUID();
        user = activeUser(userId);
    }

    @Test
    @DisplayName("Should return user detail with sorted platform role codes")
    void shouldReturnUserDetailForAdmin() {
        Role platformAdminRole = platformRole(PlatformRoleSeeder.PLATFORM_ADMIN_CODE);
        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setRole(platformAdminRole);

        UserAdminDetailResponse response = new UserAdminDetailResponse(
                userId,
                "a***@example.com",
                "Admin Target",
                true,
                true,
                null,
                user.getCreatedAt(),
                user.getUpdatedAt(),
                List.of(PlatformRoleSeeder.PLATFORM_ADMIN_CODE)
        );

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userPlatformRoleRepository.findByUserId(userId)).thenReturn(List.of(assignment));
        when(userAdminMapper.toUserAdminDetailResponse(user, List.of(PlatformRoleSeeder.PLATFORM_ADMIN_CODE)))
                .thenReturn(response);

        assertThat(userAdminService.getForAdmin(userId)).isEqualTo(response);
    }

    @Test
    @DisplayName("Should throw when user detail requested for missing user")
    void shouldThrowWhenUserNotFoundForDetail() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userAdminService.getForAdmin(userId))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    @DisplayName("Should suspend user via updateStatus")
    void shouldSuspendUserViaUpdateStatus() {
        UserAdminResponse response = adminResponse(user, false);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenAnswer(invocation -> invocation.getArgument(0));
        when(userAdminMapper.toUserAdminResponse(user)).thenReturn(response);

        UserAdminResponse result = userAdminService.updateStatus(userId, false, actorId);

        assertThat(user.isActive()).isFalse();
        assertThat(result.active()).isFalse();
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Should reactivate user via updateStatus")
    void shouldReactivateUserViaUpdateStatus() {
        user.setActive(false);
        UserAdminResponse response = adminResponse(user, true);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenAnswer(invocation -> invocation.getArgument(0));
        when(userAdminMapper.toUserAdminResponse(user)).thenReturn(response);

        UserAdminResponse result = userAdminService.updateStatus(userId, true, actorId);

        assertThat(user.isActive()).isTrue();
        assertThat(result.active()).isTrue();
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Should be idempotent when user already has target status")
    void shouldBeIdempotentWhenUserAlreadyHasTargetStatus() {
        UserAdminResponse response = adminResponse(user, true);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userAdminMapper.toUserAdminResponse(user)).thenReturn(response);

        UserAdminResponse result = userAdminService.updateStatus(userId, true, actorId);

        assertThat(result.active()).isTrue();
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should reject self-suspension via updateStatus")
    void shouldRejectSelfSuspensionViaUpdateStatus() {
        assertThatThrownBy(() -> userAdminService.updateStatus(userId, false, userId))
                .isInstanceOf(SelfSuspensionForbiddenException.class);

        verify(userRepository, never()).findById(any(UUID.class));
        verify(userRepository, never()).save(any(User.class));
    }

    private static User activeUser(UUID id) {
        User user = new User();
        user.setId(id);
        user.setEmail("admin-target@example.com");
        user.setFullName("Admin Target");
        user.setActive(true);
        user.setEmailVerified(true);
        user.setCreatedAt(LocalDateTime.now().minusDays(1));
        user.setUpdatedAt(LocalDateTime.now());
        return user;
    }

    private static Role platformRole(String code) {
        Role role = new Role();
        role.setCode(code);
        role.setScopeType(ScopeType.PLATFORM);
        return role;
    }

    private static UserAdminResponse adminResponse(User user, boolean active) {
        return new UserAdminResponse(
                user.getId(),
                "a***@example.com",
                user.getFullName(),
                active,
                user.isEmailVerified(),
                user.getDeletedAt(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
