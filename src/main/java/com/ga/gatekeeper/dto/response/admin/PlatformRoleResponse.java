package com.ga.gatekeeper.dto.response.admin;

import java.util.Set;
import java.util.UUID;

public record PlatformRoleResponse(
        UUID id,
        String code,
        String name,
        boolean systemRole,
        Set<String> permissionCodes
) {
}
