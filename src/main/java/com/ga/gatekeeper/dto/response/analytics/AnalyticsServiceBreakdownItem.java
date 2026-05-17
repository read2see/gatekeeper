package com.ga.gatekeeper.dto.response.analytics;

import java.util.UUID;

public record AnalyticsServiceBreakdownItem(
        UUID serviceId,
        String serviceName,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
