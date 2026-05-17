package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.OrganizationMapper;
import com.ga.gatekeeper.dto.mapper.PageMetaFactory;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.organization.OrganizationAdminResponse;
import com.ga.gatekeeper.dto.response.organization.OrganizationSummaryResponse;
import com.ga.gatekeeper.exception.DuplicateOrganizationSlugException;
import com.ga.gatekeeper.exception.OrganizationNotFoundException;
import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.OrganizationStatus;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import com.ga.gatekeeper.specification.MembershipSpecification;
import com.ga.gatekeeper.specification.OrganizationSpecification;
import com.ga.gatekeeper.util.SlugUtils;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class OrganizationService {

    private final OrgAuthorizationService orgAuthorizationService;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final RoleRepository roleRepository;
    private final RoleAssignmentValidator roleAssignmentValidator;
    private final OrganizationMapper organizationMapper;

    public OrganizationService(
            OrgAuthorizationService orgAuthorizationService,
            OrganizationRepository organizationRepository,
            MembershipRepository membershipRepository,
            RoleRepository roleRepository,
            RoleAssignmentValidator roleAssignmentValidator,
            OrganizationMapper organizationMapper
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.roleRepository = roleRepository;
        this.roleAssignmentValidator = roleAssignmentValidator;
        this.organizationMapper = organizationMapper;
    }

    @Transactional
    public OrganizationWithRole create(String name, String slug) {
        User user = orgAuthorizationService.requireCurrentUser();
        String resolvedSlug = resolveSlugForCreate(name, slug);

        Organization organization = new Organization();
        organization.setName(name);
        organization.setSlug(resolvedSlug);
        organization.setStatus(OrganizationStatus.ACTIVE);
        organization = organizationRepository.save(organization);

        Role ownerRole = requireOrgOwnerRole();

        Membership membership = new Membership();
        membership.setUser(user);
        membership.setOrganization(organization);
        membership.setRole(ownerRole);
        membership.setStatus(MembershipStatus.ACTIVE);
        membershipRepository.save(membership);

        return new OrganizationWithRole(organization, ownerRole.getCode());
    }

    public ListResponse<OrganizationSummaryResponse> listForCurrentUser(
            Pageable pageable,
            UUID id,
            String name,
            String slug,
            OrganizationStatus status,
            String roleCode,
            String search
    ) {
        User user = orgAuthorizationService.requireCurrentUser();

        Specification<Membership> spec = MembershipSpecification.forActiveUser(user.getId())
                .and(MembershipSpecification.withSearchCriteria(
                        null,
                        id,
                        null,
                        status,
                        roleCode,
                        null,
                        null,
                        name,
                        slug
                ))
                .and(MembershipSpecification.withGeneralSearchForUserOrganizations(search));

        Page<Membership> page = membershipRepository.findAll(spec, pageable);
        List<OrganizationSummaryResponse> items = page.getContent().stream()
                .map(membership -> organizationMapper.toOrganizationSummaryResponse(
                        new OrganizationWithRole(membership.getOrganization(), membership.getRole().getCode())
                ))
                .toList();

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public ListResponse<OrganizationAdminResponse> listAllForAdmin(
            Pageable pageable,
            UUID id,
            String name,
            String slug,
            OrganizationStatus status,
            String search
    ) {
        Specification<Organization> spec = OrganizationSpecification.withSearchCriteria(id, name, slug, status)
                .and(OrganizationSpecification.withGeneralSearch(search));

        Page<Organization> page = organizationRepository.findAll(spec, pageable);
        List<OrganizationAdminResponse> items = page.getContent().stream()
                .map(organizationMapper::toOrganizationAdminResponse)
                .toList();

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public OrganizationWithRole get(UUID organizationId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_SETTINGS_VIEW);
        Membership membership = orgAuthorizationService.requireOrgMembership(organizationId);
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(OrganizationNotFoundException::new);

        return new OrganizationWithRole(organization, membership.getRole().getCode());
    }

    @Transactional
    public OrganizationWithRole update(UUID organizationId, String name, String slug) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_SETTINGS_UPDATE);
        Membership membership = orgAuthorizationService.requireOrgMembership(organizationId);
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(OrganizationNotFoundException::new);

        if (name != null && !name.isBlank()) {
            organization.setName(name);
        }

        if (slug != null && !slug.isBlank()) {
            String normalizedSlug = SlugUtils.toSlug(slug);
            if (normalizedSlug.isBlank()) {
                throw new IllegalArgumentException("Invalid slug");
            }
            if (!normalizedSlug.equals(organization.getSlug())
                    && organizationRepository.existsBySlugAndIdNot(normalizedSlug, organizationId)) {
                throw new DuplicateOrganizationSlugException(normalizedSlug);
            }
            organization.setSlug(normalizedSlug);
        }

        organization = organizationRepository.save(organization);
        return new OrganizationWithRole(organization, membership.getRole().getCode());
    }

    @Transactional
    public OrganizationAdminResponse suspend(UUID organizationId) {
        Organization organization = requireOrganization(organizationId);
        if (organization.getStatus() == OrganizationStatus.SUSPENDED) {
            return organizationMapper.toOrganizationAdminResponse(organization);
        }

        organization.setStatus(OrganizationStatus.SUSPENDED);
        organization = organizationRepository.save(organization);
        return organizationMapper.toOrganizationAdminResponse(organization);
    }

    @Transactional
    public OrganizationAdminResponse reactivate(UUID organizationId) {
        Organization organization = requireOrganization(organizationId);
        if (organization.getStatus() == OrganizationStatus.ACTIVE) {
            return organizationMapper.toOrganizationAdminResponse(organization);
        }

        organization.setStatus(OrganizationStatus.ACTIVE);
        organization = organizationRepository.save(organization);
        return organizationMapper.toOrganizationAdminResponse(organization);
    }

    private Organization requireOrganization(UUID organizationId) {
        return organizationRepository.findById(organizationId)
                .orElseThrow(OrganizationNotFoundException::new);
    }

    private String resolveSlugForCreate(String name, String providedSlug) {
        if (providedSlug != null && !providedSlug.isBlank()) {
            String normalizedSlug = SlugUtils.toSlug(providedSlug);
            if (normalizedSlug.isBlank()) {
                throw new IllegalArgumentException("Invalid slug");
            }
            if (organizationRepository.existsBySlug(normalizedSlug)) {
                throw new DuplicateOrganizationSlugException(normalizedSlug);
            }
            return normalizedSlug;
        }

        String baseSlug = SlugUtils.toSlug(name);
        if (baseSlug.isBlank()) {
            throw new IllegalArgumentException("Invalid slug");
        }
        return SlugUtils.resolveUniqueSlug(baseSlug, organizationRepository::existsBySlug);
    }

    private Role requireOrgOwnerRole() {
        Role ownerRole = roleRepository.findByCode(OrganizationRoleSeeder.ORG_OWNER_CODE)
                .orElseThrow(() -> new IllegalStateException("ORG_OWNER role is not configured"));
        roleAssignmentValidator.validateOrganizationRole(ownerRole);
        return ownerRole;
    }

    public record OrganizationWithRole(Organization organization, String roleCode) {
    }
}
