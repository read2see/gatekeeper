package com.ga.gatekeeper.dto.request.user;

import jakarta.validation.constraints.Size;

public record UpdateUserProfileRequest(
        @Size(min = 3, max = 100, message = "Full name must be within 3-100 characters")
        String fullName
) {
}
