package com.ga.gatekeeper.dto.request.membership;

import jakarta.validation.constraints.NotBlank;

public record UpdateMembershipRoleRequest(
        @NotBlank(message = "Role code is required")
        String roleCode
) {
}
