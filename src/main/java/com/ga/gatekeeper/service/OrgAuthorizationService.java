package com.ga.gatekeeper.service;

import com.ga.gatekeeper.exception.OrganizationAccessDeniedException;
import com.ga.gatekeeper.exception.OrganizationNotFoundException;
import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.GatekeeperUserDetails;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class OrgAuthorizationService {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final PermissionService permissionService;

    public OrgAuthorizationService(
            UserRepository userRepository,
            OrganizationRepository organizationRepository,
            MembershipRepository membershipRepository,
            PermissionService permissionService
    ) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.permissionService = permissionService;
    }

    public User requireCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        }

        String email = resolveAuthenticatedEmail(authentication);
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public void requireOrgPermission(UUID orgId, String permissionCode) {
        permissionService.requireOrgPermission(
                SecurityContextHolder.getContext().getAuthentication(),
                orgId,
                permissionCode
        );
    }

    public Membership requireOrgMembership(UUID orgId) {
        User user = requireCurrentUser();

        if (!organizationRepository.existsById(orgId)) {
            throw new OrganizationNotFoundException();
        }

        return membershipRepository.findByUserIdAndOrganizationIdAndStatus(
                        user.getId(),
                        orgId,
                        MembershipStatus.ACTIVE
                )
                .orElseThrow(OrganizationAccessDeniedException::new);
    }

    private static String resolveAuthenticatedEmail(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        if (principal instanceof GatekeeperUserDetails userDetails) {
            return userDetails.getUsername();
        }
        if (principal instanceof String email && !"anonymousUser".equals(email)) {
            return email;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
    }
}
