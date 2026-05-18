package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.admin.UserPlatformRoleAssignmentResponse;
import com.ga.gatekeeper.model.UserPlatformRole;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PlatformRoleMapper {

    @Mapping(target = "assignmentId", source = "id")
    @Mapping(target = "roleId", source = "role.id")
    @Mapping(target = "roleCode", source = "role.code")
    @Mapping(target = "roleName", source = "role.name")
    UserPlatformRoleAssignmentResponse toUserPlatformRoleAssignmentResponse(UserPlatformRole assignment);
}
