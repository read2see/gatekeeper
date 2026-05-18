package com.ga.gatekeeper.dto.response.admin;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserPlatformRoleAssignmentResponse(
        UUID assignmentId,
        UUID roleId,
        String roleCode,
        String roleName,
        LocalDateTime assignedAt
) {
}
