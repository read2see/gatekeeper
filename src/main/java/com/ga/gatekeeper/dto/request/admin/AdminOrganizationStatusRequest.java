package com.ga.gatekeeper.dto.request.admin;

import com.ga.gatekeeper.model.OrganizationStatus;
import jakarta.validation.constraints.NotNull;

public record AdminOrganizationStatusRequest(
        @NotNull(message = "Status is required")
        OrganizationStatus status
) {
}
