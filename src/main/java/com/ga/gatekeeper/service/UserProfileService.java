package com.ga.gatekeeper.service;

import com.ga.gatekeeper.config.AvatarStorageProperties;
import com.ga.gatekeeper.dto.mapper.UserProfileMapper;
import com.ga.gatekeeper.dto.request.user.UpdateUserProfileRequest;
import com.ga.gatekeeper.dto.response.user.UserProfileResponse;
import com.ga.gatekeeper.exception.InvalidAvatarException;
import com.ga.gatekeeper.exception.SelfReactivationForbiddenException;
import com.ga.gatekeeper.exception.UserNotFoundException;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.storage.AvatarStorage;
import com.ga.gatekeeper.storage.StoredAvatar;
import jakarta.transaction.Transactional;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
public class UserProfileService {

    private final OrgAuthorizationService orgAuthorizationService;
    private final UserRepository userRepository;
    private final UserProfileMapper userProfileMapper;
    private final AvatarStorage avatarStorage;
    private final AvatarStorageProperties avatarStorageProperties;

    public UserProfileService(
            OrgAuthorizationService orgAuthorizationService,
            UserRepository userRepository,
            UserProfileMapper userProfileMapper,
            AvatarStorage avatarStorage,
            AvatarStorageProperties avatarStorageProperties
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.userRepository = userRepository;
        this.userProfileMapper = userProfileMapper;
        this.avatarStorage = avatarStorage;
        this.avatarStorageProperties = avatarStorageProperties;
    }

    public UserProfileResponse getCurrentProfile() {
        User user = orgAuthorizationService.requireCurrentUser();
        return userProfileMapper.toUserProfileResponse(user);
    }

    @Transactional
    public UserProfileResponse updateCurrentProfile(UpdateUserProfileRequest request) {
        User user = orgAuthorizationService.requireCurrentUser();

        if (request.fullName() != null) {
            userRepository.updateFullNameById(user.getId(), request.fullName(), LocalDateTime.now());
        }

        return userProfileMapper.toUserProfileResponse(requireUser(user.getId()));
    }

    @Transactional
    public UserProfileResponse uploadAvatar(MultipartFile file) {
        User user = orgAuthorizationService.requireCurrentUser();
        validateAvatarFile(file);

        String currentAvatarUrl = user.getAvatarUrl();
        if (avatarStorage.isManagedUrl(currentAvatarUrl)) {
            avatarStorage.resolveStorageKey(currentAvatarUrl)
                    .ifPresent(avatarStorage::deleteByKey);
        }

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new InvalidAvatarException("Avatar file could not be read");
        }

        StoredAvatar storedAvatar = avatarStorage.store(
                user.getId(),
                content,
                file.getContentType()
        );

        user.setAvatarUrl(storedAvatar.publicUrl());
        user = userRepository.save(user);
        return userProfileMapper.toUserProfileResponse(user);
    }

    @Transactional
    public UserProfileResponse deleteAvatar() {
        User user = orgAuthorizationService.requireCurrentUser();

        String currentAvatarUrl = user.getAvatarUrl();
        if (avatarStorage.isManagedUrl(currentAvatarUrl)) {
            avatarStorage.resolveStorageKey(currentAvatarUrl)
                    .ifPresent(avatarStorage::deleteByKey);
        }

        user.setAvatarUrl(null);
        user = userRepository.save(user);
        return userProfileMapper.toUserProfileResponse(user);
    }

    public Optional<Resource> getAvatarResource(UUID userId) {
        return avatarStorage.loadByUserId(userId);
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

    private void validateAvatarFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidAvatarException("Avatar file is required");
        }

        String contentType = file.getContentType();
        if (contentType == null || !avatarStorageProperties.getAllowedContentTypes().contains(contentType)) {
            throw new InvalidAvatarException("Avatar must be a JPEG, PNG, WebP, or GIF image");
        }

        if (file.getSize() > avatarStorageProperties.getMaxSizeBytes()) {
            throw new InvalidAvatarException("Avatar file exceeds maximum allowed size");
        }

        try {
            if (ImageIO.read(new ByteArrayInputStream(file.getBytes())) == null) {
                throw new InvalidAvatarException("Avatar file is not a valid image");
            }
        } catch (IOException ex) {
            throw new InvalidAvatarException("Avatar file is not a valid image");
        }
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(UserNotFoundException::new);
    }
}
