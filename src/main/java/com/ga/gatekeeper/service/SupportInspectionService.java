package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.UserAdminMapper;
import com.ga.gatekeeper.dto.response.admin.OrganizationMemberSupportResponse;
import com.ga.gatekeeper.dto.response.admin.OrganizationSupportInspectionResponse;
import com.ga.gatekeeper.dto.response.admin.UserMembershipSupportResponse;
import com.ga.gatekeeper.dto.response.admin.UserSupportInspectionResponse;
import com.ga.gatekeeper.exception.OrganizationNotFoundException;
import com.ga.gatekeeper.exception.UserNotFoundException;
import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.ApiConsumerRepository;
import com.ga.gatekeeper.repository.ApiKeyRepository;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.util.MaskingUtils;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class SupportInspectionService {

    private final UserRepository userRepository;
    private final UserPlatformRoleRepository userPlatformRoleRepository;
    private final MembershipRepository membershipRepository;
    private final OrganizationRepository organizationRepository;
    private final ApiConsumerRepository apiConsumerRepository;
    private final ApiServiceRepository apiServiceRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final UserAdminMapper userAdminMapper;

    public SupportInspectionService(
            UserRepository userRepository,
            UserPlatformRoleRepository userPlatformRoleRepository,
            MembershipRepository membershipRepository,
            OrganizationRepository organizationRepository,
            ApiConsumerRepository apiConsumerRepository,
            ApiServiceRepository apiServiceRepository,
            ApiKeyRepository apiKeyRepository,
            UserAdminMapper userAdminMapper
    ) {
        this.userRepository = userRepository;
        this.userPlatformRoleRepository = userPlatformRoleRepository;
        this.membershipRepository = membershipRepository;
        this.organizationRepository = organizationRepository;
        this.apiConsumerRepository = apiConsumerRepository;
        this.apiServiceRepository = apiServiceRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.userAdminMapper = userAdminMapper;
    }

    public UserSupportInspectionResponse inspectUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(UserNotFoundException::new);

        List<String> platformRoleCodes = userPlatformRoleRepository.findByUserId(userId).stream()
                .map(UserPlatformRole::getRole)
                .map(role -> role.getCode())
                .sorted()
                .toList();

        List<UserMembershipSupportResponse> memberships = userAdminMapper.toUserMembershipSupportResponses(
                membershipRepository.findByUserId(userId)
        );

        return new UserSupportInspectionResponse(
                user.getId(),
                MaskingUtils.maskEmail(user.getEmail()),
                user.getFullName(),
                user.isActive(),
                user.isEmailVerified(),
                user.getDeletedAt(),
                user.getCreatedAt(),
                user.getUpdatedAt(),
                platformRoleCodes,
                memberships
        );
    }

    public OrganizationSupportInspectionResponse inspectOrganization(UUID organizationId) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(OrganizationNotFoundException::new);

        List<OrganizationMemberSupportResponse> members = membershipRepository
                .findByOrganizationIdAndStatusNot(organizationId, MembershipStatus.REMOVED)
                .stream()
                .sorted(Comparator.comparing(membership -> membership.getUser().getFullName(), String.CASE_INSENSITIVE_ORDER))
                .map(this::toOrganizationMemberSupportResponse)
                .toList();

        return new OrganizationSupportInspectionResponse(
                organization.getId(),
                organization.getName(),
                organization.getSlug(),
                organization.getStatus(),
                organization.getCreatedAt(),
                organization.getUpdatedAt(),
                membershipRepository.countByOrganizationIdAndStatusNot(organizationId, MembershipStatus.REMOVED),
                apiConsumerRepository.countByOrganizationId(organizationId),
                apiServiceRepository.countByOrganizationId(organizationId),
                apiKeyRepository.countByOrganizationId(organizationId),
                members
        );
    }

    private OrganizationMemberSupportResponse toOrganizationMemberSupportResponse(Membership membership) {
        User user = membership.getUser();
        return new OrganizationMemberSupportResponse(
                user.getId(),
                MaskingUtils.maskEmail(user.getEmail()),
                user.getFullName(),
                membership.getRole().getCode(),
                membership.getStatus()
        );
    }
}
