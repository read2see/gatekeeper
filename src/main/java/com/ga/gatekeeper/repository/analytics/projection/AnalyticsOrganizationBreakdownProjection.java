package com.ga.gatekeeper.repository.analytics.projection;

import java.util.UUID;

public record AnalyticsOrganizationBreakdownProjection(
        UUID organizationId,
        String organizationName,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
