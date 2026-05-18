package com.ga.gatekeeper.dto.response.usagelog;

import com.ga.gatekeeper.model.HttpMethod;

import java.time.LocalDateTime;
import java.util.UUID;

public record PlatformUsageLogResponse(
        UUID id,
        UUID organizationId,
        String organizationName,
        UUID serviceId,
        String serviceName,
        UUID consumerId,
        String consumerName,
        UUID apiKeyId,
        String apiKeyName,
        String requestId,
        HttpMethod method,
        String path,
        String targetUrl,
        int statusCode,
        int responseTimeMs,
        boolean rateLimited,
        String clientIp,
        String userAgent,
        String errorCode,
        LocalDateTime createdAt
) {
}
