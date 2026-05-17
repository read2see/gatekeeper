package com.ga.gatekeeper.dto.response.admin;

import com.ga.gatekeeper.model.MembershipStatus;

import java.util.UUID;

public record OrganizationMemberSupportResponse(
        UUID userId,
        String maskedEmail,
        String fullName,
        String roleCode,
        MembershipStatus membershipStatus
) {
}
