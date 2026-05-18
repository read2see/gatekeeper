package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.request.user.UpdateUserProfileRequest;
import com.ga.gatekeeper.dto.request.user.UpdateUserStatusRequest;
import com.ga.gatekeeper.dto.response.user.UserProfileResponse;
import com.ga.gatekeeper.service.UserProfileService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
