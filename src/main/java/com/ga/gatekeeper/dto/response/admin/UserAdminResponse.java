package com.ga.gatekeeper.dto.response.admin;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserAdminResponse(
        UUID id,
        String maskedEmail,
        String fullName,
        boolean active,
        boolean emailVerified,
        LocalDateTime deletedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
