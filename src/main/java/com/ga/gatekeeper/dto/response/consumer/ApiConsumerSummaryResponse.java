package com.ga.gatekeeper.dto.response.consumer;

import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiConsumerType;

import java.util.UUID;

public record ApiConsumerSummaryResponse(
        UUID id,
        String name,
        ApiConsumerType type,
        ApiConsumerStatus status
) {
}
