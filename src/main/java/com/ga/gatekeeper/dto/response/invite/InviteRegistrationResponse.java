package com.ga.gatekeeper.dto.response.invite;

import java.time.LocalDateTime;

public record InviteRegistrationResponse(
        String email,
        String organizationName,
        String roleCode,
        LocalDateTime expiresAt
) {
}
