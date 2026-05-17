package com.ga.gatekeeper.repository.analytics.projection;

import java.util.UUID;

public record AnalyticsConsumerBreakdownProjection(
        UUID consumerId,
        String consumerName,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
