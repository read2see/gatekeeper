package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.invite.OrganizationInviteResponse;
import com.ga.gatekeeper.dto.response.invite.OrganizationInviteResultResponse;
import com.ga.gatekeeper.model.OrganizationInvite;
import com.ga.gatekeeper.service.OrganizationInviteService;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface OrganizationInviteMapper {

    @Mapping(target = "roleCode", source = "role.code")
    OrganizationInviteResponse toOrganizationInviteResponse(OrganizationInvite invite);

    default OrganizationInviteResultResponse toResultResponse(
            OrganizationInviteService.CreateInviteResult result,
            MembershipMapper membershipMapper
    ) {
        return switch (result.type()) {
            case MEMBERSHIP -> new OrganizationInviteResultResponse(
                    OrganizationInviteResultResponse.Type.MEMBERSHIP,
                    membershipMapper.toMembershipResponse(result.membership()),
                    null
            );
            case INVITE -> new OrganizationInviteResultResponse(
                    OrganizationInviteResultResponse.Type.INVITE,
                    null,
                    toOrganizationInviteResponse(result.invite())
            );
        };
    }
}
