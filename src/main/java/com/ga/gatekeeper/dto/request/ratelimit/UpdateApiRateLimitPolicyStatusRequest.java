package com.ga.gatekeeper.dto.request.ratelimit;

import jakarta.validation.constraints.NotNull;

public record UpdateApiRateLimitPolicyStatusRequest(
        @NotNull(message = "Active flag is required")
        Boolean active
) {
}
