package com.ga.gatekeeper.dto.response.consumer;

import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiConsumerType;

import java.time.LocalDateTime;
import java.util.UUID;

public record ApiConsumerResponse(
        UUID id,
        String name,
        ApiConsumerType type,
        ApiConsumerStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
