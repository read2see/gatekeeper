package com.ga.gatekeeper.dto.response.invite;

import com.ga.gatekeeper.model.OrganizationInviteStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record OrganizationInviteResponse(
        UUID id,
        String email,
        String roleCode,
        OrganizationInviteStatus status,
        LocalDateTime expiresAt,
        LocalDateTime createdAt
) {
}
