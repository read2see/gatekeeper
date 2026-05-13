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

    private static final String ORG_OWNER_ROLE = "ORG_OWNER";
    private static final String ORG_DEVELOPER_ROLE = "ORG_DEVELOPER";

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;

    public OrgAuthorizationService(
            UserRepository userRepository,
            OrganizationRepository organizationRepository,
            MembershipRepository membershipRepository
    ) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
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

    public Membership requireActiveMember(UUID orgId) {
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

    public Membership requireOrgOwner(UUID orgId) {
        Membership membership = requireActiveMember(orgId);
        if (!isOwnerRole(membership.getRole().getCode())) {
            throw new OrganizationAccessDeniedException();
        }
        return membership;
    }

    public Membership requireOrgDeveloperOrOwner(UUID orgId) {
        Membership membership = requireActiveMember(orgId);
        if (!isDeveloperOrOwnerRole(membership.getRole().getCode())) {
            throw new OrganizationAccessDeniedException();
        }
        return membership;
    }

    public boolean isOwnerRole(String roleCode) {
        return ORG_OWNER_ROLE.equals(roleCode);
    }

    public boolean isDeveloperOrOwnerRole(String roleCode) {
        return isOwnerRole(roleCode) || ORG_DEVELOPER_ROLE.equals(roleCode);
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
