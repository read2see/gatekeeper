package com.ga.gatekeeper.dto.response.analytics;

public record AnalyticsStatusCodeBreakdownItem(
        int statusCode,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
