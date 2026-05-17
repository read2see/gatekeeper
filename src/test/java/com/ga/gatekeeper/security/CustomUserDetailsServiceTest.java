package com.ga.gatekeeper.security;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserPlatformRoleRepository userPlatformRoleRepository;

    private CustomUserDetailsService customUserDetailsService;

    @BeforeEach
    void setUp() {
        customUserDetailsService = new CustomUserDetailsService(userRepository, userPlatformRoleRepository);
    }

    @Test
    @DisplayName("Should map PLATFORM_ADMIN assignment to ROLE_PLATFORM_ADMIN authority")
    void shouldLoadUserWithPlatformAdminAuthority() {
        User user = buildUser("admin@example.com");
        UserPlatformRole assignment = buildAssignment(user, "PLATFORM_ADMIN");
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(user));
        when(userPlatformRoleRepository.findByUserId(user.getId())).thenReturn(List.of(assignment));

        UserDetails userDetails = customUserDetailsService.loadUserByUsername("admin@example.com");

        assertThat(userDetails).isInstanceOf(GatekeeperUserDetails.class);
        assertThat(userDetails.getUsername()).isEqualTo("admin@example.com");
        assertThat(userDetails.getPassword()).isEqualTo("hashed-password");
        assertThat(userDetails.isEnabled()).isTrue();
        assertThat(userDetails.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_PLATFORM_ADMIN");
    }

    @Test
    @DisplayName("Should load user with empty authorities when no platform roles are assigned")
    void shouldLoadUserWithEmptyAuthoritiesWhenNoAssignments() {
        User user = buildUser("user@example.com");
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(userPlatformRoleRepository.findByUserId(user.getId())).thenReturn(List.of());

        UserDetails userDetails = customUserDetailsService.loadUserByUsername("user@example.com");

        assertThat(userDetails.getAuthorities()).isEmpty();
    }

    @Test
    @DisplayName("Should throw when user email is unknown")
    void shouldThrowWhenUserNotFound() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> customUserDetailsService.loadUserByUsername("missing@example.com"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("User not found: missing@example.com");
    }

    @Test
    @DisplayName("Should throw when user is soft-deleted")
    void shouldThrowWhenUserIsSoftDeleted() {
        User user = buildUser("deleted@example.com");
        user.setDeletedAt(LocalDateTime.now());
        when(userRepository.findByEmail("deleted@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> customUserDetailsService.loadUserByUsername("deleted@example.com"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("User not found: deleted@example.com");
    }

    @Test
    @DisplayName("Should report disabled when user is soft-deleted")
    void shouldReportDisabledWhenUserIsSoftDeleted() {
        User user = buildUser("deleted@example.com");
        user.setDeletedAt(LocalDateTime.now());

        GatekeeperUserDetails userDetails = new GatekeeperUserDetails(user, List.of());

        assertThat(userDetails.isEnabled()).isFalse();
    }

    private User buildUser(String email) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setPassword("hashed-password");
        user.setFullName("Test User");
        user.setEmailVerified(false);
        user.setActive(true);
        return user;
    }

    private UserPlatformRole buildAssignment(User user, String roleCode) {
        Role role = new Role();
        role.setCode(roleCode);
        role.setName("Platform Administrator");
        role.setScopeType(ScopeType.PLATFORM);
        role.setSystemRole(true);

        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(user);
        assignment.setRole(role);
        return assignment;
    }
}