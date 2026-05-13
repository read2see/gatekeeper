package com.ga.gatekeeper.dto.request.service;

import com.ga.gatekeeper.model.ApiServiceStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateApiServiceStatusRequest(
        @NotNull(message = "Status is required")
        ApiServiceStatus status
) {
}
