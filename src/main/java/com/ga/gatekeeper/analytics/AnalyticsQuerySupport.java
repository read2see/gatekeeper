package com.ga.gatekeeper.analytics;

import com.ga.gatekeeper.exception.InvalidAnalyticsQueryException;
import com.ga.gatekeeper.model.HttpMethod;
import jakarta.persistence.Query;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

public final class AnalyticsQuerySupport {

    public static final int DEFAULT_DATE_RANGE_DAYS = 30;
    public static final int MAX_DATE_RANGE_DAYS = 90;
    public static final int DEFAULT_PATH_LIMIT = 10;
    public static final int MAX_PATH_LIMIT = 50;

    private AnalyticsQuerySupport() {
    }

    public static AnalyticsFilterCriteria buildFilterCriteria(
            UUID organizationId,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        return buildPlatformFilterCriteria(
                organizationId,
                createdFrom,
                createdTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );
    }

    public static AnalyticsFilterCriteria buildPlatformFilterCriteria(
            UUID organizationId,
            LocalDateTime createdFrom,
            LocalDateTime createdTo,
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            HttpMethod method,
            Integer statusCode,
            Boolean rateLimited
    ) {
        LocalDateTime resolvedFrom = createdFrom != null
                ? createdFrom
                : LocalDateTime.now().minusDays(DEFAULT_DATE_RANGE_DAYS);
        LocalDateTime resolvedTo = createdTo != null ? createdTo : LocalDateTime.now();

        validateDateRange(resolvedFrom, resolvedTo);

        return new AnalyticsFilterCriteria(
                organizationId,
                resolvedFrom,
                resolvedTo,
                serviceId,
                consumerId,
                apiKeyId,
                method,
                statusCode,
                rateLimited
        );
    }

    public static void validateDateRange(LocalDateTime createdFrom, LocalDateTime createdTo) {
        if (createdFrom.isAfter(createdTo)) {
            throw new InvalidAnalyticsQueryException("created_from must not be after created_to");
        }

        if (Duration.between(createdFrom, createdTo).compareTo(Duration.ofDays(MAX_DATE_RANGE_DAYS)) > 0) {
            throw new InvalidAnalyticsQueryException(
                    "Date range must not exceed " + MAX_DATE_RANGE_DAYS + " days"
            );
        }
    }

    public static int resolveLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_PATH_LIMIT;
        }

        if (limit < 1 || limit > MAX_PATH_LIMIT) {
            throw new InvalidAnalyticsQueryException(
                    "limit must be between 1 and " + MAX_PATH_LIMIT
            );
        }

        return limit;
    }

    public static String sharedWhereClause() {
        return """
                WHERE (CAST(:organizationId AS uuid) IS NULL OR ul.organization_id = :organizationId)
                  AND ul.created_at >= :createdFrom
                  AND ul.created_at <= :createdTo
                  AND (CAST(:serviceId AS uuid) IS NULL OR ul.api_service_id = :serviceId)
                  AND (CAST(:consumerId AS uuid) IS NULL OR ul.api_consumer_id = :consumerId)
                  AND (CAST(:apiKeyId AS uuid) IS NULL OR ul.api_key_id = :apiKeyId)
                  AND (CAST(:method AS varchar) IS NULL OR ul.method = :method)
                  AND (CAST(:statusCode AS integer) IS NULL OR ul.status_code = :statusCode)
                  AND (CAST(:rateLimited AS boolean) IS NULL OR ul.rate_limited = :rateLimited)
                """;
    }

    public static void bindFilterParameters(Query query, AnalyticsFilterCriteria criteria) {
        query.setParameter("organizationId", criteria.organizationId());
        query.setParameter("createdFrom", criteria.createdFrom());
        query.setParameter("createdTo", criteria.createdTo());
        query.setParameter("serviceId", criteria.serviceId());
        query.setParameter("consumerId", criteria.consumerId());
        query.setParameter("apiKeyId", criteria.apiKeyId());
        query.setParameter("method", criteria.method() != null ? criteria.method().name() : null);
        query.setParameter("statusCode", criteria.statusCode());
        query.setParameter("rateLimited", criteria.rateLimited());
    }
}
