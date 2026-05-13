package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.organization.MembershipResponse;
import com.ga.gatekeeper.model.Membership;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface MembershipMapper {

    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "email", source = "user.email")
    @Mapping(target = "fullName", source = "user.fullName")
    @Mapping(target = "roleCode", source = "role.code")
    MembershipResponse toMembershipResponse(Membership membership);

    List<MembershipResponse> toMembershipResponses(List<Membership> memberships);
}
