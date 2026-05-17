package com.ga.gatekeeper.dto.response.analytics;

public record AnalyticsOverviewResponse(
        long totalRequests,
        long successfulRequests,
        long failedRequests,
        double errorRate,
        double averageResponseTimeMs,
        long rateLimitedRequestCount,
        long uniqueConsumers,
        long uniqueApiKeys
) {
}
