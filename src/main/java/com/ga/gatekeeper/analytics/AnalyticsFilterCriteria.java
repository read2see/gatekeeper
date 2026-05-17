package com.ga.gatekeeper.analytics;

import com.ga.gatekeeper.model.HttpMethod;

import java.time.LocalDateTime;
import java.util.UUID;

public record AnalyticsFilterCriteria(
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
}
