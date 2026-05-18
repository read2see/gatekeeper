package com.ga.gatekeeper.dto.request.admin;

import jakarta.validation.constraints.NotNull;

public record AdminUserStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}
