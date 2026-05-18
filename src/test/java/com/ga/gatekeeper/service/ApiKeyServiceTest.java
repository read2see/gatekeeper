package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.ApiKeyMapper;
import com.ga.gatekeeper.dto.response.apikey.ApiKeyResponse;
import com.ga.gatekeeper.exception.ApiConsumerNotFoundException;
import com.ga.gatekeeper.exception.InvalidApiKeyException;
import com.ga.gatekeeper.exception.InvalidApiKeyStatusTransitionException;
import com.ga.gatekeeper.exception.OrganizationAccessDeniedException;
import com.ga.gatekeeper.model.ApiConsumer;
import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiConsumerType;
import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.model.ApiKeyStatus;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.ApiServiceStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.ApiConsumerRepository;
import com.ga.gatekeeper.repository.ApiKeyRepository;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiKeyServiceTest {

    @Mock
    private OrgAuthorizationService orgAuthorizationService;

    @Mock
    private ApiServiceRepository apiServiceRepository;

    @Mock
    private ApiConsumerRepository apiConsumerRepository;

    @Mock
    private ApiKeyRepository apiKeyRepository;

    @Mock
    private ApiKeyMapper apiKeyMapper;

    private PasswordEncoder passwordEncoder;
    private ApiKeyService apiKeyService;

    private User user;
    private Organization organization;
    private ApiService apiService;
    private ApiConsumer apiConsumer;
    private UUID organizationId;
    private UUID serviceId;
    private UUID consumerId;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        apiKeyService = new ApiKeyService(
                orgAuthorizationService,
                apiServiceRepository,
                apiConsumerRepository,
                apiKeyRepository,
                apiKeyMapper,
                passwordEncoder
        );

        organizationId = UUID.randomUUID();
        serviceId = UUID.randomUUID();
        consumerId = UUID.randomUUID();

        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("developer@example.com");

        organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Acme Corp");
        organization.setSlug("acme");

        apiService = new ApiService();
        apiService.setId(serviceId);
        apiService.setOrganization(organization);
        apiService.setName("Payments API");
        apiService.setSlug("payments");
        apiService.setBaseUrl("http://localhost:9090");
        apiService.setStatus(ApiServiceStatus.ACTIVE);

        apiConsumer = new ApiConsumer();
        apiConsumer.setId(consumerId);
        apiConsumer.setOrganization(organization);
        apiConsumer.setName("Mobile App");
        apiConsumer.setType(ApiConsumerType.INTERNAL);
        apiConsumer.setStatus(ApiConsumerStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should create API key with prefix, hashed secret, and CSV scopes")
    void shouldCreateApiKey() {
        stubMutableService();
        stubActiveConsumer();
        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);
        when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(invocation -> {
            ApiKey saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        ApiKeyService.IssuedApiKey issued = apiKeyService.create(
                organizationId,
                serviceId,
                consumerId,
                "  Production Key  ",
                List.of("transactions.read", " health.read "),
                LocalDateTime.now().plusDays(30)
        );

        ArgumentCaptor<ApiKey> keyCaptor = ArgumentCaptor.forClass(ApiKey.class);
        verify(apiKeyRepository).save(keyCaptor.capture());

        ApiKey saved = keyCaptor.getValue();
        assertThat(issued.rawKey()).startsWith("gk_live_");
        assertThat(saved.getKeyPrefix()).hasSize(12);
        assertThat(saved.getKeyPrefix()).isEqualTo(issued.rawKey().substring(0, 12));
        assertThat(saved.getKeyHash()).isNotEqualTo(issued.rawKey());
        assertThat(passwordEncoder.matches(issued.rawKey(), saved.getKeyHash())).isTrue();
        assertThat(saved.getScopes()).isEqualTo("transactions.read,health.read");
        assertThat(saved.getStatus()).isEqualTo(ApiKeyStatus.ACTIVE);
        assertThat(saved.getName()).isEqualTo("Production Key");
        assertThat(saved.getOrganization()).isSameAs(organization);
        assertThat(saved.getApiService()).isSameAs(apiService);
        assertThat(saved.getApiConsumer()).isSameAs(apiConsumer);
        assertThat(saved.getCreatedByUser()).isSameAs(user);
        assertThat(issued.apiKey()).isSameAs(saved);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_CREATE);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE);
    }

    @Test
    @DisplayName("Should reject create when scopes.manage permission is missing")
    void shouldRejectCreateWhenScopesManagePermissionMissing() {
        doNothing()
                .when(orgAuthorizationService)
                .requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_CREATE);
        doThrow(new OrganizationAccessDeniedException())
                .when(orgAuthorizationService)
                .requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE);

        assertThatThrownBy(() -> apiKeyService.create(
                organizationId,
                serviceId,
                consumerId,
                "Key",
                List.of("transactions.read"),
                null
        ))
                .isInstanceOf(OrganizationAccessDeniedException.class);

        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_CREATE);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE);
        verify(apiKeyRepository, never()).save(any(ApiKey.class));
    }

    @Test
    @DisplayName("Should reject create when consumer is not in organization")
    void shouldRejectCreateWhenConsumerNotInOrganization() {
        stubMutableService();
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.empty());
        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);

        assertThatThrownBy(() -> apiKeyService.create(
                organizationId,
                serviceId,
                consumerId,
                "Key",
                List.of("transactions.read"),
                null
        ))
                .isInstanceOf(ApiConsumerNotFoundException.class);

        verify(apiKeyRepository, never()).save(any(ApiKey.class));
    }

    @Test
    @DisplayName("Should reject create when consumer is suspended or archived")
    void shouldRejectCreateWhenConsumerNotActive() {
        stubMutableService();
        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);

        apiConsumer.setStatus(ApiConsumerStatus.SUSPENDED);
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.of(apiConsumer));

        assertThatThrownBy(() -> apiKeyService.create(
                organizationId,
                serviceId,
                consumerId,
                "Key",
                List.of("transactions.read"),
                null
        ))
                .isInstanceOf(InvalidApiKeyException.class)
                .hasMessage("API consumer is not active");

        apiConsumer.setStatus(ApiConsumerStatus.ARCHIVED);
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.of(apiConsumer));

        assertThatThrownBy(() -> apiKeyService.create(
                organizationId,
                serviceId,
                consumerId,
                "Key",
                List.of("transactions.read"),
                null
        ))
                .isInstanceOf(ApiConsumerNotFoundException.class);

        verify(apiKeyRepository, never()).save(any(ApiKey.class));
    }

    @Test
    @DisplayName("Should reject create when scopes are null, empty, or blank")
    void shouldRejectBlankScopesOnCreate() {
        stubMutableService();
        stubActiveConsumer();
        when(orgAuthorizationService.requireCurrentUser()).thenReturn(user);

        assertThatThrownBy(() -> apiKeyService.create(organizationId, serviceId, consumerId, "Key", null, null))
                .isInstanceOf(InvalidApiKeyException.class)
                .hasMessage("At least one scope is required");

        assertThatThrownBy(() -> apiKeyService.create(organizationId, serviceId, consumerId, "Key", List.of(), null))
                .isInstanceOf(InvalidApiKeyException.class)
                .hasMessage("At least one scope is required");

        assertThatThrownBy(() -> apiKeyService.create(organizationId, serviceId, consumerId, "Key", List.of("  "), null))
                .isInstanceOf(InvalidApiKeyException.class)
                .hasMessage("Scope must not be blank");

        verify(apiKeyRepository, never()).save(any(ApiKey.class));
    }

    @Test
    @DisplayName("Should authenticate a valid raw API key")
    void shouldAuthenticateValidRawKey() {
        String rawKey = "gk_live_validkey1234567890";
        ApiKey apiKey = buildActiveKey(rawKey, LocalDateTime.now().plusDays(1));

        when(apiKeyRepository.findByKeyPrefixAndStatus(rawKey.substring(0, 12), ApiKeyStatus.ACTIVE))
                .thenReturn(List.of(apiKey));

        Optional<ApiKey> result = apiKeyService.authenticate(rawKey);

        assertThat(result).containsSame(apiKey);
    }

    @Test
    @DisplayName("Should reject authentication when prefix matches but hash does not")
    void shouldRejectAuthenticationWhenHashDoesNotMatch() {
        String rawKey = "gk_live_validkey1234567890";
        ApiKey apiKey = buildActiveKey("gk_live_otherkey1234567890", LocalDateTime.now().plusDays(1));

        when(apiKeyRepository.findByKeyPrefixAndStatus(rawKey.substring(0, 12), ApiKeyStatus.ACTIVE))
                .thenReturn(List.of(apiKey));

        assertThat(apiKeyService.authenticate(rawKey)).isEmpty();
    }

    @Test
    @DisplayName("Should reject authentication when linked consumer is not active")
    void shouldRejectAuthenticationWhenConsumerNotActive() {
        String rawKey = "gk_live_suspendedkey123456789";
        ApiKey apiKey = buildActiveKey(rawKey, LocalDateTime.now().plusDays(1));

        when(apiKeyRepository.findByKeyPrefixAndStatus(rawKey.substring(0, 12), ApiKeyStatus.ACTIVE))
                .thenReturn(List.of(apiKey));

        apiConsumer.setStatus(ApiConsumerStatus.SUSPENDED);
        assertThat(apiKeyService.authenticate(rawKey)).isEmpty();

        apiConsumer.setStatus(ApiConsumerStatus.ARCHIVED);
        assertThat(apiKeyService.authenticate(rawKey)).isEmpty();
    }

    @Test
    @DisplayName("Should reject authentication for expired API keys")
    void shouldRejectExpiredApiKey() {
        String rawKey = "gk_live_expiredkey123456789";
        ApiKey apiKey = buildActiveKey(rawKey, LocalDateTime.now().minusMinutes(1));

        when(apiKeyRepository.findByKeyPrefixAndStatus(rawKey.substring(0, 12), ApiKeyStatus.ACTIVE))
                .thenReturn(List.of(apiKey));

        assertThat(apiKeyService.authenticate(rawKey)).isEmpty();
    }

    @Test
    @DisplayName("Should reject authentication when raw key is shorter than lookup prefix")
    void shouldRejectShortRawKey() {
        assertThat(apiKeyService.authenticate("gk_live_sh")).isEmpty();
        verify(apiKeyRepository, never()).findByKeyPrefixAndStatus(any(), any());
    }

    @Test
    @DisplayName("Should revoke an active API key")
    void shouldRevokeActiveApiKey() {
        UUID keyId = UUID.randomUUID();
        ApiKey apiKey = new ApiKey();
        apiKey.setId(keyId);
        apiKey.setStatus(ApiKeyStatus.ACTIVE);

        stubMutableService();
        when(apiKeyRepository.findByIdAndApiServiceId(keyId, serviceId)).thenReturn(Optional.of(apiKey));
        when(apiKeyRepository.save(apiKey)).thenAnswer(invocation -> invocation.getArgument(0));

        ApiKey revoked = apiKeyService.revoke(organizationId, serviceId, keyId);

        assertThat(revoked.getStatus()).isEqualTo(ApiKeyStatus.REVOKED);
        verify(apiKeyRepository).save(apiKey);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_REVOKE);
    }

    @Test
    @DisplayName("Should treat revoke as no-op when API key is already revoked")
    void shouldNoOpWhenRevokingAlreadyRevokedKey() {
        UUID keyId = UUID.randomUUID();
        ApiKey apiKey = new ApiKey();
        apiKey.setId(keyId);
        apiKey.setStatus(ApiKeyStatus.REVOKED);

        stubMutableService();
        when(apiKeyRepository.findByIdAndApiServiceId(keyId, serviceId)).thenReturn(Optional.of(apiKey));
        when(apiKeyRepository.save(apiKey)).thenAnswer(invocation -> invocation.getArgument(0));

        ApiKey revoked = apiKeyService.revoke(organizationId, serviceId, keyId);

        assertThat(revoked.getStatus()).isEqualTo(ApiKeyStatus.REVOKED);
    }

    @Test
    @DisplayName("Should reject reactivating a revoked API key")
    void shouldRejectReactivatingRevokedApiKey() {
        UUID keyId = UUID.randomUUID();
        ApiKey apiKey = new ApiKey();
        apiKey.setId(keyId);
        apiKey.setStatus(ApiKeyStatus.REVOKED);

        stubMutableService();
        when(apiKeyRepository.findByIdAndApiServiceId(keyId, serviceId)).thenReturn(Optional.of(apiKey));

        assertThatThrownBy(() -> apiKeyService.updateStatus(
                organizationId,
                serviceId,
                keyId,
                ApiKeyStatus.ACTIVE
        ))
                .isInstanceOf(InvalidApiKeyStatusTransitionException.class)
                .hasMessage("Invalid API key status transition from REVOKED to ACTIVE");

        verify(apiKeyRepository, never()).save(any(ApiKey.class));
    }

    @Test
    @DisplayName("Should update API key scopes with normalization")
    void shouldUpdateScopes() {
        UUID keyId = UUID.randomUUID();
        ApiKey apiKey = new ApiKey();
        apiKey.setId(keyId);
        apiKey.setStatus(ApiKeyStatus.ACTIVE);
        apiKey.setScopes("api.read");

        stubMutableService();
        when(apiKeyRepository.findByIdAndApiServiceId(keyId, serviceId)).thenReturn(Optional.of(apiKey));
        when(apiKeyRepository.save(apiKey)).thenAnswer(invocation -> invocation.getArgument(0));

        ApiKey updated = apiKeyService.updateScopes(
                organizationId,
                serviceId,
                keyId,
                List.of(" transactions.read ", "transactions.write", "transactions.read")
        );

        assertThat(updated.getScopes()).isEqualTo("transactions.read,transactions.write");
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE);
        verify(apiKeyRepository).save(apiKey);
    }

    @Test
    @DisplayName("Should reject scope update when scopes.manage permission is missing")
    void shouldRejectUpdateScopesWhenScopesManagePermissionMissing() {
        UUID keyId = UUID.randomUUID();
        doThrow(new OrganizationAccessDeniedException())
                .when(orgAuthorizationService)
                .requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE);

        assertThatThrownBy(() -> apiKeyService.updateScopes(
                organizationId,
                serviceId,
                keyId,
                List.of("transactions.read")
        ))
                .isInstanceOf(OrganizationAccessDeniedException.class);

        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE);
        verify(apiKeyRepository, never()).save(any(ApiKey.class));
    }

    @Test
    @DisplayName("Should reject scope update for a revoked API key")
    void shouldRejectUpdateScopesForRevokedKey() {
        UUID keyId = UUID.randomUUID();
        ApiKey apiKey = new ApiKey();
        apiKey.setId(keyId);
        apiKey.setStatus(ApiKeyStatus.REVOKED);

        stubMutableService();
        when(apiKeyRepository.findByIdAndApiServiceId(keyId, serviceId)).thenReturn(Optional.of(apiKey));

        assertThatThrownBy(() -> apiKeyService.updateScopes(
                organizationId,
                serviceId,
                keyId,
                List.of("transactions.read")
        ))
                .isInstanceOf(InvalidApiKeyException.class)
                .hasMessage("Cannot update scopes for a revoked API key");

        verify(apiKeyRepository, never()).save(any(ApiKey.class));
    }

    @Test
    @DisplayName("Should reject scope update when scopes are null, empty, or blank")
    void shouldRejectBlankScopesOnUpdate() {
        UUID keyId = UUID.randomUUID();
        ApiKey apiKey = new ApiKey();
        apiKey.setId(keyId);
        apiKey.setStatus(ApiKeyStatus.ACTIVE);

        stubMutableService();
        when(apiKeyRepository.findByIdAndApiServiceId(keyId, serviceId)).thenReturn(Optional.of(apiKey));

        assertThatThrownBy(() -> apiKeyService.updateScopes(organizationId, serviceId, keyId, null))
                .isInstanceOf(InvalidApiKeyException.class)
                .hasMessage("At least one scope is required");

        assertThatThrownBy(() -> apiKeyService.updateScopes(organizationId, serviceId, keyId, List.of()))
                .isInstanceOf(InvalidApiKeyException.class)
                .hasMessage("At least one scope is required");

        assertThatThrownBy(() -> apiKeyService.updateScopes(organizationId, serviceId, keyId, List.of("  ")))
                .isInstanceOf(InvalidApiKeyException.class)
                .hasMessage("Scope must not be blank");

        verify(apiKeyRepository, never()).save(any(ApiKey.class));
    }

    @Test
    @DisplayName("Should record usage timestamp when principal is a UUID")
    void shouldRecordUsageForUuidPrincipal() {
        UUID keyId = UUID.randomUUID();
        ApiKey apiKey = new ApiKey();
        apiKey.setId(keyId);
        apiKey.setLastUsedAt(null);

        when(apiKeyRepository.findById(keyId)).thenReturn(Optional.of(apiKey));
        when(apiKeyRepository.save(apiKey)).thenAnswer(invocation -> invocation.getArgument(0));

        apiKeyService.recordUsage(keyId);

        assertThat(apiKey.getLastUsedAt()).isNotNull();
        verify(apiKeyRepository).save(apiKey);
    }

    @Test
    @DisplayName("Should ignore recordUsage when principal is not a UUID")
    void shouldIgnoreRecordUsageForNonUuidPrincipal() {
        apiKeyService.recordUsage("not-a-uuid");

        verify(apiKeyRepository, never()).findById(any());
        verify(apiKeyRepository, never()).save(any(ApiKey.class));
    }

    @Test
    @DisplayName("Should list API keys filtered by consumer id")
    void shouldListApiKeysFilteredByConsumerId() {
        UUID keyId = UUID.randomUUID();
        ApiKey apiKey = new ApiKey();
        apiKey.setId(keyId);
        apiKey.setApiConsumer(apiConsumer);

        Pageable pageable = Pageable.unpaged();
        Page<ApiKey> page = new PageImpl<>(List.of(apiKey));
        ApiKeyResponse response = new ApiKeyResponse(
                keyId,
                consumerId,
                "Mobile App",
                "Production Key",
                "gk_live_abc1",
                List.of("transactions.read"),
                ApiKeyStatus.ACTIVE,
                null,
                null,
                null,
                null
        );

        when(apiServiceRepository.findByIdAndOrganizationId(serviceId, organizationId))
                .thenReturn(Optional.of(apiService));
        when(apiKeyRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(apiKeyMapper.toApiKeyResponses(page.getContent())).thenReturn(List.of(response));

        var result = apiKeyService.list(
                organizationId,
                serviceId,
                pageable,
                null,
                consumerId,
                null,
                null,
                null
        );

        assertThat(result.items()).containsExactly(response);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_KEYS_VIEW);
    }

    private void stubMutableService() {
        when(apiServiceRepository.findByIdAndOrganizationId(serviceId, organizationId))
                .thenReturn(Optional.of(apiService));
    }

    private void stubActiveConsumer() {
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.of(apiConsumer));
    }

    private ApiKey buildActiveKey(String rawKey, LocalDateTime expiresAt) {
        ApiKey apiKey = new ApiKey();
        apiKey.setId(UUID.randomUUID());
        apiKey.setKeyPrefix(rawKey.substring(0, 12));
        apiKey.setKeyHash(passwordEncoder.encode(rawKey));
        apiKey.setStatus(ApiKeyStatus.ACTIVE);
        apiKey.setExpiresAt(expiresAt);
        apiKey.setApiConsumer(apiConsumer);
        return apiKey;
    }
}
