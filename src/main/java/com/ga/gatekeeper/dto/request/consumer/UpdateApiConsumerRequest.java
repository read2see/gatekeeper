package com.ga.gatekeeper.dto.request.consumer;

import com.ga.gatekeeper.model.ApiConsumerType;
import jakarta.validation.constraints.Size;

public record UpdateApiConsumerRequest(
        @Size(max = 255, message = "Name must be at most 255 characters")
        String name,

        ApiConsumerType type
) {
}
