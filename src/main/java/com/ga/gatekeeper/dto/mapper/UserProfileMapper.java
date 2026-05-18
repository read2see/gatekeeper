package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.user.UserProfileResponse;
import com.ga.gatekeeper.model.User;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserProfileMapper {

    UserProfileResponse toUserProfileResponse(User user);
}
