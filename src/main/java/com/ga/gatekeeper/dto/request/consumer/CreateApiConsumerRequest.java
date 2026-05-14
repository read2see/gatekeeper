package com.ga.gatekeeper.dto.request.consumer;

import com.ga.gatekeeper.model.ApiConsumerType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateApiConsumerRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must be at most 255 characters")
        String name,

        @NotNull(message = "Type is required")
        ApiConsumerType type
) {
}
