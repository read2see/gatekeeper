package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.ApiConsumerMapper;
import com.ga.gatekeeper.dto.mapper.PageMetaFactory;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.consumer.ApiConsumerSummaryResponse;
import com.ga.gatekeeper.exception.ApiConsumerNotFoundException;
import com.ga.gatekeeper.exception.InvalidConsumerStatusTransitionException;
import com.ga.gatekeeper.exception.OrganizationNotFoundException;
import com.ga.gatekeeper.model.ApiConsumer;
import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiConsumerType;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.repository.ApiConsumerRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.specification.ApiConsumerSpecification;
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
public class ApiConsumerService {

    private static final Map<String, String> SORT_PROPERTY_ALIASES = PageableSortMapper.withTimestampAliases(Map.of());

    private final OrgAuthorizationService orgAuthorizationService;
    private final OrganizationRepository organizationRepository;
    private final ApiConsumerRepository apiConsumerRepository;
    private final ApiConsumerMapper apiConsumerMapper;

    public ApiConsumerService(
            OrgAuthorizationService orgAuthorizationService,
            OrganizationRepository organizationRepository,
            ApiConsumerRepository apiConsumerRepository,
            ApiConsumerMapper apiConsumerMapper
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.organizationRepository = organizationRepository;
        this.apiConsumerRepository = apiConsumerRepository;
        this.apiConsumerMapper = apiConsumerMapper;
    }

    @Transactional
    public ApiConsumer create(UUID organizationId, String name, ApiConsumerType type) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_API_CONSUMERS_CREATE);

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(OrganizationNotFoundException::new);

        ApiConsumer apiConsumer = new ApiConsumer();
        apiConsumer.setOrganization(organization);
        apiConsumer.setName(name);
        apiConsumer.setType(type);
        apiConsumer.setStatus(ApiConsumerStatus.ACTIVE);

        return apiConsumerRepository.save(apiConsumer);
    }

    public ListResponse<ApiConsumerSummaryResponse> list(
            UUID organizationId,
            Pageable pageable,
            UUID id,
            String name,
            ApiConsumerType type,
            ApiConsumerStatus status,
            boolean includeArchived,
            String search
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_API_CONSUMERS_VIEW);

        Specification<ApiConsumer> spec = ApiConsumerSpecification.forOrganization(organizationId)
                .and(ApiConsumerSpecification.withSearchCriteria(id, name, type, status))
                .and(ApiConsumerSpecification.withGeneralSearch(search));

        if (!includeArchived && status != ApiConsumerStatus.ARCHIVED) {
            spec = spec.and(ApiConsumerSpecification.excludingArchived());
        }

        Page<ApiConsumer> page = apiConsumerRepository.findAll(spec, PageableSortMapper.map(pageable, SORT_PROPERTY_ALIASES));
        List<ApiConsumerSummaryResponse> items = page.getContent().stream()
                .map(apiConsumerMapper::toApiConsumerSummaryResponse)
                .toList();

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public ApiConsumer get(UUID organizationId, UUID consumerId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_API_CONSUMERS_VIEW);
        return requireVisibleConsumer(organizationId, consumerId);
    }

    @Transactional
    public ApiConsumer update(UUID organizationId, UUID consumerId, String name, ApiConsumerType type) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_API_CONSUMERS_UPDATE);

        ApiConsumer apiConsumer = requireMutableConsumer(organizationId, consumerId);

        if (name != null && !name.isBlank()) {
            apiConsumer.setName(name);
        }

        if (type != null) {
            apiConsumer.setType(type);
        }

        return apiConsumerRepository.save(apiConsumer);
    }

    @Transactional
    public ApiConsumer updateStatus(UUID organizationId, UUID consumerId, ApiConsumerStatus targetStatus) {
        String permission = targetStatus == ApiConsumerStatus.ARCHIVED
                ? PermissionCodes.ORG_API_CONSUMERS_DEACTIVATE
                : PermissionCodes.ORG_API_CONSUMERS_UPDATE;
        orgAuthorizationService.requireOrgPermission(organizationId, permission);

        ApiConsumer apiConsumer = requireMutableConsumer(organizationId, consumerId);
        validateStatusTransition(apiConsumer.getStatus(), targetStatus);
        apiConsumer.setStatus(targetStatus);

        return apiConsumerRepository.save(apiConsumer);
    }

    @Transactional
    public ApiConsumer delete(UUID organizationId, UUID consumerId) {
        return updateStatus(organizationId, consumerId, ApiConsumerStatus.ARCHIVED);
    }

    private ApiConsumer requireVisibleConsumer(UUID organizationId, UUID consumerId) {
        ApiConsumer apiConsumer = apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId)
                .orElseThrow(ApiConsumerNotFoundException::new);

        if (apiConsumer.getStatus() == ApiConsumerStatus.ARCHIVED) {
            throw new ApiConsumerNotFoundException();
        }

        return apiConsumer;
    }

    private ApiConsumer requireMutableConsumer(UUID organizationId, UUID consumerId) {
        ApiConsumer apiConsumer = apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId)
                .orElseThrow(ApiConsumerNotFoundException::new);

        if (apiConsumer.getStatus() == ApiConsumerStatus.ARCHIVED) {
            throw new ApiConsumerNotFoundException();
        }

        return apiConsumer;
    }

    private static void validateStatusTransition(ApiConsumerStatus currentStatus, ApiConsumerStatus targetStatus) {
        if (currentStatus == ApiConsumerStatus.ARCHIVED) {
            throw new InvalidConsumerStatusTransitionException(currentStatus, targetStatus);
        }

        if (targetStatus == ApiConsumerStatus.ARCHIVED) {
            return;
        }

        boolean activeSuspendedToggle =
                (currentStatus == ApiConsumerStatus.ACTIVE && targetStatus == ApiConsumerStatus.SUSPENDED)
                        || (currentStatus == ApiConsumerStatus.SUSPENDED && targetStatus == ApiConsumerStatus.ACTIVE);

        if (!activeSuspendedToggle) {
            throw new InvalidConsumerStatusTransitionException(currentStatus, targetStatus);
        }
    }
}
