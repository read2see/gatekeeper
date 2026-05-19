package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.ApiConsumerMapper;
import com.ga.gatekeeper.dto.response.consumer.ApiConsumerSummaryResponse;
import com.ga.gatekeeper.exception.ApiConsumerNotFoundException;
import com.ga.gatekeeper.exception.InvalidConsumerStatusTransitionException;
import com.ga.gatekeeper.exception.OrganizationNotFoundException;
import com.ga.gatekeeper.model.ApiConsumer;
import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiConsumerType;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.repository.ApiConsumerRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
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

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiConsumerServiceTest {

    @Mock
    private OrgAuthorizationService orgAuthorizationService;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private ApiConsumerRepository apiConsumerRepository;

    @Mock
    private ApiConsumerMapper apiConsumerMapper;

    private ApiConsumerService apiConsumerService;

    private UUID organizationId;
    private UUID consumerId;
    private Organization organization;
    private ApiConsumer apiConsumer;

    @BeforeEach
    void setUp() {
        apiConsumerService = new ApiConsumerService(
                orgAuthorizationService,
                organizationRepository,
                apiConsumerRepository,
                apiConsumerMapper
        );

        organizationId = UUID.randomUUID();
        consumerId = UUID.randomUUID();

        organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Acme Corp");
        organization.setSlug("acme");

        apiConsumer = new ApiConsumer();
        apiConsumer.setId(consumerId);
        apiConsumer.setOrganization(organization);
        apiConsumer.setName("Mobile App");
        apiConsumer.setType(ApiConsumerType.INTERNAL);
        apiConsumer.setStatus(ApiConsumerStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should create consumer with ACTIVE status")
    void shouldCreateConsumer() {
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(apiConsumerRepository.save(any(ApiConsumer.class))).thenAnswer(invocation -> {
            ApiConsumer saved = invocation.getArgument(0);
            saved.setId(consumerId);
            return saved;
        });

        ApiConsumer created = apiConsumerService.create(organizationId, "Mobile App", ApiConsumerType.INTERNAL);

        ArgumentCaptor<ApiConsumer> captor = ArgumentCaptor.forClass(ApiConsumer.class);
        verify(apiConsumerRepository).save(captor.capture());

        ApiConsumer saved = captor.getValue();
        assertThat(saved.getOrganization()).isSameAs(organization);
        assertThat(saved.getName()).isEqualTo("Mobile App");
        assertThat(saved.getType()).isEqualTo(ApiConsumerType.INTERNAL);
        assertThat(saved.getStatus()).isEqualTo(ApiConsumerStatus.ACTIVE);
        assertThat(created).isSameAs(saved);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_CONSUMERS_CREATE);
    }

    @Test
    @DisplayName("Should throw when organization does not exist on create")
    void shouldThrowWhenOrganizationMissingOnCreate() {
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> apiConsumerService.create(organizationId, "Mobile App", ApiConsumerType.INTERNAL))
                .isInstanceOf(OrganizationNotFoundException.class);

        verify(apiConsumerRepository, never()).save(any(ApiConsumer.class));
    }

    @Test
    @DisplayName("Should list consumers for organization members")
    void shouldListConsumers() {
        Pageable pageable = Pageable.unpaged();
        Page<ApiConsumer> page = new PageImpl<>(List.of(apiConsumer));
        ApiConsumerSummaryResponse summary = new ApiConsumerSummaryResponse(
                consumerId,
                "Mobile App",
                ApiConsumerType.INTERNAL,
                ApiConsumerStatus.ACTIVE
        );

        when(apiConsumerRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(apiConsumerMapper.toApiConsumerSummaryResponse(apiConsumer)).thenReturn(summary);

        var result = apiConsumerService.list(
                organizationId,
                pageable,
                null,
                null,
                null,
                null,
                false,
                null
        );

        assertThat(result.items()).containsExactly(summary);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_CONSUMERS_VIEW);
    }

    @Test
    @DisplayName("Should get visible consumer by id")
    void shouldGetConsumer() {
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.of(apiConsumer));

        ApiConsumer result = apiConsumerService.get(organizationId, consumerId);

        assertThat(result).isSameAs(apiConsumer);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_CONSUMERS_VIEW);
    }

    @Test
    @DisplayName("Should get archived consumer by id")
    void shouldGetArchivedConsumer() {
        apiConsumer.setStatus(ApiConsumerStatus.ARCHIVED);
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.of(apiConsumer));

        ApiConsumer result = apiConsumerService.get(organizationId, consumerId);

        assertThat(result).isSameAs(apiConsumer);
        assertThat(result.getStatus()).isEqualTo(ApiConsumerStatus.ARCHIVED);
    }

    @Test
    @DisplayName("Should throw when consumer is not in organization")
    void shouldThrowWhenConsumerNotInOrganization() {
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> apiConsumerService.get(organizationId, consumerId))
                .isInstanceOf(ApiConsumerNotFoundException.class);
    }

    @Test
    @DisplayName("Should update consumer name and type")
    void shouldUpdateConsumer() {
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.of(apiConsumer));
        when(apiConsumerRepository.save(apiConsumer)).thenAnswer(invocation -> invocation.getArgument(0));

        ApiConsumer updated = apiConsumerService.update(
                organizationId,
                consumerId,
                "Partner Portal",
                ApiConsumerType.PARTNER
        );

        assertThat(updated.getName()).isEqualTo("Partner Portal");
        assertThat(updated.getType()).isEqualTo(ApiConsumerType.PARTNER);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_CONSUMERS_UPDATE);
    }

    @Test
    @DisplayName("Should update archived consumer name and type")
    void shouldUpdateArchivedConsumer() {
        apiConsumer.setStatus(ApiConsumerStatus.ARCHIVED);
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.of(apiConsumer));
        when(apiConsumerRepository.save(apiConsumer)).thenAnswer(invocation -> invocation.getArgument(0));

        ApiConsumer updated = apiConsumerService.update(
                organizationId,
                consumerId,
                "Archived Partner Portal",
                ApiConsumerType.PARTNER
        );

        assertThat(updated.getName()).isEqualTo("Archived Partner Portal");
        assertThat(updated.getType()).isEqualTo(ApiConsumerType.PARTNER);
        assertThat(updated.getStatus()).isEqualTo(ApiConsumerStatus.ARCHIVED);
    }

    @Test
    @DisplayName("Should support ACTIVE and SUSPENDED status transitions")
    void shouldHandleStatusTransitions() {
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.of(apiConsumer));
        when(apiConsumerRepository.save(apiConsumer)).thenAnswer(invocation -> invocation.getArgument(0));

        apiConsumerService.updateStatus(organizationId, consumerId, ApiConsumerStatus.SUSPENDED);
        assertThat(apiConsumer.getStatus()).isEqualTo(ApiConsumerStatus.SUSPENDED);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_CONSUMERS_UPDATE);

        apiConsumerService.updateStatus(organizationId, consumerId, ApiConsumerStatus.ACTIVE);
        assertThat(apiConsumer.getStatus()).isEqualTo(ApiConsumerStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should soft delete consumer by archiving")
    void shouldSoftDeleteConsumer() {
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.of(apiConsumer));
        when(apiConsumerRepository.save(apiConsumer)).thenAnswer(invocation -> invocation.getArgument(0));

        ApiConsumer deleted = apiConsumerService.delete(organizationId, consumerId);

        assertThat(deleted.getStatus()).isEqualTo(ApiConsumerStatus.ARCHIVED);
        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_API_CONSUMERS_DEACTIVATE);
    }

    @Test
    @DisplayName("Should reject invalid status transition")
    void shouldRejectInvalidStatusTransition() {
        when(apiConsumerRepository.findByIdAndOrganizationId(consumerId, organizationId))
                .thenReturn(Optional.of(apiConsumer));

        assertThatThrownBy(() -> apiConsumerService.updateStatus(
                organizationId,
                consumerId,
                ApiConsumerStatus.ACTIVE
        ))
                .isInstanceOf(InvalidConsumerStatusTransitionException.class)
                .hasMessage("Invalid consumer status transition from ACTIVE to ACTIVE");

        verify(apiConsumerRepository, never()).save(any(ApiConsumer.class));
    }
}
