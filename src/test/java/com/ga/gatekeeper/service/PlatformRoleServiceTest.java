package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.PlatformRoleMapper;
import com.ga.gatekeeper.dto.request.admin.AssignPlatformRoleRequest;
import com.ga.gatekeeper.dto.response.admin.PlatformRoleResponse;
import com.ga.gatekeeper.dto.response.admin.UserPlatformRoleAssignmentResponse;
import com.ga.gatekeeper.exception.InvalidPlatformRoleException;
import com.ga.gatekeeper.exception.LastPlatformAdminException;
import com.ga.gatekeeper.exception.PlatformRoleAssignmentNotFoundException;
import com.ga.gatekeeper.exception.UserNotFoundException;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.RolePermissionRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import com.ga.gatekeeper.seed.PlatformRoleSeeder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlatformRoleServiceTest {

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserPlatformRoleRepository userPlatformRoleRepository;

    @Mock
    private RolePermissionRepository rolePermissionRepository;

    @Mock
    private RoleAssignmentValidator roleAssignmentValidator;

    @Mock
    private PermissionService permissionService;

    @Mock
    private PlatformRoleMapper platformRoleMapper;

    @Mock
    private Authentication authentication;

    private PlatformRoleService platformRoleService;

    private UUID userId;
    private UUID actorId;
    private User user;

    @BeforeEach
    void setUp() {
        platformRoleService = new PlatformRoleService(
                roleRepository,
                userRepository,
                userPlatformRoleRepository,
                rolePermissionRepository,
                roleAssignmentValidator,
                permissionService,
                platformRoleMapper
        );
        userId = UUID.randomUUID();
        actorId = UUID.randomUUID();
        user = activeUser(userId);
    }

    @Test
    @DisplayName("Should list platform roles with permission codes")
    void shouldListPlatformRoles() {
        Role platformAdmin = platformRole(PlatformRoleSeeder.PLATFORM_ADMIN_CODE);
        Role platformStaff = platformRole(PlatformRoleSeeder.PLATFORM_STAFF_CODE);
        PlatformRoleResponse adminResponse = new PlatformRoleResponse(
                platformAdmin.getId(),
                platformAdmin.getCode(),
                platformAdmin.getName(),
                true,
                Set.of(PermissionCodes.PLATFORM_ROLES_VIEW)
        );
        PlatformRoleResponse staffResponse = new PlatformRoleResponse(
                platformStaff.getId(),
                platformStaff.getCode(),
                platformStaff.getName(),
                true,
                Set.of(PermissionCodes.PLATFORM_USERS_VIEW)
        );

        when(roleRepository.findByScopeTypeOrderByCodeAsc(ScopeType.PLATFORM))
                .thenReturn(List.of(platformAdmin, platformStaff));
        when(rolePermissionRepository.findPermissionCodesByRoleId(platformAdmin.getId()))
                .thenReturn(Set.of(PermissionCodes.PLATFORM_ROLES_VIEW));
        when(rolePermissionRepository.findPermissionCodesByRoleId(platformStaff.getId()))
                .thenReturn(Set.of(PermissionCodes.PLATFORM_USERS_VIEW));

        List<PlatformRoleResponse> responses = platformRoleService.listPlatformRoles();

        assertThat(responses).containsExactly(adminResponse, staffResponse);
    }

    @Test
    @DisplayName("Should list user platform roles when caller has platform users view permission")
    void shouldListUserPlatformRolesWithUsersViewPermission() {
        Role staffRole = platformRole(PlatformRoleSeeder.PLATFORM_STAFF_CODE);
        UserPlatformRole assignment = assignment(user, staffRole);
        UserPlatformRoleAssignmentResponse response = assignmentResponse(assignment);

        when(permissionService.hasPlatformPermission(authentication, PermissionCodes.PLATFORM_ROLES_VIEW))
                .thenReturn(false);
        when(permissionService.hasPlatformPermission(authentication, PermissionCodes.PLATFORM_USERS_VIEW))
                .thenReturn(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userPlatformRoleRepository.findByUserId(userId)).thenReturn(List.of(assignment));
        when(platformRoleMapper.toUserPlatformRoleAssignmentResponse(assignment)).thenReturn(response);

        assertThat(platformRoleService.listUserPlatformRoles(userId, authentication)).containsExactly(response);
    }

    @Test
    @DisplayName("Should reject listing user platform roles without required permissions")
    void shouldRejectListingUserPlatformRolesWithoutPermission() {
        when(permissionService.hasPlatformPermission(authentication, PermissionCodes.PLATFORM_ROLES_VIEW))
                .thenReturn(false);
        when(permissionService.hasPlatformPermission(authentication, PermissionCodes.PLATFORM_USERS_VIEW))
                .thenReturn(false);

        assertThatThrownBy(() -> platformRoleService.listUserPlatformRoles(userId, authentication))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Should assign platform role when assignment does not exist")
    void shouldAssignPlatformRole() {
        Role staffRole = platformRole(PlatformRoleSeeder.PLATFORM_STAFF_CODE);
        UserPlatformRole savedAssignment = assignment(user, staffRole);
        UserPlatformRoleAssignmentResponse response = assignmentResponse(savedAssignment);
        AssignPlatformRoleRequest request = new AssignPlatformRoleRequest(PlatformRoleSeeder.PLATFORM_STAFF_CODE, null);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_STAFF_CODE)).thenReturn(Optional.of(staffRole));
        when(userPlatformRoleRepository.findByUserIdAndRoleId(userId, staffRole.getId())).thenReturn(Optional.empty());
        when(userPlatformRoleRepository.save(any(UserPlatformRole.class))).thenReturn(savedAssignment);
        when(platformRoleMapper.toUserPlatformRoleAssignmentResponse(savedAssignment)).thenReturn(response);

        assertThat(platformRoleService.assignPlatformRole(userId, request, actorId)).isEqualTo(response);
        verify(roleAssignmentValidator).validatePlatformRole(staffRole);
    }

    @Test
    @DisplayName("Should return existing assignment when platform role is already assigned")
    void shouldReturnExistingAssignmentWhenAlreadyAssigned() {
        Role staffRole = platformRole(PlatformRoleSeeder.PLATFORM_STAFF_CODE);
        UserPlatformRole existingAssignment = assignment(user, staffRole);
        UserPlatformRoleAssignmentResponse response = assignmentResponse(existingAssignment);
        AssignPlatformRoleRequest request = new AssignPlatformRoleRequest(PlatformRoleSeeder.PLATFORM_STAFF_CODE, null);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_STAFF_CODE)).thenReturn(Optional.of(staffRole));
        when(userPlatformRoleRepository.findByUserIdAndRoleId(userId, staffRole.getId()))
                .thenReturn(Optional.of(existingAssignment));
        when(platformRoleMapper.toUserPlatformRoleAssignmentResponse(existingAssignment)).thenReturn(response);

        assertThat(platformRoleService.assignPlatformRole(userId, request, actorId)).isEqualTo(response);
        verify(userPlatformRoleRepository, never()).save(any(UserPlatformRole.class));
    }

    @Test
    @DisplayName("Should reject assigning organization role as platform role")
    void shouldRejectAssigningOrganizationRole() {
        Role orgOwnerRole = organizationRole(OrganizationRoleSeeder.ORG_OWNER_CODE);
        AssignPlatformRoleRequest request = new AssignPlatformRoleRequest(OrganizationRoleSeeder.ORG_OWNER_CODE, null);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(roleRepository.findByCode(OrganizationRoleSeeder.ORG_OWNER_CODE)).thenReturn(Optional.of(orgOwnerRole));
        doThrow(new IllegalArgumentException("Role must be a platform role"))
                .when(roleAssignmentValidator).validatePlatformRole(orgOwnerRole);

        assertThatThrownBy(() -> platformRoleService.assignPlatformRole(userId, request, actorId))
                .isInstanceOf(InvalidPlatformRoleException.class)
                .hasMessage("Role must be a platform role");
    }

    @Test
    @DisplayName("Should reject assigning roles to soft-deleted users")
    void shouldRejectAssigningRoleToDeletedUser() {
        user.setDeletedAt(LocalDateTime.now());
        AssignPlatformRoleRequest request = new AssignPlatformRoleRequest(PlatformRoleSeeder.PLATFORM_STAFF_CODE, null);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> platformRoleService.assignPlatformRole(userId, request, actorId))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    @DisplayName("Should remove platform role assignment")
    void shouldRemovePlatformRole() {
        Role staffRole = platformRole(PlatformRoleSeeder.PLATFORM_STAFF_CODE);
        UserPlatformRole assignment = assignment(user, staffRole);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userPlatformRoleRepository.findByUserIdAndRoleId(userId, staffRole.getId()))
                .thenReturn(Optional.of(assignment));

        platformRoleService.removePlatformRole(userId, staffRole.getId(), actorId);

        verify(userPlatformRoleRepository).delete(assignment);
    }

    @Test
    @DisplayName("Should reject removing the last platform administrator")
    void shouldRejectRemovingLastPlatformAdmin() {
        Role adminRole = platformRole(PlatformRoleSeeder.PLATFORM_ADMIN_CODE);
        UserPlatformRole assignment = assignment(user, adminRole);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userPlatformRoleRepository.findByUserIdAndRoleId(userId, adminRole.getId()))
                .thenReturn(Optional.of(assignment));
        when(userPlatformRoleRepository.countByRoleCode(PlatformRoleSeeder.PLATFORM_ADMIN_CODE)).thenReturn(1L);

        assertThatThrownBy(() -> platformRoleService.removePlatformRole(userId, adminRole.getId(), actorId))
                .isInstanceOf(LastPlatformAdminException.class);
        verify(userPlatformRoleRepository, never()).delete(any(UserPlatformRole.class));
    }

    @Test
    @DisplayName("Should reject removing missing platform role assignment")
    void shouldRejectRemovingMissingAssignment() {
        UUID roleId = UUID.randomUUID();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userPlatformRoleRepository.findByUserIdAndRoleId(userId, roleId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> platformRoleService.removePlatformRole(userId, roleId, actorId))
                .isInstanceOf(PlatformRoleAssignmentNotFoundException.class);
    }

    private User activeUser(UUID id) {
        User activeUser = new User();
        activeUser.setId(id);
        activeUser.setEmail("user@example.com");
        activeUser.setFullName("Test User");
        activeUser.setActive(true);
        activeUser.setEmailVerified(true);
        return activeUser;
    }

    private Role platformRole(String code) {
        Role role = new Role();
        role.setId(UUID.randomUUID());
        role.setCode(code);
        role.setName(code);
        role.setScopeType(ScopeType.PLATFORM);
        role.setSystemRole(true);
        return role;
    }

    private Role organizationRole(String code) {
        Role role = new Role();
        role.setId(UUID.randomUUID());
        role.setCode(code);
        role.setName(code);
        role.setScopeType(ScopeType.ORGANIZATION);
        role.setSystemRole(true);
        return role;
    }

    private UserPlatformRole assignment(User assignmentUser, Role role) {
        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setId(UUID.randomUUID());
        assignment.setUser(assignmentUser);
        assignment.setRole(role);
        assignment.setAssignedAt(LocalDateTime.now());
        return assignment;
    }

    private UserPlatformRoleAssignmentResponse assignmentResponse(UserPlatformRole assignment) {
        return new UserPlatformRoleAssignmentResponse(
                assignment.getId(),
                assignment.getRole().getId(),
                assignment.getRole().getCode(),
                assignment.getRole().getName(),
                assignment.getAssignedAt()
        );
    }
}
