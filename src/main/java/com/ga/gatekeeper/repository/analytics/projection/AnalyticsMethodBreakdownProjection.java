package com.ga.gatekeeper.repository.analytics.projection;

import com.ga.gatekeeper.model.HttpMethod;

public record AnalyticsMethodBreakdownProjection(
        HttpMethod method,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
