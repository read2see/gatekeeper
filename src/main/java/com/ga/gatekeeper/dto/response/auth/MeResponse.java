package com.ga.gatekeeper.dto.response.auth;

import java.util.List;
import java.util.UUID;

public record MeResponse(
        UUID id,
        String email,
        String fullName,
        boolean emailVerified,
        List<String> platformRoles
) {
}
