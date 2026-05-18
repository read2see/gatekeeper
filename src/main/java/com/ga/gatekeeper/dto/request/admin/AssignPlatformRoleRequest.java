package com.ga.gatekeeper.dto.request.admin;

import java.util.UUID;

@ExactlyOneRoleIdentifier
public record AssignPlatformRoleRequest(
        String roleCode,
        UUID roleId
) {
}
