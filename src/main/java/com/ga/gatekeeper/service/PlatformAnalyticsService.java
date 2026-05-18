package com.ga.gatekeeper.service;

import com.ga.gatekeeper.analytics.AnalyticsFilterCriteria;
import com.ga.gatekeeper.analytics.AnalyticsQuerySupport;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsApiKeyBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsBreakdownResponse;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsConsumerBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsOrganizationBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsOverviewResponse;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsPathBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsServiceBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsStatusCodeBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsTimeSeriesPoint;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsTimeSeriesResponse;
import com.ga.gatekeeper.model.AnalyticsTimeBucket;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.repository.analytics.UsageLogAnalyticsRepository;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsOverviewProjection;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class PlatformAnalyticsService {

    private final PermissionService permissionService;
    private final UsageLogAnalyticsRepository analyticsRepository;

    public PlatformAnalyticsService(
            PermissionService permissionService,
            UsageLogAnalyticsRepository analyticsRepository
    ) {
        this.permissionService = permissionService;
        this.analyticsRepository = analyticsRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsOverviewResponse getOverview(
            Authentication auth,
            UUID organizationId,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        permissionService.requirePlatformPermission(auth, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        AnalyticsFilterCriteria criteria = resolveCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );

        AnalyticsOverviewProjection overview = analyticsRepository.getOverview(criteria);

        return new AnalyticsOverviewResponse(
                overview.totalRequests(),
                overview.successfulRequests(),
                overview.failedRequests(),
                computeErrorRate(overview.totalRequests(), overview.failedRequests()),
                overview.averageResponseTimeMs(),
                overview.rateLimitedRequestCount(),
                overview.uniqueConsumers(),
                overview.uniqueApiKeys()
        );
    }

    @Transactional(readOnly = true)
    public AnalyticsTimeSeriesResponse getTimeSeries(
            Authentication auth,
            UUID organizationId,
            AnalyticsTimeBucket bucket,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        permissionService.requirePlatformPermission(auth, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        AnalyticsFilterCriteria criteria = resolveCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );

        List<AnalyticsTimeSeriesPoint> points = analyticsRepository.getTimeSeries(criteria, bucket).stream()
                .map(point -> new AnalyticsTimeSeriesPoint(
                        point.bucketStart(),
                        point.requestCount(),
                        point.averageResponseTimeMs(),
                        point.errorCount(),
                        point.rateLimitedCount()
                ))
                .toList();

        return new AnalyticsTimeSeriesResponse(bucket, points);
    }

    @Transactional(readOnly = true)
    public AnalyticsBreakdownResponse<AnalyticsOrganizationBreakdownItem> getOrganizationBreakdown(
            Authentication auth,
            UUID organizationId,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        permissionService.requirePlatformPermission(auth, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        AnalyticsFilterCriteria criteria = resolveCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );

        List<AnalyticsOrganizationBreakdownItem> items = analyticsRepository.getOrganizationBreakdown(criteria).stream()
                .map(row -> new AnalyticsOrganizationBreakdownItem(
                        row.organizationId(),
                        row.organizationName(),
                        row.requestCount(),
                        row.failedRequestCount(),
                        row.averageResponseTimeMs(),
                        row.rateLimitedCount()
                ))
                .toList();

        return new AnalyticsBreakdownResponse<>(items);
    }

    @Transactional(readOnly = true)
    public AnalyticsBreakdownResponse<AnalyticsServiceBreakdownItem> getServiceBreakdown(
            Authentication auth,
            UUID organizationId,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        permissionService.requirePlatformPermission(auth, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        AnalyticsFilterCriteria criteria = resolveCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );

        List<AnalyticsServiceBreakdownItem> items = analyticsRepository.getServiceBreakdown(criteria).stream()
                .map(row -> new AnalyticsServiceBreakdownItem(
                        row.serviceId(),
                        row.serviceName(),
                        row.requestCount(),
                        row.failedRequestCount(),
                        row.averageResponseTimeMs(),
                        row.rateLimitedCount()
                ))
                .toList();

        return new AnalyticsBreakdownResponse<>(items);
    }

    @Transactional(readOnly = true)
    public AnalyticsBreakdownResponse<AnalyticsConsumerBreakdownItem> getConsumerBreakdown(
            Authentication auth,
            UUID organizationId,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        permissionService.requirePlatformPermission(auth, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        AnalyticsFilterCriteria criteria = resolveCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );

        List<AnalyticsConsumerBreakdownItem> items = analyticsRepository.getConsumerBreakdown(criteria).stream()
                .map(row -> new AnalyticsConsumerBreakdownItem(
                        row.consumerId(),
                        row.consumerName(),
                        row.requestCount(),
                        row.failedRequestCount(),
                        row.averageResponseTimeMs(),
                        row.rateLimitedCount()
                ))
                .toList();

        return new AnalyticsBreakdownResponse<>(items);
    }

    @Transactional(readOnly = true)
    public AnalyticsBreakdownResponse<AnalyticsApiKeyBreakdownItem> getApiKeyBreakdown(
            Authentication auth,
            UUID organizationId,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        permissionService.requirePlatformPermission(auth, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        AnalyticsFilterCriteria criteria = resolveCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );

        List<AnalyticsApiKeyBreakdownItem> items = analyticsRepository.getApiKeyBreakdown(criteria).stream()
                .map(row -> new AnalyticsApiKeyBreakdownItem(
                        row.apiKeyId(),
                        row.apiKeyName(),
                        row.requestCount(),
                        row.failedRequestCount(),
                        row.averageResponseTimeMs(),
                        row.rateLimitedCount()
                ))
                .toList();

        return new AnalyticsBreakdownResponse<>(items);
    }

    @Transactional(readOnly = true)
    public AnalyticsBreakdownResponse<AnalyticsStatusCodeBreakdownItem> getStatusCodeBreakdown(
            Authentication auth,
            UUID organizationId,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        permissionService.requirePlatformPermission(auth, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        AnalyticsFilterCriteria criteria = resolveCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );

        List<AnalyticsStatusCodeBreakdownItem> items = analyticsRepository.getStatusCodeBreakdown(criteria).stream()
                .map(row -> new AnalyticsStatusCodeBreakdownItem(
                        row.statusCode(),
                        row.requestCount(),
                        row.failedRequestCount(),
                        row.averageResponseTimeMs(),
                        row.rateLimitedCount()
                ))
                .toList();

        return new AnalyticsBreakdownResponse<>(items);
    }

    @Transactional(readOnly = true)
    public AnalyticsBreakdownResponse<AnalyticsPathBreakdownItem> getTopPaths(
            Authentication auth,
            UUID organizationId,
            Integer limit,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        permissionService.requirePlatformPermission(auth, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        AnalyticsFilterCriteria criteria = resolveCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );

        int resolvedLimit = AnalyticsQuerySupport.resolveLimit(limit);

        List<AnalyticsPathBreakdownItem> items = analyticsRepository.getTopPaths(criteria, resolvedLimit).stream()
                .map(row -> new AnalyticsPathBreakdownItem(
                        row.path(),
                        row.requestCount(),
                        row.averageResponseTimeMs()
                ))
                .toList();

        return new AnalyticsBreakdownResponse<>(items);
    }

    @Transactional(readOnly = true)
    public AnalyticsBreakdownResponse<AnalyticsPathBreakdownItem> getSlowestPaths(
            Authentication auth,
            UUID organizationId,
            Integer limit,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        permissionService.requirePlatformPermission(auth, PermissionCodes.PLATFORM_ANALYTICS_VIEW);

        AnalyticsFilterCriteria criteria = resolveCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );

        int resolvedLimit = AnalyticsQuerySupport.resolveLimit(limit);

        List<AnalyticsPathBreakdownItem> items = analyticsRepository.getSlowestPaths(criteria, resolvedLimit).stream()
                .map(row -> new AnalyticsPathBreakdownItem(
                        row.path(),
                        row.requestCount(),
                        row.averageResponseTimeMs()
                ))
                .toList();

        return new AnalyticsBreakdownResponse<>(items);
    }

    private AnalyticsFilterCriteria resolveCriteria(
            UUID organizationId,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        return AnalyticsQuerySupport.buildPlatformFilterCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );
    }

    private static double computeErrorRate(long totalRequests, long failedRequests) {
        if (totalRequests == 0) {
            return 0.0;
        }

        return (double) failedRequests / totalRequests;
    }
}
