package com.ga.gatekeeper.dto.response.organization;

import com.ga.gatekeeper.model.OrganizationStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record OrganizationResponse(
        UUID id,
        String name,
        String slug,
        OrganizationStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String roleCode
) {
}
