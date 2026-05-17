package com.ga.gatekeeper.dto.response.admin;

import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.OrganizationStatus;

import java.util.UUID;

public record UserMembershipSupportResponse(
        UUID orgId,
        String orgName,
        String orgSlug,
        OrganizationStatus orgStatus,
        String roleCode,
        MembershipStatus membershipStatus
) {
}
