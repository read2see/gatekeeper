package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.request.admin.AssignPlatformRoleRequest;
import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.admin.PlatformRoleResponse;
import com.ga.gatekeeper.dto.response.admin.UserPlatformRoleAssignmentResponse;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.service.OrgAuthorizationService;
import com.ga.gatekeeper.service.PlatformRoleService;
import com.ga.gatekeeper.util.Responses;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
public class AdminRoleController {

    private final PlatformRoleService platformRoleService;
    private final OrgAuthorizationService orgAuthorizationService;

    public AdminRoleController(
            PlatformRoleService platformRoleService,
            OrgAuthorizationService orgAuthorizationService
    ) {
        this.platformRoleService = platformRoleService;
        this.orgAuthorizationService = orgAuthorizationService;
    }

    @GetMapping("/roles")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.roles.view')")
    public ApiResponse<List<PlatformRoleResponse>> listPlatformRoles() {
        return Responses.ok(platformRoleService.listPlatformRoles());
    }

    @GetMapping("/users/{userId}/roles")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<UserPlatformRoleAssignmentResponse>> listUserPlatformRoles(
            @PathVariable UUID userId,
            Authentication authentication
    ) {
        return Responses.ok(platformRoleService.listUserPlatformRoles(userId, authentication));
    }

    @PostMapping("/users/{userId}/roles")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.roles.manage')")
    public ApiResponse<UserPlatformRoleAssignmentResponse> assignPlatformRole(
            @PathVariable UUID userId,
            @Valid @RequestBody AssignPlatformRoleRequest request
    ) {
        User actor = orgAuthorizationService.requireCurrentUser();
        return Responses.ok(platformRoleService.assignPlatformRole(userId, request, actor.getId()));
    }

    @DeleteMapping("/users/{userId}/roles/{roleId}")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.roles.manage')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removePlatformRole(
            @PathVariable UUID userId,
            @PathVariable UUID roleId
    ) {
        User actor = orgAuthorizationService.requireCurrentUser();
        platformRoleService.removePlatformRole(userId, roleId, actor.getId());
    }
}
