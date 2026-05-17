package com.ga.gatekeeper.repository.analytics.projection;

import java.util.UUID;

public record AnalyticsApiKeyBreakdownProjection(
        UUID apiKeyId,
        String apiKeyName,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
