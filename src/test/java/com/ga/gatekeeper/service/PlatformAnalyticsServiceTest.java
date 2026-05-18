package com.ga.gatekeeper.service;

import com.ga.gatekeeper.analytics.AnalyticsFilterCriteria;
import com.ga.gatekeeper.analytics.AnalyticsQuerySupport;
import com.ga.gatekeeper.exception.InvalidAnalyticsQueryException;
import com.ga.gatekeeper.model.AnalyticsTimeBucket;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.repository.analytics.UsageLogAnalyticsRepository;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsBreakdownResponse;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsOrganizationBreakdownItem;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsOrganizationBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsOverviewProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsTimeSeriesPointProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlatformAnalyticsServiceTest {

    @Mock
    private PermissionService permissionService;

    @Mock
    private UsageLogAnalyticsRepository analyticsRepository;

    @Mock
    private Authentication authentication;

    private PlatformAnalyticsService platformAnalyticsService;

    private UUID organizationId;
    private UUID serviceId;
    private UUID consumerId;
    private UUID apiKeyId;

    @BeforeEach
    void setUp() {
        platformAnalyticsService = new PlatformAnalyticsService(permissionService, analyticsRepository);

        organizationId = UUID.randomUUID();
        serviceId = UUID.randomUUID();
        consumerId = UUID.randomUUID();
        apiKeyId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Should require platform analytics permission for overview")
    void shouldRequirePlatformAnalyticsPermissionForOverview() {
        when(analyticsRepository.getOverview(any())).thenReturn(sampleOverview());

        platformAnalyticsService.getOverview(
                authentication,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        verify(permissionService).requirePlatformPermission(authentication, PermissionCodes.PLATFORM_ANALYTICS_VIEW);
        verify(analyticsRepository).getOverview(any(AnalyticsFilterCriteria.class));
    }

    @Test
    @DisplayName("Should allow null organization id for cross-tenant overview")
    void shouldAllowNullOrganizationIdForOverview() {
        when(analyticsRepository.getOverview(any())).thenReturn(sampleOverview());

        platformAnalyticsService.getOverview(
                authentication,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        ArgumentCaptor<AnalyticsFilterCriteria> captor = ArgumentCaptor.forClass(AnalyticsFilterCriteria.class);
        verify(analyticsRepository).getOverview(captor.capture());
        assertThat(captor.getValue().organizationId()).isNull();
    }

    @Test
    @DisplayName("Should pass organization filter when provided")
    void shouldPassOrganizationFilterWhenProvided() {
        when(analyticsRepository.getOverview(any())).thenReturn(sampleOverview());

        platformAnalyticsService.getOverview(
                authentication,
                organizationId,
                null,
                null,
                serviceId,
                consumerId,
                apiKeyId,
                HttpMethod.GET,
                200,
                false
        );

        ArgumentCaptor<AnalyticsFilterCriteria> captor = ArgumentCaptor.forClass(AnalyticsFilterCriteria.class);
        verify(analyticsRepository).getOverview(captor.capture());

        AnalyticsFilterCriteria criteria = captor.getValue();
        assertThat(criteria.organizationId()).isEqualTo(organizationId);
        assertThat(criteria.serviceId()).isEqualTo(serviceId);
        assertThat(criteria.consumerId()).isEqualTo(consumerId);
        assertThat(criteria.apiKeyId()).isEqualTo(apiKeyId);
        assertThat(criteria.method()).isEqualTo(HttpMethod.GET);
        assertThat(criteria.statusCode()).isEqualTo(200);
        assertThat(criteria.rateLimited()).isFalse();
    }

    @Test
    @DisplayName("Should default date range to last 30 days")
    void shouldDefaultDateRangeToLast30Days() {
        when(analyticsRepository.getOverview(any())).thenReturn(sampleOverview());

        LocalDateTime beforeCall = LocalDateTime.now();

        platformAnalyticsService.getOverview(
                authentication,
                organizationId,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        ArgumentCaptor<AnalyticsFilterCriteria> captor = ArgumentCaptor.forClass(AnalyticsFilterCriteria.class);
        verify(analyticsRepository).getOverview(captor.capture());

        AnalyticsFilterCriteria criteria = captor.getValue();
        assertThat(criteria.createdFrom()).isCloseTo(
                beforeCall.minusDays(AnalyticsQuerySupport.DEFAULT_DATE_RANGE_DAYS),
                within(2, java.time.temporal.ChronoUnit.SECONDS)
        );
        assertThat(criteria.createdTo()).isCloseTo(beforeCall, within(2, java.time.temporal.ChronoUnit.SECONDS));
    }

    @Test
    @DisplayName("Should reject invalid date range")
    void shouldRejectInvalidDateRange() {
        LocalDateTime createdFrom = LocalDateTime.now();
        LocalDateTime createdTo = LocalDateTime.now().minusDays(1);

        assertThatThrownBy(() -> platformAnalyticsService.getOverview(
                authentication,
                organizationId,
                createdFrom,
                createdTo,
                null,
                null,
                null,
                null,
                null,
                null
        ))
                .isInstanceOf(InvalidAnalyticsQueryException.class)
                .hasMessage("created_from must not be after created_to");

        verify(analyticsRepository, never()).getOverview(any());
    }

    @Test
    @DisplayName("Should compute error rate safely when total is zero")
    void shouldComputeErrorRateSafely() {
        when(analyticsRepository.getOverview(any())).thenReturn(new AnalyticsOverviewProjection(
                0,
                0,
                0,
                0.0,
                0,
                0,
                0
        ));

        var result = platformAnalyticsService.getOverview(
                authentication,
                organizationId,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        assertThat(result.errorRate()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Should propagate access denied from permission check on overview")
    void shouldPropagateAccessDeniedOnOverview() {
        doThrow(new AccessDeniedException("Access is denied"))
                .when(permissionService)
                .requirePlatformPermission(authentication, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        assertThatThrownBy(() -> platformAnalyticsService.getOverview(
                authentication,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        )).isInstanceOf(AccessDeniedException.class);

        verify(analyticsRepository, never()).getOverview(any());
    }

    @Test
    @DisplayName("Should require platform analytics permission for time series")
    void shouldRequirePlatformAnalyticsPermissionForTimeSeries() {
        when(analyticsRepository.getTimeSeries(any(), any())).thenReturn(List.of(
                new AnalyticsTimeSeriesPointProjection(
                        LocalDateTime.now(),
                        10,
                        50.0,
                        1,
                        0
                )
        ));

        platformAnalyticsService.getTimeSeries(
                authentication,
                null,
                AnalyticsTimeBucket.HOUR,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        verify(permissionService).requirePlatformPermission(authentication, PermissionCodes.PLATFORM_ANALYTICS_VIEW);
        verify(analyticsRepository).getTimeSeries(any(AnalyticsFilterCriteria.class), eq(AnalyticsTimeBucket.HOUR));
    }

    @Test
    @DisplayName("Should propagate access denied from permission check on time series")
    void shouldPropagateAccessDeniedOnTimeSeries() {
        doThrow(new AccessDeniedException("Access is denied"))
                .when(permissionService)
                .requirePlatformPermission(authentication, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        assertThatThrownBy(() -> platformAnalyticsService.getTimeSeries(
                authentication,
                null,
                AnalyticsTimeBucket.DAY,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        )).isInstanceOf(AccessDeniedException.class);

        verify(analyticsRepository, never()).getTimeSeries(any(), any());
    }

    @Test
    @DisplayName("Should require platform analytics permission for organization breakdown")
    void shouldRequirePlatformAnalyticsPermissionForOrganizationBreakdown() {
        when(analyticsRepository.getOrganizationBreakdown(any())).thenReturn(List.of(
                new AnalyticsOrganizationBreakdownProjection(
                        organizationId,
                        "Org A",
                        10,
                        1,
                        50.0,
                        0
                )
        ));

        AnalyticsBreakdownResponse<AnalyticsOrganizationBreakdownItem> result =
                platformAnalyticsService.getOrganizationBreakdown(
                        authentication,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null
                );

        verify(permissionService).requirePlatformPermission(authentication, PermissionCodes.PLATFORM_ANALYTICS_VIEW);
        verify(analyticsRepository).getOrganizationBreakdown(any(AnalyticsFilterCriteria.class));
        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).organizationId()).isEqualTo(organizationId);
        assertThat(result.items().get(0).organizationName()).isEqualTo("Org A");
    }

    @Test
    @DisplayName("Should pass organization filter to service breakdown")
    void shouldPassOrganizationFilterToServiceBreakdown() {
        when(analyticsRepository.getServiceBreakdown(any())).thenReturn(List.of());

        platformAnalyticsService.getServiceBreakdown(
                authentication,
                organizationId,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        ArgumentCaptor<AnalyticsFilterCriteria> captor = ArgumentCaptor.forClass(AnalyticsFilterCriteria.class);
        verify(analyticsRepository).getServiceBreakdown(captor.capture());
        assertThat(captor.getValue().organizationId()).isEqualTo(organizationId);
    }

    @Test
    @DisplayName("Should resolve limit for top paths breakdown")
    void shouldResolveLimitForTopPathsBreakdown() {
        when(analyticsRepository.getTopPaths(any(), eq(5))).thenReturn(List.of());

        platformAnalyticsService.getTopPaths(
                authentication,
                null,
                5,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        verify(analyticsRepository).getTopPaths(any(AnalyticsFilterCriteria.class), eq(5));
    }

    @Test
    @DisplayName("Should reject invalid path limit")
    void shouldRejectInvalidPathLimit() {
        assertThatThrownBy(() -> platformAnalyticsService.getTopPaths(
                authentication,
                null,
                0,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        ))
                .isInstanceOf(InvalidAnalyticsQueryException.class)
                .hasMessageContaining("limit must be between 1 and");

        verify(analyticsRepository, never()).getTopPaths(any(), any(Integer.class));
    }

    private static AnalyticsOverviewProjection sampleOverview() {
        return new AnalyticsOverviewProjection(
                1000,
                950,
                50,
                123.4,
                10,
                5,
                8
        );
    }
}
