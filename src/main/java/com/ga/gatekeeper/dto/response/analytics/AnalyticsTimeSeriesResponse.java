package com.ga.gatekeeper.dto.response.analytics;

import com.ga.gatekeeper.model.AnalyticsTimeBucket;

import java.util.List;

public record AnalyticsTimeSeriesResponse(
        AnalyticsTimeBucket bucket,
        List<AnalyticsTimeSeriesPoint> points
) {
}
