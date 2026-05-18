package com.ga.gatekeeper.repository.analytics;

import com.ga.gatekeeper.analytics.AnalyticsFilterCriteria;
import com.ga.gatekeeper.model.AnalyticsTimeBucket;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsApiKeyBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsConsumerBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsMethodBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsOrganizationBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsOverviewProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsPathBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsServiceBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsStatusCodeBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsTimeSeriesPointProjection;

import java.util.List;

public interface UsageLogAnalyticsRepository {

    AnalyticsOverviewProjection getOverview(AnalyticsFilterCriteria criteria);

    List<AnalyticsTimeSeriesPointProjection> getTimeSeries(
            AnalyticsFilterCriteria criteria,
            AnalyticsTimeBucket bucket
    );

    List<AnalyticsOrganizationBreakdownProjection> getOrganizationBreakdown(AnalyticsFilterCriteria criteria);

    List<AnalyticsServiceBreakdownProjection> getServiceBreakdown(AnalyticsFilterCriteria criteria);

    List<AnalyticsConsumerBreakdownProjection> getConsumerBreakdown(AnalyticsFilterCriteria criteria);

    List<AnalyticsApiKeyBreakdownProjection> getApiKeyBreakdown(AnalyticsFilterCriteria criteria);

    List<AnalyticsMethodBreakdownProjection> getMethodBreakdown(AnalyticsFilterCriteria criteria);

    List<AnalyticsStatusCodeBreakdownProjection> getStatusCodeBreakdown(AnalyticsFilterCriteria criteria);

    List<AnalyticsPathBreakdownProjection> getTopPaths(AnalyticsFilterCriteria criteria, int limit);

    List<AnalyticsPathBreakdownProjection> getSlowestPaths(AnalyticsFilterCriteria criteria, int limit);
}
