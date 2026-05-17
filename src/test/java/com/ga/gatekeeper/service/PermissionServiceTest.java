package com.ga.gatekeeper.service;

import com.ga.gatekeeper.exception.OrganizationAccessDeniedException;
import com.ga.gatekeeper.exception.OrganizationNotFoundException;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.OrganizationStatus;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RolePermissionRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.GatekeeperUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private RolePermissionRepository rolePermissionRepository;

    private PermissionService permissionService;

    private User activeUser;
    private UUID userId;
    private UUID organizationId;
    private Authentication authentication;

    @BeforeEach
    void setUp() {
        permissionService = new PermissionService(
                userRepository,
                organizationRepository,
                rolePermissionRepository
        );

        userId = UUID.randomUUID();
        organizationId = UUID.randomUUID();

        activeUser = new User();
        activeUser.setId(userId);
        activeUser.setEmail("user@example.com");
        activeUser.setActive(true);

        authentication = new UsernamePasswordAuthenticationToken(
                new GatekeeperUserDetails(activeUser, List.of()),
                null,
                List.of()
        );
    }

    @Test
    @DisplayName("hasPlatformPermission returns true when user has permission")
    void hasPlatformPermissionAllowsWhenGranted() {
        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));
        when(rolePermissionRepository.existsByUserIdAndPermissionCode(
                userId,
                PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW
        )).thenReturn(true);

        assertThat(permissionService.hasPlatformPermission(
                authentication,
                PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW
        )).isTrue();
    }

    @Test
    @DisplayName("hasPlatformPermission returns false when user lacks permission")
    void hasPlatformPermissionDeniesWhenNotGranted() {
        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));
        when(rolePermissionRepository.existsByUserIdAndPermissionCode(
                userId,
                PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW
        )).thenReturn(false);

        assertThat(permissionService.hasPlatformPermission(
                authentication,
                PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW
        )).isFalse();
    }

    @Test
    @DisplayName("hasPlatformPermission returns false for inactive user")
    void hasPlatformPermissionDeniesInactiveUser() {
        activeUser.setActive(false);
        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));

        assertThat(permissionService.hasPlatformPermission(
                authentication,
                PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW
        )).isFalse();
    }

    @Test
    @DisplayName("hasPlatformPermission returns false for soft-deleted user")
    void hasPlatformPermissionDeniesSoftDeletedUser() {
        activeUser.setDeletedAt(LocalDateTime.now());
        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));

        assertThat(permissionService.hasPlatformPermission(
                authentication,
                PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW
        )).isFalse();
    }

    @Test
    @DisplayName("hasOrgPermission returns false for soft-deleted user")
    void hasOrgPermissionDeniesSoftDeletedUser() {
        activeUser.setDeletedAt(LocalDateTime.now());

        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));

        assertThat(permissionService.hasOrgPermission(
                authentication,
                organizationId,
                PermissionCodes.ORG_SETTINGS_VIEW
        )).isFalse();
    }

    @Test
    @DisplayName("hasPlatformPermission rejects org-scoped permission codes")
    void hasPlatformPermissionRejectsWrongScopePrefix() {
        assertThatThrownBy(() -> permissionService.hasPlatformPermission(
                authentication,
                PermissionCodes.ORG_SETTINGS_VIEW
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("requirePlatformPermission throws when denied")
    void requirePlatformPermissionThrowsWhenDenied() {
        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));
        when(rolePermissionRepository.existsByUserIdAndPermissionCode(
                userId,
                PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW
        )).thenReturn(false);

        assertThatThrownBy(() -> permissionService.requirePlatformPermission(
                authentication,
                PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW
        )).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("hasOrgPermission returns true when user has permission")
    void hasOrgPermissionAllowsWhenGranted() {
        Organization organization = activeOrganization();

        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(rolePermissionRepository.existsByUserIdAndOrganizationIdAndPermissionCode(
                userId,
                organizationId,
                PermissionCodes.ORG_SETTINGS_VIEW
        )).thenReturn(true);

        assertThat(permissionService.hasOrgPermission(
                authentication,
                organizationId,
                PermissionCodes.ORG_SETTINGS_VIEW
        )).isTrue();
    }

    @Test
    @DisplayName("hasOrgPermission returns false for non-member")
    void hasOrgPermissionDeniesNonMember() {
        Organization organization = activeOrganization();

        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(rolePermissionRepository.existsByUserIdAndOrganizationIdAndPermissionCode(
                userId,
                organizationId,
                PermissionCodes.ORG_SETTINGS_VIEW
        )).thenReturn(false);

        assertThat(permissionService.hasOrgPermission(
                authentication,
                organizationId,
                PermissionCodes.ORG_SETTINGS_VIEW
        )).isFalse();
    }

    @Test
    @DisplayName("hasOrgPermission returns false when organization does not exist")
    void hasOrgPermissionDeniesWhenOrganizationMissing() {
        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.empty());

        assertThat(permissionService.hasOrgPermission(
                authentication,
                organizationId,
                PermissionCodes.ORG_SETTINGS_VIEW
        )).isFalse();
    }

    @Test
    @DisplayName("hasOrgPermission rejects platform-scoped permission codes")
    void hasOrgPermissionRejectsWrongScopePrefix() {
        assertThatThrownBy(() -> permissionService.hasOrgPermission(
                authentication,
                organizationId,
                PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("requireOrgPermission throws OrganizationNotFoundException when organization missing")
    void requireOrgPermissionThrowsNotFoundWhenOrganizationMissing() {
        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> permissionService.requireOrgPermission(
                authentication,
                organizationId,
                PermissionCodes.ORG_SETTINGS_VIEW
        )).isInstanceOf(OrganizationNotFoundException.class);
    }

    @Test
    @DisplayName("requireOrgPermission throws OrganizationAccessDeniedException when denied")
    void requireOrgPermissionThrowsWhenDenied() {
        Organization organization = activeOrganization();

        when(userRepository.findByEmail(activeUser.getEmail())).thenReturn(Optional.of(activeUser));
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(rolePermissionRepository.existsByUserIdAndOrganizationIdAndPermissionCode(
                userId,
                organizationId,
                PermissionCodes.ORG_SETTINGS_VIEW
        )).thenReturn(false);

        assertThatThrownBy(() -> permissionService.requireOrgPermission(
                authentication,
                organizationId,
                PermissionCodes.ORG_SETTINGS_VIEW
        )).isInstanceOf(OrganizationAccessDeniedException.class);
    }

    private Organization activeOrganization() {
        Organization organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Acme");
        organization.setSlug("acme");
        organization.setStatus(OrganizationStatus.ACTIVE);
        return organization;
    }
}
