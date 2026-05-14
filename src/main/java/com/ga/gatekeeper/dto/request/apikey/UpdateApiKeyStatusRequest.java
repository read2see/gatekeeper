package com.ga.gatekeeper.dto.request.apikey;

import com.ga.gatekeeper.model.ApiKeyStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateApiKeyStatusRequest(
        @NotNull(message = "Status is required")
        ApiKeyStatus status
) {
}
