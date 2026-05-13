package com.ga.gatekeeper.dto.request.organization;

import jakarta.validation.constraints.Size;

public record UpdateOrganizationRequest(
        @Size(max = 255, message = "Name must be at most 255 characters")
        String name,

        @Size(max = 255, message = "Slug must be at most 255 characters")
        String slug
) {
}
