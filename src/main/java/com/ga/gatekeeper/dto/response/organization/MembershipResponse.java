package com.ga.gatekeeper.dto.response.organization;

import com.ga.gatekeeper.model.MembershipStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record MembershipResponse(
        UUID id,
        UUID userId,
        String email,
        String fullName,
        String roleCode,
        MembershipStatus status,
        LocalDateTime joinedAt
) {
}
