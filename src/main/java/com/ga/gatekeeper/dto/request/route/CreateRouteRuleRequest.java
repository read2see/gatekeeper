package com.ga.gatekeeper.dto.request.route;

import com.ga.gatekeeper.model.HttpMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateRouteRuleRequest(
        @NotNull(message = "Method is required")
        HttpMethod method,

        @NotBlank(message = "Path pattern is required")
        @Size(max = 2048, message = "Path pattern must be at most 2048 characters")
        String pathPattern,

        @NotBlank(message = "Required scope is required")
        @Size(max = 255, message = "Required scope must be at most 255 characters")
        String requiredScope
) {
}
