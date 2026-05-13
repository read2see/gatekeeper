package com.ga.gatekeeper.dto.request.route;

import com.ga.gatekeeper.model.HttpMethod;
import jakarta.validation.constraints.Size;

public record UpdateRouteRuleRequest(
        HttpMethod method,

        @Size(max = 2048, message = "Path pattern must be at most 2048 characters")
        String pathPattern,

        @Size(max = 255, message = "Required scope must be at most 255 characters")
        String requiredScope,

        Boolean active
) {
}
