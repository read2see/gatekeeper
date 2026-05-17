package com.ga.gatekeeper.dto.request.membership;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

@ExactlyOneUserIdentifier
public record CreateMembershipRequest(
        UUID userId,

        @Email(message = "Email must be valid")
        String email,

        @NotBlank(message = "Role code is required")
        String roleCode
) {
}
