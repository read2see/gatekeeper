package com.ga.gatekeeper.dto.response.auth;

import java.util.UUID;

public record RegisterResponse(
        UUID id,
        String email,
        String fullName
) {
}
