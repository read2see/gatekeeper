package com.ga.gatekeeper.dto.request.ratelimit;

import com.ga.gatekeeper.model.RateLimitWindowUnit;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateApiRateLimitPolicyRequest(
        @NotNull(message = "Request limit is required")
        @Min(value = 1, message = "Request limit must be at least 1")
        Integer requestLimit,

        @NotNull(message = "Window unit is required")
        RateLimitWindowUnit windowUnit,

        @NotNull(message = "Window size is required")
        @Min(value = 1, message = "Window size must be at least 1")
        Integer windowSize
) {
}
