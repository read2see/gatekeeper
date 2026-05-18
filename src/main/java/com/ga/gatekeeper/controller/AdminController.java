package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.request.admin.AdminOrganizationStatusRequest;
import com.ga.gatekeeper.dto.request.admin.AdminUserStatusRequest;
import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.admin.OrganizationAdminDetailResponse;
import com.ga.gatekeeper.dto.response.admin.OrganizationSupportInspectionResponse;
import com.ga.gatekeeper.dto.response.admin.UserAdminDetailResponse;
import com.ga.gatekeeper.dto.response.admin.UserAdminResponse;
import com.ga.gatekeeper.dto.response.admin.UserSupportInspectionResponse;
import com.ga.gatekeeper.dto.response.organization.OrganizationAdminResponse;
import com.ga.gatekeeper.model.OrganizationStatus;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.service.OrgAuthorizationService;
import com.ga.gatekeeper.service.OrganizationService;
import com.ga.gatekeeper.service.SupportInspectionService;
import com.ga.gatekeeper.service.UserAdminService;
import com.ga.gatekeeper.util.Responses;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final OrganizationService organizationService;
    private final UserAdminService userAdminService;
    private final SupportInspectionService supportInspectionService;
    private final OrgAuthorizationService orgAuthorizationService;

    public AdminController(
            OrganizationService organizationService,
            UserAdminService userAdminService,
            SupportInspectionService supportInspectionService,
            OrgAuthorizationService orgAuthorizationService
    ) {
        this.organizationService = organizationService;
        this.userAdminService = userAdminService;
        this.supportInspectionService = supportInspectionService;
        this.orgAuthorizationService = orgAuthorizationService;
    }

    @GetMapping("/health")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/organizations")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.organizations.view')")
    public ApiResponse<ListResponse<OrganizationAdminResponse>> listOrganizations(
            @RequestParam(required = false) UUID id,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String slug,
            @RequestParam(required = false) OrganizationStatus status,
            @RequestParam(required = false) String search,
            Pageable pageable
    ) {
        return Responses.ok(organizationService.listAllForAdmin(
                pageable, id, name, slug, status, search
        ));
    }

    @GetMapping("/users")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.users.view')")
    public ApiResponse<ListResponse<UserAdminResponse>> listUsers(
            @RequestParam(required = false) UUID id,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Boolean emailVerified,
            @RequestParam(required = false) String search,
            @RequestParam(required = false, defaultValue = "false") boolean includeDeleted,
            Pageable pageable
    ) {
        return Responses.ok(userAdminService.listAllForAdmin(
                pageable, id, email, fullName, active, emailVerified, includeDeleted, search
        ));
    }

    @GetMapping("/users/{userId}")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.users.view')")
    public ApiResponse<UserAdminDetailResponse> getUser(@PathVariable UUID userId) {
        return Responses.ok(userAdminService.getForAdmin(userId));
    }

    @GetMapping("/organizations/{organizationId}")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.organizations.view')")
    public ApiResponse<OrganizationAdminDetailResponse> getOrganization(@PathVariable UUID organizationId) {
        return Responses.ok(organizationService.getForAdmin(organizationId));
    }

    @PatchMapping("/users/{userId}/status")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.users.suspend')")
    public ApiResponse<UserAdminResponse> updateUserStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody AdminUserStatusRequest request
    ) {
        User actor = orgAuthorizationService.requireCurrentUser();
        return Responses.ok(userAdminService.updateStatus(userId, request.active(), actor.getId()));
    }

    @PatchMapping("/organizations/{organizationId}/status")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.organizations.suspend')")
    public ApiResponse<OrganizationAdminResponse> updateOrganizationStatus(
            @PathVariable UUID organizationId,
            @Valid @RequestBody AdminOrganizationStatusRequest request
    ) {
        return Responses.ok(organizationService.updateStatus(organizationId, request.status()));
    }

    @PostMapping("/users/{userId}/suspend")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.users.suspend')")
    public ApiResponse<UserAdminResponse> suspendUser(@PathVariable UUID userId) {
        User actor = orgAuthorizationService.requireCurrentUser();
        return Responses.ok(userAdminService.suspend(userId, actor.getId()));
    }

    @PostMapping("/users/{userId}/reactivate")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.users.suspend')")
    public ApiResponse<UserAdminResponse> reactivateUser(@PathVariable UUID userId) {
        return Responses.ok(userAdminService.reactivate(userId));
    }

    @DeleteMapping("/users/{userId}")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.users.suspend')")
    public ApiResponse<UserAdminResponse> deleteUser(@PathVariable UUID userId) {
        User actor = orgAuthorizationService.requireCurrentUser();
        return Responses.ok(userAdminService.softDelete(userId, actor.getId()));
    }

    @PostMapping("/organizations/{organizationId}/suspend")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.organizations.suspend')")
    public ApiResponse<OrganizationAdminResponse> suspendOrganization(@PathVariable UUID organizationId) {
        return Responses.ok(organizationService.suspend(organizationId));
    }

    @PostMapping("/organizations/{organizationId}/reactivate")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.organizations.suspend')")
    public ApiResponse<OrganizationAdminResponse> reactivateOrganization(@PathVariable UUID organizationId) {
        return Responses.ok(organizationService.reactivate(organizationId));
    }

    @GetMapping("/support/users/{userId}")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.support.inspect')")
    public ApiResponse<UserSupportInspectionResponse> inspectUser(@PathVariable UUID userId) {
        return Responses.ok(supportInspectionService.inspectUser(userId));
    }

    @GetMapping("/support/organizations/{organizationId}")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.support.inspect')")
    public ApiResponse<OrganizationSupportInspectionResponse> inspectOrganization(
            @PathVariable UUID organizationId
    ) {
        return Responses.ok(supportInspectionService.inspectOrganization(organizationId));
    }
}
