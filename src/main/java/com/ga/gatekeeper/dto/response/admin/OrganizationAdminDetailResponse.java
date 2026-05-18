package com.ga.gatekeeper.dto.response.admin;

import com.ga.gatekeeper.model.OrganizationStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record OrganizationAdminDetailResponse(
        UUID id,
        String name,
        String slug,
        OrganizationStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        long membershipCount,
        long apiConsumerCount,
        long apiServiceCount,
        long apiKeyCount
) {
}
