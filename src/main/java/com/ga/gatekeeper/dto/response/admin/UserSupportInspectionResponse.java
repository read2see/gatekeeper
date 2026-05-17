package com.ga.gatekeeper.dto.response.admin;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record UserSupportInspectionResponse(
        UUID id,
        String maskedEmail,
        String fullName,
        boolean active,
        boolean emailVerified,
        LocalDateTime deletedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<String> platformRoleCodes,
        List<UserMembershipSupportResponse> memberships
) {
}
