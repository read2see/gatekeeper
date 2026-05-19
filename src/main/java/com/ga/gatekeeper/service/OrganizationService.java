package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.OrganizationMapper;
import com.ga.gatekeeper.dto.mapper.PageMetaFactory;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.admin.OrganizationAdminDetailResponse;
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
import com.ga.gatekeeper.repository.ApiConsumerRepository;
import com.ga.gatekeeper.repository.ApiKeyRepository;
import com.ga.gatekeeper.repository.ApiRateLimitPolicyRepository;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RateLimitCounterRepository;
import com.ga.gatekeeper.repository.RouteRuleRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UsageLogRepository;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import com.ga.gatekeeper.specification.MembershipSpecification;
import com.ga.gatekeeper.specification.OrganizationSpecification;
import com.ga.gatekeeper.util.PageableSortMapper;
import com.ga.gatekeeper.util.SlugUtils;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OrganizationService {

    private static final Map<String, String> ORGANIZATION_SORT_PROPERTY_ALIASES = PageableSortMapper.withTimestampAliases(Map.of());
    private static final Map<String, String> MEMBERSHIP_ORGANIZATION_SORT_PROPERTY_ALIASES = Map.ofEntries(
            Map.entry("created", "organization.createdAt"),
            Map.entry("created_at", "organization.createdAt"),
            Map.entry("updated", "organization.updatedAt"),
            Map.entry("updated_at", "organization.updatedAt"),
            Map.entry("name", "organization.name"),
            Map.entry("slug", "organization.slug"),
            Map.entry("status", "organization.status"),
            Map.entry("role", "role.code"),
            Map.entry("role_code", "role.code"),
            Map.entry("joined", "joinedAt"),
            Map.entry("joined_at", "joinedAt")
    );

    private final OrgAuthorizationService orgAuthorizationService;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final ApiConsumerRepository apiConsumerRepository;
    private final ApiServiceRepository apiServiceRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final ApiRateLimitPolicyRepository apiRateLimitPolicyRepository;
    private final RateLimitCounterRepository rateLimitCounterRepository;
    private final RouteRuleRepository routeRuleRepository;
    private final UsageLogRepository usageLogRepository;
    private final RoleRepository roleRepository;
    private final RoleAssignmentValidator roleAssignmentValidator;
    private final OrganizationMapper organizationMapper;

    public OrganizationService(
            OrgAuthorizationService orgAuthorizationService,
            OrganizationRepository organizationRepository,
            MembershipRepository membershipRepository,
            ApiConsumerRepository apiConsumerRepository,
            ApiServiceRepository apiServiceRepository,
            ApiKeyRepository apiKeyRepository,
            ApiRateLimitPolicyRepository apiRateLimitPolicyRepository,
            RateLimitCounterRepository rateLimitCounterRepository,
            RouteRuleRepository routeRuleRepository,
            UsageLogRepository usageLogRepository,
            RoleRepository roleRepository,
            RoleAssignmentValidator roleAssignmentValidator,
            OrganizationMapper organizationMapper
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.apiConsumerRepository = apiConsumerRepository;
        this.apiServiceRepository = apiServiceRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.apiRateLimitPolicyRepository = apiRateLimitPolicyRepository;
        this.rateLimitCounterRepository = rateLimitCounterRepository;
        this.routeRuleRepository = routeRuleRepository;
        this.usageLogRepository = usageLogRepository;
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

        Page<Membership> page = membershipRepository.findAll(
                spec,
                PageableSortMapper.map(pageable, MEMBERSHIP_ORGANIZATION_SORT_PROPERTY_ALIASES)
        );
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

        Page<Organization> page = organizationRepository.findAll(
                spec,
                PageableSortMapper.map(pageable, ORGANIZATION_SORT_PROPERTY_ALIASES)
        );
        List<OrganizationAdminResponse> items = page.getContent().stream()
                .map(organizationMapper::toOrganizationAdminResponse)
                .toList();

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public OrganizationAdminDetailResponse getForAdmin(UUID organizationId) {
        Organization organization = requireOrganization(organizationId);
        return organizationMapper.toOrganizationAdminDetailResponse(
                organization,
                membershipRepository.countByOrganizationIdAndStatusNot(organizationId, MembershipStatus.REMOVED),
                apiConsumerRepository.countByOrganizationId(organizationId),
                apiServiceRepository.countByOrganizationId(organizationId),
                apiKeyRepository.countByOrganizationId(organizationId)
        );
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
    public OrganizationWithRole delete(UUID organizationId) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(OrganizationNotFoundException::new);

        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_SETTINGS_UPDATE);
        Membership membership = orgAuthorizationService.requireOrgMembership(organizationId);

        deleteOrganizationData(organizationId);

        return new OrganizationWithRole(organization, membership.getRole().getCode());
    }

    private void deleteOrganizationData(UUID organizationId) {
        usageLogRepository.deleteByOrganizationId(organizationId);
        apiRateLimitPolicyRepository.deleteByOrganizationId(organizationId);
        rateLimitCounterRepository.deleteByOrganizationId(organizationId);
        apiKeyRepository.deleteByOrganizationId(organizationId);
        routeRuleRepository.deleteByOrganizationId(organizationId);
        apiServiceRepository.deleteByOrganizationId(organizationId);
        apiConsumerRepository.deleteByOrganizationId(organizationId);
        membershipRepository.deleteByOrganizationId(organizationId);
        organizationRepository.deleteById(organizationId);
    }

    @Transactional
    public OrganizationAdminResponse updateStatus(UUID organizationId, OrganizationStatus status) {
        Organization organization = requireOrganization(organizationId);
        if (organization.getStatus() == status) {
            return organizationMapper.toOrganizationAdminResponse(organization);
        }

        organization.setStatus(status);
        organization = organizationRepository.save(organization);
        return organizationMapper.toOrganizationAdminResponse(organization);
    }

    @Transactional
    public OrganizationAdminResponse suspend(UUID organizationId) {
        return updateStatus(organizationId, OrganizationStatus.SUSPENDED);
    }

    @Transactional
    public OrganizationAdminResponse reactivate(UUID organizationId) {
        return updateStatus(organizationId, OrganizationStatus.ACTIVE);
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
