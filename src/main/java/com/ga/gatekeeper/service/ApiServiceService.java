package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.ApiServiceMapper;
import com.ga.gatekeeper.dto.mapper.PageMetaFactory;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.service.ApiServiceSummaryResponse;
import com.ga.gatekeeper.exception.ApiServiceNotFoundException;
import com.ga.gatekeeper.exception.DuplicateApiServiceSlugException;
import com.ga.gatekeeper.exception.InvalidServiceStatusTransitionException;
import com.ga.gatekeeper.exception.OrganizationNotFoundException;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.ApiServiceStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.specification.ApiServiceSpecification;
import com.ga.gatekeeper.util.PageableSortMapper;
import com.ga.gatekeeper.util.SlugUtils;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ApiServiceService {

    private static final Map<String, String> SORT_PROPERTY_ALIASES = PageableSortMapper.withTimestampAliases(Map.ofEntries(
            Map.entry("base_url", "baseUrl"),
            Map.entry("internal_auth_header_name", "internalAuthHeaderName")
    ));

    private final OrgAuthorizationService orgAuthorizationService;
    private final OrganizationRepository organizationRepository;
    private final ApiServiceRepository apiServiceRepository;
    private final SecretEncryptionService secretEncryptionService;
    private final ApiServiceMapper apiServiceMapper;

    public ApiServiceService(
            OrgAuthorizationService orgAuthorizationService,
            OrganizationRepository organizationRepository,
            ApiServiceRepository apiServiceRepository,
            SecretEncryptionService secretEncryptionService,
            ApiServiceMapper apiServiceMapper
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.organizationRepository = organizationRepository;
        this.apiServiceRepository = apiServiceRepository;
        this.secretEncryptionService = secretEncryptionService;
        this.apiServiceMapper = apiServiceMapper;
    }

    @Transactional
    public ApiService create(
            UUID organizationId,
            String name,
            String slug,
            String baseUrl,
            String internalAuthHeaderName,
            String internalSecret
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_SERVICES_CREATE);

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(OrganizationNotFoundException::new);

        validateBaseUrl(baseUrl);

        ApiService apiService = new ApiService();
        apiService.setOrganization(organization);
        apiService.setName(name);
        apiService.setSlug(resolveSlugForCreate(organizationId, name, slug));
        apiService.setBaseUrl(baseUrl.trim());
        apiService.setInternalAuthHeaderName(normalizeOptionalText(internalAuthHeaderName));
        apiService.setEncryptedInternalSecret(encryptSecretIfProvided(internalSecret));
        apiService.setStatus(ApiServiceStatus.ACTIVE);

        return apiServiceRepository.save(apiService);
    }

    public ListResponse<ApiServiceSummaryResponse> list(
            UUID organizationId,
            Pageable pageable,
            UUID id,
            String name,
            String slug,
            ApiServiceStatus status,
            boolean includeArchived,
            String search
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_SERVICES_VIEW);

        Specification<ApiService> spec = ApiServiceSpecification.forOrganization(organizationId)
                .and(ApiServiceSpecification.withSearchCriteria(id, name, slug, status))
                .and(ApiServiceSpecification.withGeneralSearch(search));

        if (!includeArchived && status != ApiServiceStatus.ARCHIVED) {
            spec = spec.and(ApiServiceSpecification.excludingArchived());
        }

        Page<ApiService> page = apiServiceRepository.findAll(spec, PageableSortMapper.map(pageable, SORT_PROPERTY_ALIASES));
        List<ApiServiceSummaryResponse> items = page.getContent().stream()
                .map(apiServiceMapper::toApiServiceSummaryResponse)
                .toList();

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public ApiService get(UUID organizationId, UUID serviceId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_SERVICES_VIEW);
        return requireVisibleService(organizationId, serviceId);
    }

    @Transactional
    public ApiService update(
            UUID organizationId,
            UUID serviceId,
            String name,
            String slug,
            String baseUrl,
            String internalAuthHeaderName,
            String internalSecret
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_SERVICES_UPDATE);

        ApiService apiService = requireMutableService(organizationId, serviceId);

        if (name != null && !name.isBlank()) {
            apiService.setName(name);
        }

        if (slug != null && !slug.isBlank()) {
            apiService.setSlug(resolveSlugForUpdate(organizationId, serviceId, slug));
        }

        if (baseUrl != null && !baseUrl.isBlank()) {
            validateBaseUrl(baseUrl);
            apiService.setBaseUrl(baseUrl.trim());
        }

        if (internalAuthHeaderName != null) {
            apiService.setInternalAuthHeaderName(normalizeOptionalText(internalAuthHeaderName));
        }

        if (internalSecret != null && !internalSecret.isBlank()) {
            apiService.setEncryptedInternalSecret(secretEncryptionService.encrypt(internalSecret));
        }

        return apiServiceRepository.save(apiService);
    }

    @Transactional
    public ApiService updateStatus(UUID organizationId, UUID serviceId, ApiServiceStatus targetStatus) {
        String permission = targetStatus == ApiServiceStatus.ARCHIVED
                ? PermissionCodes.ORG_SERVICES_DEACTIVATE
                : PermissionCodes.ORG_SERVICES_UPDATE;
        orgAuthorizationService.requireOrgPermission(organizationId, permission);

        ApiService apiService = requireMutableService(organizationId, serviceId);
        validateStatusTransition(apiService.getStatus(), targetStatus);
        apiService.setStatus(targetStatus);

        return apiServiceRepository.save(apiService);
    }

    @Transactional
    public ApiService delete(UUID organizationId, UUID serviceId) {
        return updateStatus(organizationId, serviceId, ApiServiceStatus.ARCHIVED);
    }

    private ApiService requireVisibleService(UUID organizationId, UUID serviceId) {
        ApiService apiService = apiServiceRepository.findByIdAndOrganizationId(serviceId, organizationId)
                .orElseThrow(ApiServiceNotFoundException::new);

        if (apiService.getStatus() == ApiServiceStatus.ARCHIVED) {
            throw new ApiServiceNotFoundException();
        }

        return apiService;
    }

    private ApiService requireMutableService(UUID organizationId, UUID serviceId) {
        ApiService apiService = apiServiceRepository.findByIdAndOrganizationId(serviceId, organizationId)
                .orElseThrow(ApiServiceNotFoundException::new);

        if (apiService.getStatus() == ApiServiceStatus.ARCHIVED) {
            throw new ApiServiceNotFoundException();
        }

        return apiService;
    }

    private String resolveSlugForCreate(UUID organizationId, String name, String providedSlug) {
        if (providedSlug != null && !providedSlug.isBlank()) {
            String normalizedSlug = SlugUtils.toSlug(providedSlug);
            if (normalizedSlug.isBlank()) {
                throw new IllegalArgumentException("Invalid slug");
            }
            if (apiServiceRepository.existsByOrganizationIdAndSlug(organizationId, normalizedSlug)) {
                throw new DuplicateApiServiceSlugException(normalizedSlug);
            }
            return normalizedSlug;
        }

        String baseSlug = SlugUtils.toSlug(name);
        if (baseSlug.isBlank()) {
            throw new IllegalArgumentException("Invalid slug");
        }

        return SlugUtils.resolveUniqueSlug(
                baseSlug,
                slug -> apiServiceRepository.existsByOrganizationIdAndSlug(organizationId, slug)
        );
    }

    private String resolveSlugForUpdate(UUID organizationId, UUID serviceId, String slug) {
        String normalizedSlug = SlugUtils.toSlug(slug);
        if (normalizedSlug.isBlank()) {
            throw new IllegalArgumentException("Invalid slug");
        }
        if (apiServiceRepository.existsByOrganizationIdAndSlugAndIdNot(organizationId, normalizedSlug, serviceId)) {
            throw new DuplicateApiServiceSlugException(normalizedSlug);
        }
        return normalizedSlug;
    }

    private String encryptSecretIfProvided(String internalSecret) {
        if (internalSecret == null || internalSecret.isBlank()) {
            return null;
        }
        return secretEncryptionService.encrypt(internalSecret);
    }

    private static String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static void validateBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("Invalid base URL");
        }

        try {
            URI uri = URI.create(baseUrl.trim());
            if (uri.getScheme() == null || uri.getHost() == null) {
                throw new IllegalArgumentException("Invalid base URL");
            }
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid base URL", ex);
        }
    }

    private static void validateStatusTransition(ApiServiceStatus currentStatus, ApiServiceStatus targetStatus) {
        if (currentStatus == ApiServiceStatus.ARCHIVED) {
            throw new InvalidServiceStatusTransitionException(currentStatus, targetStatus);
        }

        if (targetStatus == ApiServiceStatus.ARCHIVED) {
            return;
        }

        boolean activeSuspendedToggle =
                (currentStatus == ApiServiceStatus.ACTIVE && targetStatus == ApiServiceStatus.SUSPENDED)
                        || (currentStatus == ApiServiceStatus.SUSPENDED && targetStatus == ApiServiceStatus.ACTIVE);

        if (!activeSuspendedToggle) {
            throw new InvalidServiceStatusTransitionException(currentStatus, targetStatus);
        }
    }
}
