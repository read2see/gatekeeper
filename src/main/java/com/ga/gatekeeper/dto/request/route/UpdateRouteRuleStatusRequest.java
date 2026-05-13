package com.ga.gatekeeper.dto.request.route;

import jakarta.validation.constraints.NotNull;

public record UpdateRouteRuleStatusRequest(
        @NotNull(message = "Active flag is required")
        Boolean active
) {
}
