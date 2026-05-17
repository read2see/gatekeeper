package com.ga.gatekeeper.repository.analytics.projection;

import java.util.UUID;

public record AnalyticsServiceBreakdownProjection(
        UUID serviceId,
        String serviceName,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
