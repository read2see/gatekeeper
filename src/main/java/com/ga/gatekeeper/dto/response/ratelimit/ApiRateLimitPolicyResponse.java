package com.ga.gatekeeper.dto.response.ratelimit;

import com.ga.gatekeeper.model.RateLimitWindowUnit;

import java.time.LocalDateTime;
import java.util.UUID;

public record ApiRateLimitPolicyResponse(
        UUID id,
        UUID apiKeyId,
        int requestLimit,
        RateLimitWindowUnit windowUnit,
        int windowSize,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
