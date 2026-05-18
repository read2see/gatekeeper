package com.ga.gatekeeper.repository.analytics;

import com.ga.gatekeeper.analytics.AnalyticsFilterCriteria;
import com.ga.gatekeeper.analytics.AnalyticsQuerySupport;
import com.ga.gatekeeper.model.AnalyticsTimeBucket;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsApiKeyBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsConsumerBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsMethodBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsOrganizationBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsOverviewProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsPathBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsServiceBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsStatusCodeBreakdownProjection;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsTimeSeriesPointProjection;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public class UsageLogAnalyticsRepositoryImpl implements UsageLogAnalyticsRepository {

    private static final String BREAKDOWN_METRICS_SELECT = """
            COUNT(*) AS request_count,
            COUNT(*) FILTER (WHERE ul.status_code >= 400) AS failed_request_count,
            COALESCE(AVG(ul.response_time_ms), 0) AS average_response_time_ms,
            COUNT(*) FILTER (WHERE ul.rate_limited) AS rate_limited_count
            """;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public AnalyticsOverviewProjection getOverview(AnalyticsFilterCriteria criteria) {
        String sql = """
                SELECT
                  COUNT(*) AS total_requests,
                  COUNT(*) FILTER (WHERE ul.status_code < 400) AS successful_requests,
                  COUNT(*) FILTER (WHERE ul.status_code >= 400) AS failed_requests,
                  COALESCE(AVG(ul.response_time_ms), 0) AS average_response_time_ms,
                  COUNT(*) FILTER (WHERE ul.rate_limited) AS rate_limited_request_count,
                  COUNT(DISTINCT ul.api_consumer_id) AS unique_consumers,
                  COUNT(DISTINCT ul.api_key_id) AS unique_api_keys
                FROM usage_logs ul
                """ + AnalyticsQuerySupport.sharedWhereClause();

        Query query = entityManager.createNativeQuery(sql);
        AnalyticsQuerySupport.bindFilterParameters(query, criteria);

        Object[] row = (Object[]) query.getSingleResult();
        return new AnalyticsOverviewProjection(
                toLong(row[0]),
                toLong(row[1]),
                toLong(row[2]),
                toDouble(row[3]),
                toLong(row[4]),
                toLong(row[5]),
                toLong(row[6])
        );
    }

    @Override
    public List<AnalyticsTimeSeriesPointProjection> getTimeSeries(
            AnalyticsFilterCriteria criteria,
            AnalyticsTimeBucket bucket
    ) {
        String bucketUnit = bucket.toPostgresDateTruncUnit();
        String sql = """
                SELECT
                  date_trunc('%s', ul.created_at) AS bucket_start,
                  COUNT(*) AS request_count,
                  COALESCE(AVG(ul.response_time_ms), 0) AS average_response_time_ms,
                  COUNT(*) FILTER (WHERE ul.status_code >= 400) AS error_count,
                  COUNT(*) FILTER (WHERE ul.rate_limited) AS rate_limited_count
                FROM usage_logs ul
                """.formatted(bucketUnit) + AnalyticsQuerySupport.sharedWhereClause() + """
                GROUP BY 1
                ORDER BY 1 ASC
                """;

        Query query = entityManager.createNativeQuery(sql);
        AnalyticsQuerySupport.bindFilterParameters(query, criteria);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new AnalyticsTimeSeriesPointProjection(
                        toLocalDateTime(row[0]),
                        toLong(row[1]),
                        toDouble(row[2]),
                        toLong(row[3]),
                        toLong(row[4])
                ))
                .toList();
    }

    @Override
    public List<AnalyticsOrganizationBreakdownProjection> getOrganizationBreakdown(AnalyticsFilterCriteria criteria) {
        String sql = """
                SELECT
                  ul.organization_id AS organization_id,
                  o.name AS organization_name,
                """ + BREAKDOWN_METRICS_SELECT + """
                FROM usage_logs ul
                JOIN organizations o ON o.id = ul.organization_id
                """ + AnalyticsQuerySupport.sharedWhereClause() + """
                GROUP BY ul.organization_id, o.name
                ORDER BY request_count DESC
                """;

        Query query = entityManager.createNativeQuery(sql);
        AnalyticsQuerySupport.bindFilterParameters(query, criteria);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new AnalyticsOrganizationBreakdownProjection(
                        toUuid(row[0]),
                        (String) row[1],
                        toLong(row[2]),
                        toLong(row[3]),
                        toDouble(row[4]),
                        toLong(row[5])
                ))
                .toList();
    }

    @Override
    public List<AnalyticsServiceBreakdownProjection> getServiceBreakdown(AnalyticsFilterCriteria criteria) {
        String sql = """
                SELECT
                  ul.api_service_id AS service_id,
                  s.name AS service_name,
                """ + BREAKDOWN_METRICS_SELECT + """
                FROM usage_logs ul
                JOIN api_services s ON s.id = ul.api_service_id
                """ + AnalyticsQuerySupport.sharedWhereClause() + """
                GROUP BY ul.api_service_id, s.name
                ORDER BY request_count DESC
                """;

        Query query = entityManager.createNativeQuery(sql);
        AnalyticsQuerySupport.bindFilterParameters(query, criteria);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new AnalyticsServiceBreakdownProjection(
                        toUuid(row[0]),
                        (String) row[1],
                        toLong(row[2]),
                        toLong(row[3]),
                        toDouble(row[4]),
                        toLong(row[5])
                ))
                .toList();
    }

    @Override
    public List<AnalyticsConsumerBreakdownProjection> getConsumerBreakdown(AnalyticsFilterCriteria criteria) {
        String sql = """
                SELECT
                  ul.api_consumer_id AS consumer_id,
                  c.name AS consumer_name,
                """ + BREAKDOWN_METRICS_SELECT + """
                FROM usage_logs ul
                JOIN api_consumers c ON c.id = ul.api_consumer_id
                """ + AnalyticsQuerySupport.sharedWhereClause() + """
                GROUP BY ul.api_consumer_id, c.name
                ORDER BY request_count DESC
                """;

        Query query = entityManager.createNativeQuery(sql);
        AnalyticsQuerySupport.bindFilterParameters(query, criteria);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new AnalyticsConsumerBreakdownProjection(
                        toUuid(row[0]),
                        (String) row[1],
                        toLong(row[2]),
                        toLong(row[3]),
                        toDouble(row[4]),
                        toLong(row[5])
                ))
                .toList();
    }

    @Override
    public List<AnalyticsApiKeyBreakdownProjection> getApiKeyBreakdown(AnalyticsFilterCriteria criteria) {
        String sql = """
                SELECT
                  ul.api_key_id AS api_key_id,
                  k.name AS api_key_name,
                """ + BREAKDOWN_METRICS_SELECT + """
                FROM usage_logs ul
                JOIN api_keys k ON k.id = ul.api_key_id
                """ + AnalyticsQuerySupport.sharedWhereClause() + """
                GROUP BY ul.api_key_id, k.name
                ORDER BY request_count DESC
                """;

        Query query = entityManager.createNativeQuery(sql);
        AnalyticsQuerySupport.bindFilterParameters(query, criteria);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new AnalyticsApiKeyBreakdownProjection(
                        toUuid(row[0]),
                        (String) row[1],
                        toLong(row[2]),
                        toLong(row[3]),
                        toDouble(row[4]),
                        toLong(row[5])
                ))
                .toList();
    }

    @Override
    public List<AnalyticsMethodBreakdownProjection> getMethodBreakdown(AnalyticsFilterCriteria criteria) {
        String sql = """
                SELECT
                  ul.method AS method,
                """ + BREAKDOWN_METRICS_SELECT + """
                FROM usage_logs ul
                """ + AnalyticsQuerySupport.sharedWhereClause() + """
                GROUP BY ul.method
                ORDER BY request_count DESC
                """;

        Query query = entityManager.createNativeQuery(sql);
        AnalyticsQuerySupport.bindFilterParameters(query, criteria);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new AnalyticsMethodBreakdownProjection(
                        HttpMethod.valueOf((String) row[0]),
                        toLong(row[1]),
                        toLong(row[2]),
                        toDouble(row[3]),
                        toLong(row[4])
                ))
                .toList();
    }

    @Override
    public List<AnalyticsStatusCodeBreakdownProjection> getStatusCodeBreakdown(AnalyticsFilterCriteria criteria) {
        String sql = """
                SELECT
                  ul.status_code AS status_code,
                """ + BREAKDOWN_METRICS_SELECT + """
                FROM usage_logs ul
                """ + AnalyticsQuerySupport.sharedWhereClause() + """
                GROUP BY ul.status_code
                ORDER BY request_count DESC
                """;

        Query query = entityManager.createNativeQuery(sql);
        AnalyticsQuerySupport.bindFilterParameters(query, criteria);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new AnalyticsStatusCodeBreakdownProjection(
                        ((Number) row[0]).intValue(),
                        toLong(row[1]),
                        toLong(row[2]),
                        toDouble(row[3]),
                        toLong(row[4])
                ))
                .toList();
    }

    @Override
    public List<AnalyticsPathBreakdownProjection> getTopPaths(AnalyticsFilterCriteria criteria, int limit) {
        String sql = """
                SELECT
                  ul.path AS path,
                  COUNT(*) AS request_count,
                  COALESCE(AVG(ul.response_time_ms), 0) AS average_response_time_ms
                FROM usage_logs ul
                """ + AnalyticsQuerySupport.sharedWhereClause() + """
                GROUP BY ul.path
                ORDER BY request_count DESC
                LIMIT :limit
                """;

        Query query = entityManager.createNativeQuery(sql);
        AnalyticsQuerySupport.bindFilterParameters(query, criteria);
        query.setParameter("limit", limit);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new AnalyticsPathBreakdownProjection(
                        (String) row[0],
                        toLong(row[1]),
                        toDouble(row[2])
                ))
                .toList();
    }

    @Override
    public List<AnalyticsPathBreakdownProjection> getSlowestPaths(AnalyticsFilterCriteria criteria, int limit) {
        String sql = """
                SELECT
                  ul.path AS path,
                  COUNT(*) AS request_count,
                  COALESCE(AVG(ul.response_time_ms), 0) AS average_response_time_ms
                FROM usage_logs ul
                """ + AnalyticsQuerySupport.sharedWhereClause() + """
                GROUP BY ul.path
                ORDER BY average_response_time_ms DESC, request_count DESC
                LIMIT :limit
                """;

        Query query = entityManager.createNativeQuery(sql);
        AnalyticsQuerySupport.bindFilterParameters(query, criteria);
        query.setParameter("limit", limit);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new AnalyticsPathBreakdownProjection(
                        (String) row[0],
                        toLong(row[1]),
                        toDouble(row[2])
                ))
                .toList();
    }

    private static long toLong(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private static double toDouble(Object value) {
        return value == null ? 0.0 : ((Number) value).doubleValue();
    }

    private static UUID toUuid(Object value) {
        if (value instanceof UUID uuid) {
            return uuid;
        }
        return UUID.fromString(value.toString());
    }

    private static LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        throw new IllegalStateException("Unexpected timestamp type: " + value.getClass().getName());
    }
}
