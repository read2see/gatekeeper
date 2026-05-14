package com.ga.gatekeeper.dto.response.apikey;

import com.ga.gatekeeper.model.ApiKeyStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record CreateApiKeyResponse(
        UUID id,
        UUID consumerId,
        String consumerName,
        String name,
        String keyPrefix,
        List<String> scopes,
        ApiKeyStatus status,
        LocalDateTime expiresAt,
        LocalDateTime lastUsedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String key
) {
}
