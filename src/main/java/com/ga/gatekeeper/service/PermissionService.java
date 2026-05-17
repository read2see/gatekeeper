package com.ga.gatekeeper.service;

import com.ga.gatekeeper.exception.OrganizationAccessDeniedException;
import com.ga.gatekeeper.exception.OrganizationNotFoundException;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.OrganizationStatus;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RolePermissionRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.GatekeeperUserDetails;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class PermissionService {

    private static final String PLATFORM_PREFIX = "platform.";
    private static final String ORG_PREFIX = "org.";

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final RolePermissionRepository rolePermissionRepository;

    public PermissionService(
            UserRepository userRepository,
            OrganizationRepository organizationRepository,
            RolePermissionRepository rolePermissionRepository
    ) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.rolePermissionRepository = rolePermissionRepository;
    }

    public boolean hasPlatformPermission(Authentication auth, String code) {
        validatePlatformPermissionCode(code);
        User user = resolveActiveUser(auth);
        if (user == null) {
            return false;
        }
        return rolePermissionRepository.existsByUserIdAndPermissionCode(user.getId(), code);
    }

    public boolean hasOrgPermission(Authentication auth, UUID orgId, String code) {
        validateOrgPermissionCode(code);
        User user = resolveActiveUser(auth);
        if (user == null) {
            return false;
        }

        Organization organization = organizationRepository.findById(orgId).orElse(null);
        if (organization == null || organization.getStatus() != OrganizationStatus.ACTIVE) {
            return false;
        }

        return rolePermissionRepository.existsByUserIdAndOrganizationIdAndPermissionCode(
                user.getId(),
                orgId,
                code
        );
    }

    public void requirePlatformPermission(Authentication auth, String code) {
        validatePlatformPermissionCode(code);
        if (!hasPlatformPermission(auth, code)) {
            throw new AccessDeniedException("Access is denied");
        }
    }

    public void requireOrgPermission(Authentication auth, UUID orgId, String code) {
        validateOrgPermissionCode(code);
        User user = requireActiveUser(auth);

        Organization organization = organizationRepository.findById(orgId)
                .orElseThrow(OrganizationNotFoundException::new);
        if (organization.getStatus() != OrganizationStatus.ACTIVE) {
            throw new OrganizationAccessDeniedException();
        }

        if (!rolePermissionRepository.existsByUserIdAndOrganizationIdAndPermissionCode(
                user.getId(),
                orgId,
                code
        )) {
            throw new OrganizationAccessDeniedException();
        }
    }

    private User resolveActiveUser(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }

        String email = resolveAuthenticatedEmail(auth);
        if (email == null) {
            return null;
        }

        return userRepository.findByEmail(email)
                .filter(User::isActive)
                .filter(user -> user.getDeletedAt() == null)
                .orElse(null);
    }

    private User requireActiveUser(Authentication auth) {
        User user = resolveActiveUser(auth);
        if (user != null) {
            return user;
        }
        throw new AccessDeniedException("Access is denied");
    }

    private static void validatePlatformPermissionCode(String code) {
        if (code == null || !code.startsWith(PLATFORM_PREFIX)) {
            throw new IllegalArgumentException("Platform permission code must start with '" + PLATFORM_PREFIX + "'");
        }
    }

    private static void validateOrgPermissionCode(String code) {
        if (code == null || !code.startsWith(ORG_PREFIX)) {
            throw new IllegalArgumentException("Organization permission code must start with '" + ORG_PREFIX + "'");
        }
    }

    private static String resolveAuthenticatedEmail(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        if (principal instanceof GatekeeperUserDetails userDetails) {
            return userDetails.getUsername();
        }
        if (principal instanceof String email && !"anonymousUser".equals(email)) {
            return email;
        }
        return null;
    }
}
