package com.ga.gatekeeper.service;

import com.ga.gatekeeper.analytics.AnalyticsFilterCriteria;
import com.ga.gatekeeper.analytics.AnalyticsQuerySupport;
import com.ga.gatekeeper.exception.InvalidAnalyticsQueryException;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.repository.analytics.UsageLogAnalyticsRepository;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsOverviewProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private OrgAuthorizationService orgAuthorizationService;

    @Mock
    private UsageLogAnalyticsRepository analyticsRepository;

    private AnalyticsService analyticsService;

    private UUID organizationId;
    private UUID serviceId;
    private UUID consumerId;
    private UUID apiKeyId;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsService(orgAuthorizationService, analyticsRepository);

        organizationId = UUID.randomUUID();
        serviceId = UUID.randomUUID();
        consumerId = UUID.randomUUID();
        apiKeyId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Should require org analytics permission for overview")
    void shouldRequireOrgAnalyticsPermissionForOverview() {
        when(analyticsRepository.getOverview(any())).thenReturn(sampleOverview());

        analyticsService.getOverview(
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

        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_ANALYTICS_VIEW);
        verify(analyticsRepository).getOverview(any(AnalyticsFilterCriteria.class));
    }

    @Test
    @DisplayName("Should default date range to last 30 days")
    void shouldDefaultDateRangeToLast30Days() {
        when(analyticsRepository.getOverview(any())).thenReturn(sampleOverview());

        LocalDateTime beforeCall = LocalDateTime.now();

        analyticsService.getOverview(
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

        assertThatThrownBy(() -> analyticsService.getOverview(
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
    @DisplayName("Should reject date range exceeding max days")
    void shouldRejectRangeExceedingMaxDays() {
        LocalDateTime createdFrom = LocalDateTime.now().minusDays(AnalyticsQuerySupport.MAX_DATE_RANGE_DAYS + 1);
        LocalDateTime createdTo = LocalDateTime.now();

        assertThatThrownBy(() -> analyticsService.getOverview(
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
                .hasMessageContaining(String.valueOf(AnalyticsQuerySupport.MAX_DATE_RANGE_DAYS));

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

        var result = analyticsService.getOverview(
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
    @DisplayName("Should pass filters to repository")
    void shouldPassFiltersToRepository() {
        when(analyticsRepository.getOverview(any())).thenReturn(sampleOverview());

        LocalDateTime createdFrom = LocalDateTime.now().minusDays(7);
        LocalDateTime createdTo = LocalDateTime.now().minusDays(1);

        analyticsService.getOverview(
                organizationId,
                createdFrom,
                createdTo,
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
        assertThat(criteria.createdFrom()).isEqualTo(createdFrom);
        assertThat(criteria.createdTo()).isEqualTo(createdTo);
        assertThat(criteria.serviceId()).isEqualTo(serviceId);
        assertThat(criteria.consumerId()).isEqualTo(consumerId);
        assertThat(criteria.apiKeyId()).isEqualTo(apiKeyId);
        assertThat(criteria.method()).isEqualTo(HttpMethod.GET);
        assertThat(criteria.statusCode()).isEqualTo(200);
        assertThat(criteria.rateLimited()).isFalse();
    }

    @Test
    @DisplayName("Should validate limit bounds for path breakdowns")
    void shouldValidateLimitBounds() {
        assertThatThrownBy(() -> analyticsService.getTopPaths(
                organizationId,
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
                .hasMessageContaining("limit must be between 1 and " + AnalyticsQuerySupport.MAX_PATH_LIMIT);

        assertThatThrownBy(() -> analyticsService.getSlowestPaths(
                organizationId,
                AnalyticsQuerySupport.MAX_PATH_LIMIT + 1,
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
                .hasMessageContaining("limit must be between 1 and " + AnalyticsQuerySupport.MAX_PATH_LIMIT);

        verify(analyticsRepository, never()).getTopPaths(any(), anyInt());
        verify(analyticsRepository, never()).getSlowestPaths(any(), anyInt());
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
