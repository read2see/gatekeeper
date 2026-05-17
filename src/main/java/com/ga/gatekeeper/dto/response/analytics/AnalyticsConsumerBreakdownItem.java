package com.ga.gatekeeper.dto.response.analytics;

import java.util.UUID;

public record AnalyticsConsumerBreakdownItem(
        UUID consumerId,
        String consumerName,
        long requestCount,
        long failedRequestCount,
        double averageResponseTimeMs,
        long rateLimitedCount
) {
}
