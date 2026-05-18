package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsApiKeyBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsBreakdownResponse;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsConsumerBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsOrganizationBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsOverviewResponse;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsPathBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsServiceBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsStatusCodeBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsTimeSeriesResponse;
import com.ga.gatekeeper.model.AnalyticsTimeBucket;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.service.PlatformAnalyticsService;
import com.ga.gatekeeper.util.Responses;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/analytics")
public class AdminAnalyticsController {

    private final PlatformAnalyticsService platformAnalyticsService;

    public AdminAnalyticsController(PlatformAnalyticsService platformAnalyticsService) {
        this.platformAnalyticsService = platformAnalyticsService;
    }

    @GetMapping("/overview")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.analytics.view')")
    public ApiResponse<AnalyticsOverviewResponse> getOverview(
            Authentication authentication,
            @RequestParam(required = false, name = "organization_id") UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(platformAnalyticsService.getOverview(
                authentication,
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        ));
    }

    @GetMapping("/timeseries")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.analytics.view')")
    public ApiResponse<AnalyticsTimeSeriesResponse> getTimeSeries(
            Authentication authentication,
            @RequestParam(required = false, name = "organization_id") UUID organizationId,
            @RequestParam AnalyticsTimeBucket bucket,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(platformAnalyticsService.getTimeSeries(
                authentication,
                organizationId,
                bucket,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        ));
    }

    @GetMapping("/breakdown/organizations")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.analytics.view')")
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsOrganizationBreakdownItem>> getOrganizationBreakdown(
            Authentication authentication,
            @RequestParam(required = false, name = "organization_id") UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(platformAnalyticsService.getOrganizationBreakdown(
                authentication,
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        ));
    }

    @GetMapping("/breakdown/services")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.analytics.view')")
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsServiceBreakdownItem>> getServiceBreakdown(
            Authentication authentication,
            @RequestParam(required = false, name = "organization_id") UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(platformAnalyticsService.getServiceBreakdown(
                authentication,
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        ));
    }

    @GetMapping("/breakdown/consumers")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.analytics.view')")
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsConsumerBreakdownItem>> getConsumerBreakdown(
            Authentication authentication,
            @RequestParam(required = false, name = "organization_id") UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(platformAnalyticsService.getConsumerBreakdown(
                authentication,
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        ));
    }

    @GetMapping("/breakdown/api-keys")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.analytics.view')")
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsApiKeyBreakdownItem>> getApiKeyBreakdown(
            Authentication authentication,
            @RequestParam(required = false, name = "organization_id") UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(platformAnalyticsService.getApiKeyBreakdown(
                authentication,
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        ));
    }

    @GetMapping("/breakdown/status-codes")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.analytics.view')")
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsStatusCodeBreakdownItem>> getStatusCodeBreakdown(
            Authentication authentication,
            @RequestParam(required = false, name = "organization_id") UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(platformAnalyticsService.getStatusCodeBreakdown(
                authentication,
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        ));
    }

    @GetMapping("/breakdown/top-paths")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.analytics.view')")
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsPathBreakdownItem>> getTopPaths(
            Authentication authentication,
            @RequestParam(required = false, name = "organization_id") UUID organizationId,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(platformAnalyticsService.getTopPaths(
                authentication,
                organizationId,
                limit,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        ));
    }

    @GetMapping("/breakdown/slowest-paths")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.analytics.view')")
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsPathBreakdownItem>> getSlowestPaths(
            Authentication authentication,
            @RequestParam(required = false, name = "organization_id") UUID organizationId,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(platformAnalyticsService.getSlowestPaths(
                authentication,
                organizationId,
                limit,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        ));
    }
}
