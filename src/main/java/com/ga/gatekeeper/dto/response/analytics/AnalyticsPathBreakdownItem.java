package com.ga.gatekeeper.dto.response.analytics;

public record AnalyticsPathBreakdownItem(
        String path,
        long requestCount,
        double averageResponseTimeMs
) {
}
