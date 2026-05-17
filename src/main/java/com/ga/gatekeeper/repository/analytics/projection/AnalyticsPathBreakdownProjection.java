package com.ga.gatekeeper.repository.analytics.projection;

public record AnalyticsPathBreakdownProjection(
        String path,
        long requestCount,
        double averageResponseTimeMs
) {
}
