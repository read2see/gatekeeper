package com.ga.gatekeeper.dto.response.service;

import com.ga.gatekeeper.model.ApiServiceStatus;

import java.util.UUID;

public record ApiServiceSummaryResponse(
        UUID id,
        String name,
        String slug,
        String baseUrl,
        ApiServiceStatus status,
        boolean hasInternalSecret
) {
}
