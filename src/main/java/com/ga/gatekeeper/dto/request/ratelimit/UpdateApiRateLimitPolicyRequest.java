package com.ga.gatekeeper.dto.request.ratelimit;

import com.ga.gatekeeper.model.RateLimitWindowUnit;
import jakarta.validation.constraints.Min;

public record UpdateApiRateLimitPolicyRequest(
        @Min(value = 1, message = "Request limit must be at least 1")
        Integer requestLimit,

        RateLimitWindowUnit windowUnit,

        @Min(value = 1, message = "Window size must be at least 1")
        Integer windowSize,

        Boolean active
) {
}
