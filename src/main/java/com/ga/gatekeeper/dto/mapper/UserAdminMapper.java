package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.admin.UserAdminDetailResponse;
import com.ga.gatekeeper.dto.response.admin.UserAdminResponse;
import com.ga.gatekeeper.dto.response.admin.UserMembershipSupportResponse;
import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.util.MaskingUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.List;

@Mapper(componentModel = "spring")
public interface UserAdminMapper {

    @Mapping(target = "maskedEmail", source = "email", qualifiedByName = "maskEmail")
    UserAdminResponse toUserAdminResponse(User user);

    List<UserAdminResponse> toUserAdminResponses(List<User> users);

    default UserAdminDetailResponse toUserAdminDetailResponse(User user, List<String> platformRoleCodes) {
        UserAdminResponse base = toUserAdminResponse(user);
        return new UserAdminDetailResponse(
                base.id(),
                base.maskedEmail(),
                base.fullName(),
                base.active(),
                base.emailVerified(),
                base.deletedAt(),
                base.createdAt(),
                base.updatedAt(),
                platformRoleCodes
        );
    }

    @Mapping(target = "orgId", source = "organization.id")
    @Mapping(target = "orgName", source = "organization.name")
    @Mapping(target = "orgSlug", source = "organization.slug")
    @Mapping(target = "orgStatus", source = "organization.status")
    @Mapping(target = "roleCode", source = "role.code")
    @Mapping(target = "membershipStatus", source = "status")
    UserMembershipSupportResponse toUserMembershipSupportResponse(Membership membership);

    List<UserMembershipSupportResponse> toUserMembershipSupportResponses(List<Membership> memberships);

    @Named("maskEmail")
    default String maskEmail(String email) {
        return MaskingUtils.maskEmail(email);
    }
}
