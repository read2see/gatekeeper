package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.request.user.UpdateUserProfileRequest;
import com.ga.gatekeeper.dto.request.user.UpdateUserStatusRequest;
import com.ga.gatekeeper.dto.response.user.UserProfileResponse;
import com.ga.gatekeeper.service.UserProfileService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserProfileService userProfileService;

    public UserController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    @GetMapping("/me")
    public UserProfileResponse getCurrentProfile() {
        return userProfileService.getCurrentProfile();
    }

    @PatchMapping("/me")
    public UserProfileResponse updateCurrentProfile(@Valid @RequestBody UpdateUserProfileRequest request) {
        return userProfileService.updateCurrentProfile(request);
    }

    @PatchMapping("/me/status")
    public UserProfileResponse deactivateCurrentUser(@Valid @RequestBody UpdateUserStatusRequest request) {
        userProfileService.rejectSelfReactivation(request.active());
        return userProfileService.deactivateCurrentUser();
    }

    @PutMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserProfileResponse uploadAvatar(@RequestPart("file") MultipartFile file) {
        return userProfileService.uploadAvatar(file);
    }

    @DeleteMapping("/me/avatar")
    public UserProfileResponse deleteAvatar() {
        return userProfileService.deleteAvatar();
    }

    @GetMapping("/{userId}/avatar")
    public ResponseEntity<Resource> getAvatar(@PathVariable UUID userId) {
        return userProfileService.getAvatarResource(userId)
                .map(resource -> {
                    MediaType contentType = MediaTypeFactory.getMediaType(resource)
                            .orElse(MediaType.APPLICATION_OCTET_STREAM);
                    return ResponseEntity.ok()
                            .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic())
                            .contentType(contentType)
                            .body(resource);
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
