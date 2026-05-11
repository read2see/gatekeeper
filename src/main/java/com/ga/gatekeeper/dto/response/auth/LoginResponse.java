package com.ga.gatekeeper.dto.response.auth;

import java.util.UUID;

public record LoginResponse(
        UUID id,
        String email,
        String fullName
) {
}
