package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.MembershipMapper;
import com.ga.gatekeeper.dto.mapper.PageMetaFactory;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.organization.MembershipResponse;
import com.ga.gatekeeper.exception.DuplicateMembershipException;
import com.ga.gatekeeper.exception.InvalidOrganizationRoleException;
import com.ga.gatekeeper.exception.LastOrganizationOwnerException;
import com.ga.gatekeeper.exception.MembershipNotFoundException;
import com.ga.gatekeeper.exception.OrganizationNotFoundException;
import com.ga.gatekeeper.exception.SelfMembershipRemovalForbiddenException;
import com.ga.gatekeeper.exception.UserNotFoundException;
import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import com.ga.gatekeeper.specification.MembershipSpecification;
import com.ga.gatekeeper.util.PageableSortMapper;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class MembershipService {

    private static final Map<String, String> SORT_PROPERTY_ALIASES = Map.ofEntries(
            Map.entry("created", "joinedAt"),
            Map.entry("created_at", "joinedAt"),
            Map.entry("joined", "joinedAt"),
            Map.entry("joined_at", "joinedAt"),
            Map.entry("email", "user.email"),
            Map.entry("full_name", "user.fullName"),
            Map.entry("role", "role.code"),
            Map.entry("role_code", "role.code")
    );

    private final OrgAuthorizationService orgAuthorizationService;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RoleAssignmentValidator roleAssignmentValidator;
    private final MembershipRepository membershipRepository;
    private final MembershipMapper membershipMapper;

    public MembershipService(
            OrgAuthorizationService orgAuthorizationService,
            OrganizationRepository organizationRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            RoleAssignmentValidator roleAssignmentValidator,
            MembershipRepository membershipRepository,
            MembershipMapper membershipMapper
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.roleAssignmentValidator = roleAssignmentValidator;
        this.membershipRepository = membershipRepository;
        this.membershipMapper = membershipMapper;
    }

    public ListResponse<MembershipResponse> list(
            UUID organizationId,
            Pageable pageable,
            UUID id,
            MembershipStatus status,
            String roleCode,
            String email,
            String fullName,
            String search
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_VIEW);

        Specification<Membership> spec = MembershipSpecification.forOrganization(organizationId)
                .and(MembershipSpecification.withSearchCriteria(
                        id,
                        null,
                        status,
                        null,
                        roleCode,
                        email,
                        fullName,
                        null,
                        null
                ))
                .and(MembershipSpecification.withGeneralSearchForOrganizationMembers(search));

        Page<Membership> page = membershipRepository.findAll(spec, PageableSortMapper.map(pageable, SORT_PROPERTY_ALIASES));
        List<MembershipResponse> items = page.getContent().stream()
                .map(membershipMapper::toMembershipResponse)
                .toList();

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public Membership get(UUID organizationId, UUID membershipId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_VIEW);

        Membership membership = membershipRepository.findByIdAndOrganizationId(membershipId, organizationId)
                .orElseThrow(MembershipNotFoundException::new);

        if (membership.getStatus() == MembershipStatus.REMOVED) {
            throw new MembershipNotFoundException();
        }

        return membership;
    }

    @Transactional
    public Membership createFromInvite(User user, Organization organization, Role role) {
        return membershipRepository.findByUserIdAndOrganizationId(user.getId(), organization.getId())
                .map(existing -> reactivateOrReject(existing, role))
                .orElseGet(() -> createMembership(user, organization, role));
    }

    @Transactional
    public Membership add(UUID organizationId, UUID userId, String email, String roleCode) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_INVITE);

        User user = resolveUser(userId, email);
        Role role = resolveOrganizationRole(roleCode);
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(OrganizationNotFoundException::new);

        return membershipRepository.findByUserIdAndOrganizationId(user.getId(), organizationId)
                .map(existing -> reactivateOrReject(existing, role))
                .orElseGet(() -> createMembership(user, organization, role));
    }

    @Transactional
    public Membership remove(UUID organizationId, UUID membershipId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_REMOVE);

        User actor = orgAuthorizationService.requireCurrentUser();
        Membership membership = requireMutableMembership(organizationId, membershipId);

        if (membership.getUser().getId().equals(actor.getId())) {
            throw new SelfMembershipRemovalForbiddenException();
        }

        if (isOrganizationOwner(membership) && countActiveOwners(organizationId) == 1) {
            throw new LastOrganizationOwnerException();
        }

        membership.setStatus(MembershipStatus.REMOVED);
        return membershipRepository.save(membership);
    }

    @Transactional
    public Membership updateRole(UUID organizationId, UUID membershipId, String roleCode) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_ROLES_ASSIGN);

        Membership membership = requireMutableMembership(organizationId, membershipId);
        Role newRole = resolveOrganizationRole(roleCode);

        if (membership.getRole().getCode().equals(newRole.getCode())) {
            return membership;
        }

        if (isOrganizationOwner(membership) && countActiveOwners(organizationId) == 1) {
            throw new LastOrganizationOwnerException();
        }

        membership.setRole(newRole);
        return membershipRepository.save(membership);
    }

    private Membership reactivateOrReject(Membership existing, Role role) {
        if (existing.getStatus() != MembershipStatus.REMOVED) {
            throw new DuplicateMembershipException();
        }

        existing.setStatus(MembershipStatus.ACTIVE);
        existing.setRole(role);
        return membershipRepository.save(existing);
    }

    private Membership createMembership(User user, Organization organization, Role role) {
        Membership membership = new Membership();
        membership.setUser(user);
        membership.setOrganization(organization);
        membership.setRole(role);
        membership.setStatus(MembershipStatus.ACTIVE);
        return membershipRepository.save(membership);
    }

    private User resolveUser(UUID userId, String email) {
        User user = userId != null
                ? userRepository.findById(userId).orElseThrow(UserNotFoundException::new)
                : userRepository.findByEmail(normalizeEmail(email)).orElseThrow(UserNotFoundException::new);

        if (user.getDeletedAt() != null) {
            throw new UserNotFoundException();
        }

        return user;
    }

    private Role resolveOrganizationRole(String roleCode) {
        Role role = roleRepository.findByCode(roleCode)
                .orElseThrow(() -> new InvalidOrganizationRoleException("Unknown role code: " + roleCode));

        try {
            roleAssignmentValidator.validateOrganizationRole(role);
        } catch (IllegalArgumentException ex) {
            throw new InvalidOrganizationRoleException(ex.getMessage());
        }

        return role;
    }

    private Membership requireMutableMembership(UUID organizationId, UUID membershipId) {
        Membership membership = membershipRepository.findByIdAndOrganizationId(membershipId, organizationId)
                .orElseThrow(MembershipNotFoundException::new);

        if (membership.getStatus() == MembershipStatus.REMOVED) {
            throw new MembershipNotFoundException();
        }

        return membership;
    }

    private long countActiveOwners(UUID organizationId) {
        return membershipRepository.countByOrganizationIdAndRole_CodeAndStatus(
                organizationId,
                OrganizationRoleSeeder.ORG_OWNER_CODE,
                MembershipStatus.ACTIVE
        );
    }

    private static boolean isOrganizationOwner(Membership membership) {
        return OrganizationRoleSeeder.ORG_OWNER_CODE.equals(membership.getRole().getCode());
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
