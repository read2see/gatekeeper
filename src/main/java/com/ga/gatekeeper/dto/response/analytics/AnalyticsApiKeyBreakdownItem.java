package com.ga.gatekeeper.dto.response.analytics;

import java.util.UUID;

public record AnalyticsApiKeyBreakdownItem(
        UUID apiKeyId,
        String apiKeyName,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
