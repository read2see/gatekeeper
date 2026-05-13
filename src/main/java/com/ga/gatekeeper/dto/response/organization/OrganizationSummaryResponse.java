package com.ga.gatekeeper.dto.response.organization;

import com.ga.gatekeeper.model.OrganizationStatus;

import java.util.UUID;

public record OrganizationSummaryResponse(
        UUID id,
        String name,
        String slug,
        OrganizationStatus status,
        String roleCode
) {
}
