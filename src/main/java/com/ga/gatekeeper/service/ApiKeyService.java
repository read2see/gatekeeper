package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.ApiKeyMapper;
import com.ga.gatekeeper.dto.mapper.PageMetaFactory;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.apikey.ApiKeyResponse;
import com.ga.gatekeeper.exception.ApiConsumerNotFoundException;
import com.ga.gatekeeper.exception.ApiKeyNotFoundException;
import com.ga.gatekeeper.exception.ApiServiceNotFoundException;
import com.ga.gatekeeper.exception.InvalidApiKeyException;
import com.ga.gatekeeper.exception.InvalidApiKeyStatusTransitionException;
import com.ga.gatekeeper.model.ApiConsumer;
import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.model.ApiKeyStatus;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.ApiServiceStatus;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.ApiConsumerRepository;
import com.ga.gatekeeper.repository.ApiKeyRepository;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.specification.ApiKeySpecification;
import com.ga.gatekeeper.util.PageableSortMapper;
import com.ga.gatekeeper.util.TokenGenerator;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ApiKeyService {

    private static final String KEY_PREFIX = "gk_live_";
    private static final int LOOKUP_PREFIX_LENGTH = 12;
    private static final Map<String, String> SORT_PROPERTY_ALIASES = PageableSortMapper.withTimestampAliases(Map.ofEntries(
            Map.entry("key_prefix", "keyPrefix"),
            Map.entry("expires", "expiresAt"),
            Map.entry("expires_at", "expiresAt"),
            Map.entry("last_used", "lastUsedAt"),
            Map.entry("last_used_at", "lastUsedAt")
    ));

    private final OrgAuthorizationService orgAuthorizationService;
    private final ApiServiceRepository apiServiceRepository;
    private final ApiConsumerRepository apiConsumerRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final ApiKeyMapper apiKeyMapper;
    private final PasswordEncoder passwordEncoder;

    public ApiKeyService(
            OrgAuthorizationService orgAuthorizationService,
            ApiServiceRepository apiServiceRepository,
            ApiConsumerRepository apiConsumerRepository,
            ApiKeyRepository apiKeyRepository,
            ApiKeyMapper apiKeyMapper,
            PasswordEncoder passwordEncoder
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.apiServiceRepository = apiServiceRepository;
        this.apiConsumerRepository = apiConsumerRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.apiKeyMapper = apiKeyMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public record IssuedApiKey(ApiKey apiKey, String rawKey) {}

    @Transactional
    public IssuedApiKey create(
            UUID organizationId,
            UUID serviceId,
            UUID consumerId,
            String name,
            List<String> scopes,
            LocalDateTime expiresAt
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_CREATE);
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE);
        User createdBy = orgAuthorizationService.requireCurrentUser();
        ApiService apiService = requireMutableService(organizationId, serviceId);
        ApiConsumer apiConsumer = requireActiveConsumer(organizationId, consumerId);

        String normalizedScopes = normalizeScopes(scopes);
        String rawKey = KEY_PREFIX + TokenGenerator.generateToken();
        String lookupPrefix = rawKey.substring(0, Math.min(LOOKUP_PREFIX_LENGTH, rawKey.length()));

        ApiKey apiKey = new ApiKey();
        apiKey.setOrganization(apiService.getOrganization());
        apiKey.setApiService(apiService);
        apiKey.setCreatedByUser(createdBy);
        apiKey.setApiConsumer(apiConsumer);
        apiKey.setName(name.trim());
        apiKey.setKeyPrefix(lookupPrefix);
        apiKey.setKeyHash(passwordEncoder.encode(rawKey));
        apiKey.setScopes(normalizedScopes);
        apiKey.setStatus(ApiKeyStatus.ACTIVE);
        apiKey.setExpiresAt(expiresAt);

        ApiKey persisted = apiKeyRepository.save(apiKey);
        return new IssuedApiKey(persisted, rawKey);
    }

    public ListResponse<ApiKeyResponse> list(
            UUID organizationId,
            UUID serviceId,
            Pageable pageable,
            UUID id,
            UUID consumerId,
            String name,
            ApiKeyStatus status,
            String search
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_VIEW);
        requireVisibleService(organizationId, serviceId);

        Specification<ApiKey> spec = ApiKeySpecification.forApiService(serviceId)
                .and(ApiKeySpecification.withConsumerId(consumerId))
                .and(ApiKeySpecification.withSearchCriteria(id, name, status))
                .and(ApiKeySpecification.withGeneralSearch(search));

        Page<ApiKey> page = apiKeyRepository.findAll(spec, PageableSortMapper.map(pageable, SORT_PROPERTY_ALIASES));
        List<ApiKeyResponse> items = apiKeyMapper.toApiKeyResponses(page.getContent());

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public ApiKey get(UUID organizationId, UUID serviceId, UUID keyId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_VIEW);
        requireVisibleService(organizationId, serviceId);
        return requireVisibleApiKey(serviceId, keyId);
    }

    @Transactional
    public ApiKey updateStatus(
            UUID organizationId,
            UUID serviceId,
            UUID keyId,
            ApiKeyStatus targetStatus
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_REVOKE);
        requireMutableService(organizationId, serviceId);

        ApiKey apiKey = requireVisibleApiKey(serviceId, keyId);
        validateStatusTransition(apiKey.getStatus(), targetStatus);
        apiKey.setStatus(targetStatus);

        return apiKeyRepository.save(apiKey);
    }

    @Transactional
    public ApiKey updateScopes(
            UUID organizationId,
            UUID serviceId,
            UUID keyId,
            List<String> scopes
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE);
        requireMutableService(organizationId, serviceId);

        ApiKey apiKey = requireVisibleApiKey(serviceId, keyId);
        if (apiKey.getStatus() == ApiKeyStatus.REVOKED) {
            throw new InvalidApiKeyException("Cannot update scopes for a revoked API key");
        }

        apiKey.setScopes(normalizeScopes(scopes));
        return apiKeyRepository.save(apiKey);
    }

    @Transactional
    public ApiKey revoke(UUID organizationId, UUID serviceId, UUID keyId) {
        return updateStatus(organizationId, serviceId, keyId, ApiKeyStatus.REVOKED);
    }

    public boolean matchesRawKey(ApiKey apiKey, String rawKey) {
        return passwordEncoder.matches(rawKey, apiKey.getKeyHash());
    }

    public List<ApiKey> findActiveCandidatesByPrefix(String keyPrefix) {
        return apiKeyRepository.findByKeyPrefixAndStatus(keyPrefix, ApiKeyStatus.ACTIVE);
    }

    @Transactional
    public void recordUsage(Object apiKeyId) {
        if (!(apiKeyId instanceof UUID id)) {
            return;
        }

        apiKeyRepository.findById(id).ifPresent(apiKey -> {
            apiKey.setLastUsedAt(LocalDateTime.now());
            apiKeyRepository.save(apiKey);
        });
    }

    public Optional<ApiKey> authenticate(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return Optional.empty();
        }

        String trimmed = rawKey.trim();
        if (trimmed.length() < LOOKUP_PREFIX_LENGTH) {
            return Optional.empty();
        }

        String lookupPrefix = trimmed.substring(0, LOOKUP_PREFIX_LENGTH);
        LocalDateTime now = LocalDateTime.now();

        for (ApiKey candidate : findActiveCandidatesByPrefix(lookupPrefix)) {
            if (!matchesRawKey(candidate, trimmed)) {
                continue;
            }
            if (candidate.getExpiresAt() != null && !candidate.getExpiresAt().isAfter(now)) {
                return Optional.empty();
            }
            if (candidate.getApiConsumer().getStatus() != ApiConsumerStatus.ACTIVE) {
                return Optional.empty();
            }
            return Optional.of(candidate);
        }

        return Optional.empty();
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

    private ApiKey requireVisibleApiKey(UUID serviceId, UUID keyId) {
        return apiKeyRepository.findByIdAndApiServiceId(keyId, serviceId)
                .orElseThrow(ApiKeyNotFoundException::new);
    }

    private ApiConsumer requireActiveConsumer(UUID organizationId, UUID consumerId) {
        ApiConsumer apiConsumer = apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId)
                .orElseThrow(ApiConsumerNotFoundException::new);

        if (apiConsumer.getStatus() == ApiConsumerStatus.ARCHIVED) {
            throw new ApiConsumerNotFoundException();
        }

        if (apiConsumer.getStatus() != ApiConsumerStatus.ACTIVE) {
            throw new InvalidApiKeyException("API consumer is not active");
        }

        return apiConsumer;
    }

    private static String normalizeScopes(List<String> scopes) {
        if (scopes == null || scopes.isEmpty()) {
            throw new InvalidApiKeyException("At least one scope is required");
        }

        List<String> normalized = scopes.stream()
                .map(scope -> {
                    if (scope == null || scope.isBlank()) {
                        throw new InvalidApiKeyException("Scope must not be blank");
                    }
                    String trimmed = scope.trim();
                    if (trimmed.length() > 255) {
                        throw new InvalidApiKeyException("Scope must be at most 255 characters");
                    }
                    return trimmed;
                })
                .distinct()
                .toList();

        if (normalized.isEmpty()) {
            throw new InvalidApiKeyException("At least one scope is required");
        }

        return normalized.stream().collect(Collectors.joining(","));
    }

    private static void validateStatusTransition(ApiKeyStatus currentStatus, ApiKeyStatus targetStatus) {
        if (currentStatus == targetStatus) {
            return;
        }

        if (currentStatus == ApiKeyStatus.REVOKED) {
            throw new InvalidApiKeyStatusTransitionException(currentStatus, targetStatus);
        }

        if (targetStatus != ApiKeyStatus.REVOKED) {
            throw new InvalidApiKeyStatusTransitionException(currentStatus, targetStatus);
        }
    }
}
