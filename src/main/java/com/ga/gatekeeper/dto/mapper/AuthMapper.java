package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.request.auth.RegisterRequest;
import com.ga.gatekeeper.dto.response.auth.LoginResponse;
import com.ga.gatekeeper.dto.response.auth.MeResponse;
import com.ga.gatekeeper.dto.response.auth.RegisterResponse;

import java.util.List;
import com.ga.gatekeeper.model.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AuthMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "password", source = "passHash")
    @Mapping(target = "emailVerified", constant = "false")
    @Mapping(target = "active", constant = "true")
    @Mapping(target = "avatarUrl", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "userPlatformRoles", ignore = true)
    @Mapping(target = "memberships", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    User toUser(RegisterRequest request, String passHash);

    RegisterResponse toRegisterResponse(User user);

    LoginResponse toLoginResponse(User user);

    MeResponse toMeResponse(User user, List<String> platformRoles);
}
