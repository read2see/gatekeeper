package com.ga.gatekeeper.repository.analytics.projection;

public record AnalyticsOverviewProjection(
        long totalRequests,
        long successfulRequests,
        long failedRequests,
        double averageResponseTimeMs,
        long rateLimitedRequestCount,
        long uniqueConsumers,
        long uniqueApiKeys
) {
}
