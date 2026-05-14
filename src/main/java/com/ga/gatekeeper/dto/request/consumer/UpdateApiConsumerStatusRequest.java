package com.ga.gatekeeper.dto.request.consumer;

import com.ga.gatekeeper.model.ApiConsumerStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateApiConsumerStatusRequest(
        @NotNull(message = "Status is required")
        ApiConsumerStatus status
) {
}
