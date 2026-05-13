package com.ga.gatekeeper.dto.response.route;

import com.ga.gatekeeper.model.HttpMethod;

import java.time.LocalDateTime;
import java.util.UUID;

public record RouteRuleResponse(
        UUID id,
        HttpMethod method,
        String pathPattern,
        String requiredScope,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
