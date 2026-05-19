package com.ga.gatekeeper.dto.response.invite;

import com.ga.gatekeeper.dto.response.organization.MembershipResponse;

public record OrganizationInviteResultResponse(
        Type type,
        MembershipResponse membership,
        OrganizationInviteResponse invite
) {
    public enum Type {
        MEMBERSHIP,
        INVITE
    }
}
