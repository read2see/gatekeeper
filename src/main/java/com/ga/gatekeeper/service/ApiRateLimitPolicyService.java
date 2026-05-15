package com.ga.gatekeeper.service;

import com.ga.gatekeeper.exception.ApiKeyNotFoundException;
import com.ga.gatekeeper.exception.ApiRateLimitPolicyNotFoundException;
import com.ga.gatekeeper.exception.ApiServiceNotFoundException;
import com.ga.gatekeeper.exception.DuplicateApiRateLimitPolicyException;
import com.ga.gatekeeper.exception.InvalidApiRateLimitPolicyException;
import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.model.ApiRateLimitPolicy;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.ApiServiceStatus;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.RateLimitWindowUnit;
import com.ga.gatekeeper.repository.ApiKeyRepository;
import com.ga.gatekeeper.repository.ApiRateLimitPolicyRepository;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class ApiRateLimitPolicyService {

    private final OrgAuthorizationService orgAuthorizationService;
    private final ApiServiceRepository apiServiceRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final ApiRateLimitPolicyRepository policyRepository;

    public ApiRateLimitPolicyService(
            OrgAuthorizationService orgAuthorizationService,
            ApiServiceRepository apiServiceRepository,
            ApiKeyRepository apiKeyRepository,
            ApiRateLimitPolicyRepository policyRepository
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.apiServiceRepository = apiServiceRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.policyRepository = policyRepository;
    }

    @Transactional
    public ApiRateLimitPolicy create(
            UUID organizationId,
            UUID serviceId,
            UUID apiKeyId,
            int requestLimit,
            RateLimitWindowUnit windowUnit,
            int windowSize
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_RATE_LIMITS_MANAGE);
        requireMutableService(organizationId, serviceId);

        ApiKey apiKey = requireVisibleApiKey(serviceId, apiKeyId);
        validatePolicyValues(requestLimit, windowUnit, windowSize);

        if (policyRepository.existsByApiKey_Id(apiKeyId)) {
            throw new DuplicateApiRateLimitPolicyException();
        }

        ApiRateLimitPolicy policy = new ApiRateLimitPolicy();
        policy.setApiKey(apiKey);
        policy.setRequestLimit(requestLimit);
        policy.setWindowUnit(windowUnit);
        policy.setWindowSize(windowSize);
        policy.setActive(true);

        return policyRepository.save(policy);
    }

    public ApiRateLimitPolicy get(UUID organizationId, UUID serviceId, UUID apiKeyId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_RATE_LIMITS_VIEW);
        requireVisibleService(organizationId, serviceId);
        requireVisibleApiKey(serviceId, apiKeyId);
        return requirePolicy(apiKeyId);
    }

    @Transactional
    public ApiRateLimitPolicy update(
            UUID organizationId,
            UUID serviceId,
            UUID apiKeyId,
            Integer requestLimit,
            RateLimitWindowUnit windowUnit,
            Integer windowSize,
            Boolean active
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_RATE_LIMITS_MANAGE);
        requireMutableService(organizationId, serviceId);
        requireVisibleApiKey(serviceId, apiKeyId);

        ApiRateLimitPolicy policy = requirePolicy(apiKeyId);

        int targetRequestLimit = requestLimit != null ? requestLimit : policy.getRequestLimit();
        RateLimitWindowUnit targetWindowUnit = windowUnit != null ? windowUnit : policy.getWindowUnit();
        int targetWindowSize = windowSize != null ? windowSize : policy.getWindowSize();

        validatePolicyValues(targetRequestLimit, targetWindowUnit, targetWindowSize);

        if (requestLimit != null) {
            policy.setRequestLimit(requestLimit);
        }
        if (windowUnit != null) {
            policy.setWindowUnit(windowUnit);
        }
        if (windowSize != null) {
            policy.setWindowSize(windowSize);
        }
        if (active != null) {
            policy.setActive(active);
        }

        return policyRepository.save(policy);
    }

    @Transactional
    public ApiRateLimitPolicy updateStatus(
            UUID organizationId,
            UUID serviceId,
            UUID apiKeyId,
            boolean active
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_RATE_LIMITS_MANAGE);
        requireMutableService(organizationId, serviceId);
        requireVisibleApiKey(serviceId, apiKeyId);

        ApiRateLimitPolicy policy = requirePolicy(apiKeyId);
        policy.setActive(active);

        return policyRepository.save(policy);
    }

    @Transactional
    public ApiRateLimitPolicy delete(UUID organizationId, UUID serviceId, UUID apiKeyId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_RATE_LIMITS_MANAGE);
        requireMutableService(organizationId, serviceId);
        requireVisibleApiKey(serviceId, apiKeyId);

        ApiRateLimitPolicy policy = requirePolicy(apiKeyId);
        policyRepository.delete(policy);

        return policy;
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
        return requireVisibleService(organizationId, serviceId);
    }

    private ApiKey requireVisibleApiKey(UUID serviceId, UUID apiKeyId) {
        return apiKeyRepository.findByIdAndApiServiceId(apiKeyId, serviceId)
                .orElseThrow(ApiKeyNotFoundException::new);
    }

    private ApiRateLimitPolicy requirePolicy(UUID apiKeyId) {
        return policyRepository.findByApiKey_Id(apiKeyId)
                .orElseThrow(ApiRateLimitPolicyNotFoundException::new);
    }

    private static void validatePolicyValues(
            int requestLimit,
            RateLimitWindowUnit windowUnit,
            int windowSize
    ) {
        if (requestLimit < 1) {
            throw new InvalidApiRateLimitPolicyException("Request limit must be at least 1");
        }
        if (windowUnit == null) {
            throw new InvalidApiRateLimitPolicyException("Window unit is required");
        }
        if (windowSize < 1) {
            throw new InvalidApiRateLimitPolicyException("Window size must be at least 1");
        }
    }
}
