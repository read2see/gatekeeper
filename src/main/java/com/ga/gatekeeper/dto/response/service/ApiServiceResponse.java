package com.ga.gatekeeper.dto.response.service;

import com.ga.gatekeeper.model.ApiServiceStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record ApiServiceResponse(
        UUID id,
        String name,
        String slug,
        String baseUrl,
        ApiServiceStatus status,
        String internalAuthHeaderName,
        boolean hasInternalSecret,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
