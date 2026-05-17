package com.ga.gatekeeper.dto.response.analytics;

import com.ga.gatekeeper.model.HttpMethod;

public record AnalyticsMethodBreakdownItem(
        HttpMethod method,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
