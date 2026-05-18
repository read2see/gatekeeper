package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.UserProfileMapper;
import com.ga.gatekeeper.dto.request.user.UpdateUserProfileRequest;
import com.ga.gatekeeper.dto.response.user.UserProfileResponse;
import com.ga.gatekeeper.exception.SelfReactivationForbiddenException;
import com.ga.gatekeeper.exception.UserNotFoundException;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

@Service
public class UserProfileService {

    private final OrgAuthorizationService orgAuthorizationService;
    private final UserRepository userRepository;
    private final UserProfileMapper userProfileMapper;

    public UserProfileService(
            OrgAuthorizationService orgAuthorizationService,
            UserRepository userRepository,
            UserProfileMapper userProfileMapper
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.userRepository = userRepository;
        this.userProfileMapper = userProfileMapper;
    }

    public UserProfileResponse getCurrentProfile() {
        User user = orgAuthorizationService.requireCurrentUser();
        return userProfileMapper.toUserProfileResponse(user);
    }

    @Transactional
    public UserProfileResponse updateCurrentProfile(UpdateUserProfileRequest request) {
        User user = orgAuthorizationService.requireCurrentUser();

        if (request.fullName() != null) {
            user.setFullName(request.fullName());
        }

        if (request.avatarUrl() != null) {
            user.setAvatarUrl(request.avatarUrl().isBlank() ? null : request.avatarUrl());
        }

        user = userRepository.save(user);
        return userProfileMapper.toUserProfileResponse(user);
    }

    @Transactional
    public UserProfileResponse deactivateCurrentUser() {
        User user = orgAuthorizationService.requireCurrentUser();

        if (user.getDeletedAt() != null) {
            throw new UserNotFoundException();
        }

        user.setActive(false);
        user = userRepository.save(user);
        return userProfileMapper.toUserProfileResponse(user);
    }

    public void rejectSelfReactivation(boolean active) {
        if (active) {
            throw new SelfReactivationForbiddenException();
        }
    }
}
