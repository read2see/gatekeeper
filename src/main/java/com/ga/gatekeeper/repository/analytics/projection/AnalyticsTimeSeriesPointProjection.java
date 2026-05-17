package com.ga.gatekeeper.repository.analytics.projection;

import java.time.LocalDateTime;

public record AnalyticsTimeSeriesPointProjection(
        LocalDateTime bucketStart,
        long requestCount,
        double averageResponseTimeMs,
        long errorCount,
        long rateLimitedCount
) {
}
