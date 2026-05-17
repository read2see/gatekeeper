package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsApiKeyBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsBreakdownResponse;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsConsumerBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsMethodBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsOverviewResponse;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsPathBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsServiceBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsStatusCodeBreakdownItem;
import com.ga.gatekeeper.dto.response.analytics.AnalyticsTimeSeriesResponse;
import com.ga.gatekeeper.model.AnalyticsTimeBucket;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.service.AnalyticsService;
import com.ga.gatekeeper.util.Responses;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/organizations/{organizationId}/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    public ApiResponse<AnalyticsOverviewResponse> getOverview(
            @PathVariable UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(analyticsService.getOverview(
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
    public ApiResponse<AnalyticsTimeSeriesResponse> getTimeSeries(
            @PathVariable UUID organizationId,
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
        return Responses.ok(analyticsService.getTimeSeries(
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

    @GetMapping("/breakdown/services")
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsServiceBreakdownItem>> getServiceBreakdown(
            @PathVariable UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(analyticsService.getServiceBreakdown(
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
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsConsumerBreakdownItem>> getConsumerBreakdown(
            @PathVariable UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(analyticsService.getConsumerBreakdown(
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
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsApiKeyBreakdownItem>> getApiKeyBreakdown(
            @PathVariable UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(analyticsService.getApiKeyBreakdown(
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

    @GetMapping("/breakdown/methods")
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsMethodBreakdownItem>> getMethodBreakdown(
            @PathVariable UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(analyticsService.getMethodBreakdown(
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
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsStatusCodeBreakdownItem>> getStatusCodeBreakdown(
            @PathVariable UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo
    ) {
        return Responses.ok(analyticsService.getStatusCodeBreakdown(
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
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsPathBreakdownItem>> getTopPaths(
            @PathVariable UUID organizationId,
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
        return Responses.ok(analyticsService.getTopPaths(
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
    public ApiResponse<AnalyticsBreakdownResponse<AnalyticsPathBreakdownItem>> getSlowestPaths(
            @PathVariable UUID organizationId,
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
        return Responses.ok(analyticsService.getSlowestPaths(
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
