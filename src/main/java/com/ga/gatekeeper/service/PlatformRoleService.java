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
import com.ga.gatekeeper.seed.PlatformRoleSeeder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class PlatformRoleService {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final UserPlatformRoleRepository userPlatformRoleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final RoleAssignmentValidator roleAssignmentValidator;
    private final PermissionService permissionService;
    private final PlatformRoleMapper platformRoleMapper;

    public PlatformRoleService(
            RoleRepository roleRepository,
            UserRepository userRepository,
            UserPlatformRoleRepository userPlatformRoleRepository,
            RolePermissionRepository rolePermissionRepository,
            RoleAssignmentValidator roleAssignmentValidator,
            PermissionService permissionService,
            PlatformRoleMapper platformRoleMapper
    ) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.userPlatformRoleRepository = userPlatformRoleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.roleAssignmentValidator = roleAssignmentValidator;
        this.permissionService = permissionService;
        this.platformRoleMapper = platformRoleMapper;
    }

    @Transactional(readOnly = true)
    public List<PlatformRoleResponse> listPlatformRoles() {
        return roleRepository.findByScopeTypeOrderByCodeAsc(ScopeType.PLATFORM).stream()
                .map(this::toPlatformRoleResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserPlatformRoleAssignmentResponse> listUserPlatformRoles(UUID userId, Authentication auth) {
        requireViewUserRolesPermission(auth);
        requireExistingUser(userId);
        return userPlatformRoleRepository.findByUserId(userId).stream()
                .map(platformRoleMapper::toUserPlatformRoleAssignmentResponse)
                .toList();
    }

    @Transactional
    public UserPlatformRoleAssignmentResponse assignPlatformRole(
            UUID userId,
            AssignPlatformRoleRequest request,
            UUID actorId
    ) {
        User user = requireExistingUser(userId);
        Role role = resolvePlatformRole(request);

        return userPlatformRoleRepository.findByUserIdAndRoleId(userId, role.getId())
                .map(platformRoleMapper::toUserPlatformRoleAssignmentResponse)
                .orElseGet(() -> createAssignment(user, role));
    }

    @Transactional
    public void removePlatformRole(UUID userId, UUID roleId, UUID actorId) {
        requireExistingUser(userId);

        UserPlatformRole assignment = userPlatformRoleRepository.findByUserIdAndRoleId(userId, roleId)
                .orElseThrow(PlatformRoleAssignmentNotFoundException::new);

        if (PlatformRoleSeeder.PLATFORM_ADMIN_CODE.equals(assignment.getRole().getCode())) {
            assertNotRemovingLastPlatformAdmin();
        }

        userPlatformRoleRepository.delete(assignment);
    }

    private UserPlatformRoleAssignmentResponse createAssignment(User user, Role role) {
        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(user);
        assignment.setRole(role);
        return platformRoleMapper.toUserPlatformRoleAssignmentResponse(
                userPlatformRoleRepository.save(assignment)
        );
    }

    private PlatformRoleResponse toPlatformRoleResponse(Role role) {
        Set<String> permissionCodes = rolePermissionRepository.findPermissionCodesByRoleId(role.getId());
        return new PlatformRoleResponse(
                role.getId(),
                role.getCode(),
                role.getName(),
                role.isSystemRole(),
                permissionCodes
        );
    }

    private User requireExistingUser(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
        if (user.getDeletedAt() != null) {
            throw new UserNotFoundException();
        }
        return user;
    }

    private Role resolvePlatformRole(AssignPlatformRoleRequest request) {
        Role role;
        if (request.roleCode() != null && !request.roleCode().isBlank()) {
            role = roleRepository.findByCode(request.roleCode())
                    .orElseThrow(() -> new InvalidPlatformRoleException("Unknown role code: " + request.roleCode()));
        } else {
            role = roleRepository.findById(request.roleId())
                    .orElseThrow(() -> new InvalidPlatformRoleException("Unknown role id: " + request.roleId()));
        }

        try {
            roleAssignmentValidator.validatePlatformRole(role);
        } catch (IllegalArgumentException ex) {
            throw new InvalidPlatformRoleException(ex.getMessage());
        }

        return role;
    }

    private void requireViewUserRolesPermission(Authentication auth) {
        if (permissionService.hasPlatformPermission(auth, PermissionCodes.PLATFORM_ROLES_VIEW)
                || permissionService.hasPlatformPermission(auth, PermissionCodes.PLATFORM_USERS_VIEW)) {
            return;
        }
        throw new AccessDeniedException("Access is denied");
    }

    private void assertNotRemovingLastPlatformAdmin() {
        long activeAdminCount = userPlatformRoleRepository.countByRoleCode(PlatformRoleSeeder.PLATFORM_ADMIN_CODE);
        if (activeAdminCount <= 1) {
            throw new LastPlatformAdminException();
        }
    }
}
