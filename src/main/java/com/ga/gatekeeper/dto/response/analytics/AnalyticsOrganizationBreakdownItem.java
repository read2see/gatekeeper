package com.ga.gatekeeper.dto.response.analytics;

import java.util.UUID;

public record AnalyticsOrganizationBreakdownItem(
        UUID organizationId,
        String organizationName,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
