package com.ga.gatekeeper.repository.analytics.projection;

public record AnalyticsStatusCodeBreakdownProjection(
        int statusCode,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
