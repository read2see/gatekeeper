package com.ga.gatekeeper.dto.response.user;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String email,
        String fullName,
        String avatarUrl,
        boolean emailVerified,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
