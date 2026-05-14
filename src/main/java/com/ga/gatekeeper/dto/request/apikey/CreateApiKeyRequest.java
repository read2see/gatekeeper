package com.ga.gatekeeper.dto.request.apikey;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record CreateApiKeyRequest(
        @NotNull(message = "Consumer ID is required")
        UUID consumerId,

        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must be at most 255 characters")
        String name,

        @NotEmpty(message = "At least one scope is required")
        List<@NotBlank(message = "Scope must not be blank")
                @Size(max = 255, message = "Scope must be at most 255 characters") String> scopes,

        @Future(message = "Expiration must be in the future")
        LocalDateTime expiresAt
) {
}
