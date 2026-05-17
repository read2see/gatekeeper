package com.ga.gatekeeper.dto.response.analytics;

import java.time.LocalDateTime;

public record AnalyticsTimeSeriesPoint(
        LocalDateTime bucketStart,
        long requestCount,
        double averageResponseTimeMs,
        long errorCount,
        long rateLimitedCount
) {
}
